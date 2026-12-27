package com.sportmap.app.postcard;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.sportmap.app.R;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.Pages;
import com.sportmap.app.social.AddFriendActivity;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/**
 * 畫面 37 寫明信片：拍照 → 寫字 → 選寄法 → 寄出。照片只能當場用相機拍，App 同時記下時間和位置；
 * 能不能寄由後端決定。寄失敗時照片和文字都留著，可以再試一次。
 *
 * Screen 37, write a postcard: photo → words → recipient → sent. The photo must be taken with the camera on the spot and
 * the app notes the time and position with it; the backend decides whether it may be sent. After a failure the photo and
 * words stay so it can be tried again.
 */
public class PostcardWriteActivity extends SimplePageActivity {

    private static final String EXTRA_CHECK_IN_ID = "check_in_id";
    private static final String EXTRA_CHECKED_IN_AT = "checked_in_at";
    private static final String EXTRA_PLACE_NAME = "place_name";
    private static final String EXTRA_LATITUDE = "latitude";
    private static final String EXTRA_LONGITUDE = "longitude";
    private static final String EXTRA_ELEVATION = "elevation";
    private static final String EXTRA_REPLY_TO = "reply_to";
    private static final String EXTRA_REPLY_USERNAME = "reply_username";
    private static final String EXTRA_REPLY_NAME = "reply_name";

    private static final int MAX_DISTANCE_M = 200;      // 和後端相同 / Same as the backend
    private static final int MAX_CHARS = 100;
    private static final int MAX_LINE_BREAKS = 8;       // 再多就放不進背面 / More would not fit on the back
    private static final String[] STEPS = {"拍照", "寫字", "選寄法", "寄出"};
    private static final String[][] TIMES = {
            {"ONE_MONTH", "1 個月後"}, {"HALF_YEAR", "半年後"}, {"ONE_YEAR", "1 年後"}, {"NEXT_VISIT", "下次回到這裡"}};

    /** 拍照當下的位置；拿不到時是 null / The position when the photo was taken; null when unavailable */
    interface Position {
        void get(Context context, Consumer<Location> callback);
    }

    // 測試時可以換成假的 / Replaced with fakes in tests
    @VisibleForTesting
    static Position position = PostcardWriteActivity::currentPosition;
    @VisibleForTesting
    static Executor background = Executors.newSingleThreadExecutor();

    private final PostcardApi api = ApiClient.create(PostcardApi.class);
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            showTimeLeft();
            clock.postDelayed(this, 15_000);
        }
    };

    // 從打卡帶來的 / From the check-in
    private long checkInId;
    private String placeName;
    private double placeLat;
    private double placeLng;
    private Postcard.Postmark preview;  // 寄出前的郵戳預覽，沒有天氣 / Postmark before sending, without weather
    private long replyTo;               // 0＝不是回信 / 0 = not a reply

    // 寫到一半的內容，轉螢幕或相機佔用記憶體時要留著 / The draft, kept across rotation and process death
    private int step;
    private boolean shot;
    private String takenAt;
    private Double photoLat;
    private Double photoLng;
    private String message = "";
    private boolean hand = true;
    private boolean toFriend = true;
    private String friendUsername;
    private String friendName;
    private String deliverAfter = "ONE_YEAR";
    private Postcard.Postmark sentMark; // 寄給朋友後，後端回傳的郵戳 / The backend's postmark once sent to a friend
    private Postcard.Stamp sentStamp;
    private String arrival;             // 寄給自己時的送達時間 / When a postcard to oneself arrives

    private Bitmap photo;
    private boolean preparing;          // 正在整理照片 / The photo is being prepared
    private boolean locating;
    private boolean sending;
    private String problem;             // 上一步的錯誤訊息 / The last error, shown on the current step
    private List<PostcardApi.Friend> friends;
    private String friendsProblem;
    private int shots;                  // 丟掉舊照片的背景結果 / Drops background results of an older photo

    private ActivityResultLauncher<Uri> camera;
    private ActivityResultLauncher<String[]> askLocation;
    private PostcardCardView card;
    private TextView timeLeft;
    private LinearLayout stepsRow;
    private MaterialButton next;

    public static Intent intent(Context c, long checkInId, String checkedInAt, Place place) {
        Intent i = new Intent(c, PostcardWriteActivity.class)
                .putExtra(EXTRA_CHECK_IN_ID, checkInId)
                .putExtra(EXTRA_CHECKED_IN_AT, checkedInAt)
                .putExtra(EXTRA_PLACE_NAME, place.name)
                .putExtra(EXTRA_LATITUDE, place.latitude)
                .putExtra(EXTRA_LONGITUDE, place.longitude);
        if (place.elevationM != null) {
            i.putExtra(EXTRA_ELEVATION, (int) place.elevationM);
        }
        return i;
    }

    /** 回信：收件人固定是原寄件人 / A reply always goes to the original sender */
    static Intent asReply(Intent write, Postcard original) {
        return write.putExtra(EXTRA_REPLY_TO, original.id)
                .putExtra(EXTRA_REPLY_USERNAME, original.sender.username)
                .putExtra(EXTRA_REPLY_NAME, original.sender.displayName);
    }

    @Override
    protected void onCreate(@Nullable Bundle saved) {
        super.onCreate(saved);
        readExtras();
        restore(saved);
        buildHeader();
        padForKeyboard();

        camera = registerForActivityResult(new ActivityResultContracts.TakePicture(), taken -> {
            if (taken) {
                onPhotoTaken();
            }
        });
        askLocation = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
            if (granted.containsValue(true)) {
                locate();
            } else {
                problem = "要允許定位，才能確認照片是在現場拍的。若按了沒反應，請到手機設定開啟。";
                render();
            }
        });

        OnBackPressedCallback onBack = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, onBack);
        findViewById(R.id.btn_back).setOnClickListener(v -> goBack());

        if (checkInId <= 0 || !Session.isSignedIn()) {
            content.addView(Pages.notice(this, "要先登入，並在現場完成 GPS 打卡，才能寄明信片。", false));
            timeLeft.setVisibility(View.GONE);
            stepsRow.setVisibility(View.GONE);
            return;
        }
        if (shot && photo == null) {
            reloadPhoto();
        }
        render();
    }

    private void readExtras() {
        Intent i = getIntent();
        checkInId = i.getLongExtra(EXTRA_CHECK_IN_ID, 0);
        placeName = i.getStringExtra(EXTRA_PLACE_NAME);
        placeLat = i.getDoubleExtra(EXTRA_LATITUDE, 0);
        placeLng = i.getDoubleExtra(EXTRA_LONGITUDE, 0);
        preview = new Postcard.Postmark();
        preview.place = placeName == null ? "" : placeName;
        preview.elevationM = i.hasExtra(EXTRA_ELEVATION) ? (Integer) i.getIntExtra(EXTRA_ELEVATION, 0) : null;
        preview.date = PostcardTexts.now().toLocalDate().toString();
        replyTo = i.getLongExtra(EXTRA_REPLY_TO, 0);
        if (replyTo > 0) {
            friendUsername = i.getStringExtra(EXTRA_REPLY_USERNAME);
            friendName = i.getStringExtra(EXTRA_REPLY_NAME);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("step", step);
        out.putBoolean("shot", shot);
        out.putString("takenAt", takenAt);
        if (photoLat != null) {
            out.putDouble("lat", photoLat);
            out.putDouble("lng", photoLng);
        }
        out.putString("message", message);
        out.putBoolean("hand", hand);
        out.putBoolean("toFriend", toFriend);
        out.putString("friendUsername", friendUsername);
        out.putString("friendName", friendName);
        out.putString("deliverAfter", deliverAfter);
        out.putString("sentMark", new Gson().toJson(sentMark));
        out.putString("sentStamp", new Gson().toJson(sentStamp));
        out.putString("arrival", arrival);
    }

    private void restore(@Nullable Bundle in) {
        if (in == null) {
            return;
        }
        step = in.getInt("step");
        shot = in.getBoolean("shot");
        takenAt = in.getString("takenAt");
        if (in.containsKey("lat")) {
            photoLat = in.getDouble("lat");
            photoLng = in.getDouble("lng");
        }
        message = in.getString("message", "");
        hand = in.getBoolean("hand");
        toFriend = in.getBoolean("toFriend");
        friendUsername = in.getString("friendUsername");
        friendName = in.getString("friendName");
        deliverAfter = in.getString("deliverAfter");
        sentMark = new Gson().fromJson(in.getString("sentMark"), Postcard.Postmark.class);
        sentStamp = new Gson().fromJson(in.getString("sentStamp"), Postcard.Stamp.class);
        arrival = in.getString("arrival");
    }

    // 標題兩行（寫明信片／地點），右邊是剩餘時間 / Two-line title with the time left on the right
    private void buildHeader() {
        String small = replyTo > 0 ? "回信給" + friendName : "寫明信片";
        android.text.SpannableString title = new android.text.SpannableString(small + "\n" + preview.place);
        title.setSpan(new android.text.style.AbsoluteSizeSpan(12, true), 0, small.length(), 0);
        title.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), 0, small.length(), 0);
        TextView titleView = findViewById(R.id.text_page_title);
        titleView.setText(title);
        timeLeft = text("", 12, false, R.color.text_primary);
        timeLeft.setId(R.id.text_postcard_time_left);
        timeLeft.setBackground(Ui.rounded(Ui.color(this, R.color.sand), Ui.dp(this, 14)));
        timeLeft.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        ((LinearLayout) titleView.getParent()).addView(timeLeft, lp);
        stepsRow = new LinearLayout(this);
        stepsRow.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 14));
        top.addView(stepsRow);
    }

    // 鍵盤打開時內容往上讓，才看得到正在打的字 / Make room for the keyboard so the text being typed stays visible
    private void padForKeyboard() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        tick.run();
    }

    @Override
    protected void onStop() {
        super.onStop();
        clock.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) {
            deletePhotos();
        }
    }

    private void showTimeLeft() {
        timeLeft.setText(PostcardTexts.timeLeftLabel(
                PostcardTexts.timeLeft(getIntent().getStringExtra(EXTRA_CHECKED_IN_AT), PostcardTexts.now())));
    }

    private void goBack() {
        if (sending) {
            return;     // 送到一半不能離開，不然不知道有沒有寄出 / Leaving mid-send would hide whether it went out
        }
        if (step == 3 || (!shot && message.trim().isEmpty())) {
            finish();
        } else if (step > 0) {
            goTo(step - 1);
        } else {
            Pages.confirm(this, "要放棄這張明信片嗎？", "照片和寫好的字都不會留下來。", "放棄", this::finish);
        }
    }

    private void goTo(int newStep) {
        step = newStep;
        problem = null;
        render();
        findViewById(R.id.page_scroll).scrollTo(0, 0);
    }

    // ===== 畫面 / Rendering =====

    private void render() {
        renderSteps();
        content.removeAllViews();
        bottom.removeAllViews();
        timeLeft.setVisibility(step == 3 ? View.GONE : View.VISIBLE);
        card = new PostcardCardView(this);
        card.setId(R.id.postcard_card);
        if (step == 0) {
            renderPhoto();
        } else if (step == 1) {
            renderWords();
        } else if (step == 2) {
            renderRecipient();
        } else {
            renderSent();
        }
    }

    private void renderSteps() {
        stepsRow.removeAllViews();
        for (int i = 0; i < STEPS.length; i++) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_step, stepsRow, false);
            Ui.tintBackground(item.findViewById(R.id.bar), i <= step ? R.color.forest : R.color.border);
            TextView label = item.findViewById(R.id.text_label);
            label.setText(STEPS[i]);
            label.setTextColor(Ui.color(this, i <= step ? R.color.text_primary : R.color.text_secondary));
            if (i == step) {
                label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
            }
            if (i > 0) {
                ((ViewGroup.MarginLayoutParams) item.getLayoutParams()).setMarginStart(Ui.dp(this, 6));
            }
            stepsRow.addView(item);
        }
    }

    private void heading(String s) {
        content.addView(text(s, 22, true, R.color.text_primary));
    }

    private TextView note(String s) {
        TextView t = text(s, 13, false, R.color.text_secondary);
        t.setLineSpacing(Ui.dp(this, 3), 1f);
        content.addView(t, matchWrap(12));
        return t;
    }

    private void notice(String s, boolean good) {
        TextView t = Pages.notice(this, s, good);
        t.setId(R.id.text_postcard_note);
        content.addView(t);
    }

    private void showProblem() {
        if (problem != null) {
            notice(problem, false);
        }
    }

    private void addNext(String label, boolean enabled, View.OnClickListener onClick) {
        next = addBottomPrimary(label, 2);
        next.setId(R.id.btn_postcard_next);
        // 不能按時變成沙色，看得出來還不能按 / Sand-colored while disabled, so it does not look tappable
        int[][] states = {{-android.R.attr.state_enabled}, {}};
        next.setBackgroundTintList(new ColorStateList(states,
                new int[]{Ui.color(this, R.color.sand), Ui.color(this, R.color.forest_dark)}));
        next.setTextColor(new ColorStateList(states,
                new int[]{Ui.color(this, R.color.text_secondary), Ui.color(this, R.color.text_on_dark)}));
        next.setEnabled(enabled);
        next.setOnClickListener(onClick);
    }

    private MaterialButton addBack(String label, View.OnClickListener onClick) {
        MaterialButton b = addBottomSecondary(label, 1);
        b.setId(R.id.btn_postcard_back);
        b.setOnClickListener(onClick);
        return b;
    }

    // ----- 1 拍照 / Photo -----

    private void renderPhoto() {
        heading(shot ? "用這張照片嗎？" : "拍下眼前的風景");
        content.addView(card, matchWrap(12));
        card.setPostmark(preview, null);
        card.setPhotoHint(preparing || shot ? "照片處理中…" : "還沒有照片");
        if (photo != null) {
            card.setPhoto(photo);
        }
        if (!shot) {
            ImageButton shutter = new ImageButton(this);
            shutter.setId(R.id.btn_postcard_shoot);
            shutter.setBackgroundResource(R.drawable.bg_shutter);
            shutter.setImageResource(R.drawable.ic_camera);
            Ui.tint(shutter, R.color.text_on_dark);
            shutter.setContentDescription("拍照");
            shutter.setEnabled(!preparing);
            shutter.setOnClickListener(v -> openCamera());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = Ui.dp(this, 16);
            content.addView(shutter, lp);
            note("正面照片只能現場拍，不能從相簿選。").setGravity(Gravity.CENTER_HORIZONTAL);
            showProblem();
            addNext("先拍一張照片", false, null);
            return;
        }

        LinearLayout facts = Rows.card(this);
        fact(facts, "拍攝時間", takenAt.replace('-', '/').replace('T', ' ').substring(0, 16));
        fact(facts, "與地點距離", photoLat == null ? (locating ? "定位中…" : "未知") : distanceText(distance()));
        content.addView(facts);
        boolean near = photoLat != null && distance() <= MAX_DISTANCE_M;
        if (problem != null) {
            showProblem();
        } else if (photoLat == null) {
            notice(locating ? "正在確認照片是在現場拍的…" : "拿不到目前位置，請開啟手機定位，再按「重新定位」。", locating);
        } else {
            notice(near ? "確認是在現場拍的，可以用這張照片。"
                    : "照片要在「" + placeName + "」現場拍，需在 " + MAX_DISTANCE_M + " 公尺內。走近一點再重拍。", near);
        }
        addBack("重拍", v -> openCamera()).setEnabled(!preparing);
        if (photoLat == null && !locating) {
            addNext("重新定位", true, v -> locate());
        } else {
            addNext("下一步", near && photo != null, v -> goTo(1));
        }
    }

    private void fact(LinearLayout list, String label, String value) {
        if (list.getChildCount() > 0) {
            Rows.addDivider(list);
        }
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        row.addView(text(label, 14, false, R.color.text_primary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(value, 13, false, R.color.text_secondary));
        list.addView(row);
    }

    private File rawFile() throws IOException {
        return new File(PostcardPhoto.dir(this), "raw-" + checkInId + ".jpg");
    }

    private File readyFile() throws IOException {
        return new File(PostcardPhoto.dir(this), "ready-" + checkInId + ".jpg");
    }

    private void openCamera() {
        try {
            camera.launch(FileProvider.getUriForFile(this, getPackageName() + ".files", rawFile()));
        } catch (ActivityNotFoundException e) {
            problem = "這支手機沒有可以用的相機 App。";
            render();
        } catch (IOException | SecurityException e) {
            problem = "打不開相機，請確認手機還有儲存空間後再試一次。";
            render();
        }
    }

    // 相機一回來就記下時間並定位，不相信照片檔裡的資訊
    // Note the time and position as soon as the camera returns; information in the file itself is not trusted
    private void onPhotoTaken() {
        step = 0;
        problem = null;
        takenAt = PostcardTexts.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        photo = null;
        shot = true;
        photoLat = null;
        photoLng = null;
        preparing = true;
        int current = ++shots;
        background.execute(() -> {
            Bitmap done = null;
            try {
                done = PostcardPhoto.prepare(rawFile(), readyFile());
            } catch (IOException | OutOfMemoryError e) {
                // 下面會請使用者重拍 / Handled below by asking for another photo
            }
            Bitmap result = done;
            clock.post(() -> showPhoto(current, result));
        });
        locate();
    }

    // 轉螢幕或 App 被系統關掉後，從整理好的檔案讀回來 / After rotation or a restart, read the prepared file again
    private void reloadPhoto() {
        preparing = true;
        int current = ++shots;
        background.execute(() -> {
            Bitmap saved = null;
            try {
                saved = android.graphics.BitmapFactory.decodeFile(readyFile().getPath());
            } catch (IOException | OutOfMemoryError e) {
                // 下面會請使用者重拍 / Handled below by asking for another photo
            }
            Bitmap result = saved;
            clock.post(() -> showPhoto(current, result));
        });
    }

    private void showPhoto(int current, @Nullable Bitmap result) {
        if (current != shots || isDestroyed()) {
            return;
        }
        preparing = false;
        photo = result;
        if (result == null && step != 3) {
            shot = false;
            step = 0;
            problem = "照片讀不到，請再拍一次。";
        }
        if (step == 0) {
            render();
        }
    }

    private void locate() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            render();
            askLocation.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        locating = true;
        problem = null;
        render();
        int current = shots;
        position.get(this, where -> {
            if (current != shots || isDestroyed()) {
                return;
            }
            locating = false;
            if (where != null) {
                photoLat = where.getLatitude();
                photoLng = where.getLongitude();
            }
            if (step == 0) {
                render();
            }
        });
    }

    // 呼叫前 locate() 已經確認有權限 / locate() has already checked the permission
    @SuppressLint("MissingPermission")
    private static void currentPosition(Context context, Consumer<Location> callback) {
        LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnCompleteListener(task -> callback.accept(task.isSuccessful() ? task.getResult() : null));
    }

    private int distance() {
        float[] out = new float[1];
        Location.distanceBetween(photoLat, photoLng, placeLat, placeLng, out);
        return Math.round(out[0]);
    }

    private static String distanceText(int meters) {
        return meters < 1000 ? meters + " m" : String.format(Locale.US, "%.1f km", meters / 1000.0);
    }

    private void deletePhotos() {
        try {
            for (File f : new File[]{rawFile(), readyFile()}) {
                if (f.exists() && !f.delete()) {
                    f.deleteOnExit();
                }
            }
        } catch (IOException ignored) {
            // 暫存資料夾不存在就沒有東西要刪 / No cache folder means nothing to delete
        }
    }

    // ----- 2 寫字 / Words -----

    private void renderWords() {
        heading("寫下這一刻");
        content.addView(card, matchWrap(12));
        card.setPostmark(preview, null);
        card.showBack(true);
        card.write(message, recipientLabel("下一步再選"), myName(), hand);

        LinearLayout labels = new LinearLayout(this);
        labels.addView(text("背面文字", 13, false, R.color.text_secondary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView count = text(message.length() + " / " + MAX_CHARS, 13, false, R.color.text_secondary);
        labels.addView(count);
        content.addView(labels, matchWrap(12));

        EditText input = new EditText(this);
        input.setId(R.id.input_postcard_message);
        input.setHint("想對收件人說什麼？");
        input.setContentDescription("背面文字，最多 100 字");
        input.setTextSize(15);
        input.setTextColor(Ui.color(this, R.color.text_primary));
        input.setHintTextColor(Ui.color(this, R.color.text_secondary));
        GradientDrawable box = Ui.rounded(Ui.color(this, R.color.surface), Ui.dp(this, 12));
        box.setStroke(Ui.dp(this, 1), Ui.color(this, R.color.border));
        input.setBackground(box);
        input.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinHeight(Ui.dp(this, 104));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{lineBreakLimit(), new InputFilter.LengthFilter(MAX_CHARS)});
        input.setText(message);
        content.addView(input, matchWrap(4));

        LinearLayout style = Rows.card(this);
        Rows.addSwitch(style, "手寫風字體", "", hand, on -> {
            hand = on;
            card.write(message, recipientLabel("下一步再選"), myName(), hand);
        }).setId(R.id.switch_postcard_hand);
        content.addView(style);
        note("郵戳由 GPS 打卡自動產生，不能修改。寄出時查得到天氣的話，也會一起印上。");

        addBack("上一步", v -> goTo(0));
        addNext("下一步", !message.trim().isEmpty(), v -> goTo(2));
        MaterialButton nextButton = next;
        PostcardCardView shown = card;
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int before, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                message = s.toString();
                count.setText(message.length() + " / " + MAX_CHARS);
                nextButton.setEnabled(!message.trim().isEmpty());
                shown.write(message, recipientLabel("下一步再選"), myName(), hand);
            }
        });
    }

    // 換行太多會放不進背面，超過的換行變成空白 / Too many line breaks would not fit; extra ones become spaces
    private static InputFilter lineBreakLimit() {
        return (source, start, end, dest, dstart, dend) -> {
            int breaks = 0;
            for (int i = 0; i < dest.length(); i++) {
                if (dest.charAt(i) == '\n' && (i < dstart || i >= dend)) {
                    breaks++;
                }
            }
            android.text.SpannableStringBuilder out = null;
            for (int i = start; i < end; i++) {
                if (source.charAt(i) == '\n' && ++breaks > MAX_LINE_BREAKS) {
                    if (out == null) {
                        out = new android.text.SpannableStringBuilder(source, start, end);
                    }
                    out.replace(i - start, i - start + 1, " ");
                }
            }
            return out;     // null＝照原樣 / null keeps the input as is
        };
    }

    private String myName() {
        String name = Session.displayName();
        return name == null || name.isEmpty() ? "我" : name;
    }

    private String recipientLabel(String none) {
        return replyTo > 0 || (toFriend && friendUsername != null) ? friendName : !toFriend ? "未來的自己" : none;
    }

    // ----- 3 選寄法 / Recipient -----

    private void renderRecipient() {
        if (replyTo > 0) {
            heading("回信給" + friendName);
            note("馬上送達，對方會收到通知。寄出後不能修改。");
        } else {
            heading("要寄給誰？");
            way(true, "寄給朋友", "馬上送達，對方會收到通知。", R.drawable.ic_team);
            way(false, "寄給未來的自己", "時間到了才能打開，中途看不到內容。", R.drawable.ic_calendar);
            addSection(content, toFriend ? "選一位好友" : "什麼時候送達");
            if (toFriend) {
                renderFriends();
            } else {
                renderTimes();
            }
            note(toFriend ? "只能寄給互相加好友的人。寄出後不能修改。"
                    : "NEXT_VISIT".equals(deliverAfter) ? "下次在" + placeName + " GPS 打卡時送達，當天再打卡不算。寄出後不能修改。"
                    : "寄出後不能修改，也不能提早打開。");
        }
        showProblem();
        addBack("上一步", v -> goTo(1)).setEnabled(!sending);
        boolean ready = !toFriend || friendUsername != null;
        addNext(sending ? "寄出中…" : ready ? "蓋章寄出" : "先選一位好友", ready && !sending, v -> send());
    }

    private void way(boolean friend, String title, String desc, int icon) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_nav_row, content, false);
        ((ImageView) row.findViewById(R.id.image_icon)).setImageResource(icon);
        android.text.SpannableString s = new android.text.SpannableString(title + "\n" + desc);
        s.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, title.length(), 0);
        s.setSpan(new android.text.style.AbsoluteSizeSpan(13, true), title.length(), s.length(), 0);
        s.setSpan(new android.text.style.ForegroundColorSpan(Ui.color(this, R.color.text_secondary)), title.length(), s.length(), 0);
        ((TextView) row.findViewById(R.id.text_label)).setText(s);
        ((ViewGroup) row).getChildAt(((ViewGroup) row).getChildCount() - 1).setVisibility(View.GONE);   // 不要箭頭 / no chevron
        row.setBackgroundResource(toFriend == friend ? R.drawable.bg_card_selected : R.drawable.bg_card);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        row.setSelected(toFriend == friend);
        row.setContentDescription(title + "，" + desc);
        row.setEnabled(!sending);
        row.setOnClickListener(v -> {
            toFriend = friend;
            problem = null;
            render();
        });
        content.addView(row, matchWrap(12));
    }

    private void renderFriends() {
        LinearLayout list = Rows.card(this);
        list.setId(R.id.list_postcard_friends);
        content.addView(list);
        if (friends == null) {
            if (friendsProblem == null) {
                list.addView(Pages.note(this, "好友載入中…"));
                loadFriends();
            } else {
                list.addView(Pages.note(this, friendsProblem));
                Pages.actionRow(list, "重新載入", R.color.forest, v -> {
                    friendsProblem = null;
                    render();
                });
            }
            return;
        }
        for (PostcardApi.Friend f : friends) {
            if (list.getChildCount() > 0) {
                Rows.addDivider(list);
            }
            list.addView(friendRow(f));
        }
        if (friends.isEmpty()) {
            list.addView(Pages.note(this, "還沒有可以寄的好友。加好友後再回來寄，照片和文字會留著。"));
            Pages.actionRow(list, "去加好友", R.color.forest, v -> {
                friends = null;     // 回來時重新載入 / Reload when coming back
                startActivity(new Intent(this, AddFriendActivity.class));
            });
        }
    }

    private View friendRow(PostcardApi.Friend f) {
        boolean on = f.username.equals(friendUsername);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 60));
        row.addView(Ui.avatar(this, f.name, avatarColor(f), 40, 0));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(Ui.dp(this, 12), 0, 0, 0);
        names.addView(text(f.name, 15, false, R.color.text_primary));
        names.addView(text("@" + f.username, 12, false, R.color.text_secondary));
        row.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View ring = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Ui.color(this, R.color.surface));
        dot.setStroke(Ui.dp(this, on ? 7 : 2), Ui.color(this, on ? R.color.forest : R.color.moss));
        ring.setBackground(dot);
        row.addView(ring, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        row.setContentDescription(f.name + (on ? "，已選" : ""));
        row.setEnabled(!sending);
        row.setOnClickListener(v -> {
            friendUsername = f.username;
            friendName = f.name;
            problem = null;
            render();
        });
        return row;
    }

    private static int avatarColor(PostcardApi.Friend f) {
        try {
            return Color.parseColor(f.avatarColor);
        } catch (RuntimeException e) {
            return 0xFF5E6658;
        }
    }

    private void loadFriends() {
        Api.call(api.friends(), this, all -> {
            friends = new java.util.ArrayList<>();
            boolean stillFriend = false;
            for (PostcardApi.Friend f : all) {
                if (f.hasAccount && f.username != null && f.name != null && !f.name.isEmpty()) {
                    friends.add(f);
                    stillFriend |= f.username.equals(friendUsername);
                }
            }
            if (!stillFriend && replyTo == 0) {
                friendUsername = null;
            }
            refreshRecipient();
        }, e -> {
            friendsProblem = e.isNetwork() ? "連不到後端，讀不到好友名單。" : e.message;
            refreshRecipient();
        });
    }

    private void refreshRecipient() {
        if (step == 2) {
            render();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 從加好友回來 / Back from adding a friend
        if (step == 2 && toFriend && friends == null && friendsProblem == null && next != null) {
            render();
        }
    }

    private void renderTimes() {
        GridLayout grid = new GridLayout(this);
        grid.setId(R.id.grid_postcard_times);
        grid.setColumnCount(2);
        LocalDateTime now = PostcardTexts.now();
        String[] dates = {PostcardTexts.date(now.plusMonths(1).toString()), PostcardTexts.date(now.plusMonths(6).toString()),
                PostcardTexts.date(now.plusYears(1).toString()), "不限時間"};
        for (int i = 0; i < TIMES.length; i++) {
            String value = TIMES[i][0];
            boolean on = value.equals(deliverAfter);
            android.text.SpannableString s = new android.text.SpannableString(TIMES[i][1] + "\n" + dates[i]);
            s.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, TIMES[i][1].length(), 0);
            s.setSpan(new android.text.style.AbsoluteSizeSpan(12, true), TIMES[i][1].length(), s.length(), 0);
            TextView cell = text("", 15, false, on ? R.color.text_on_dark : R.color.text_primary);
            cell.setText(s);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setMinHeight(Ui.dp(this, 64));
            cell.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            GradientDrawable bg = Ui.rounded(Ui.color(this, on ? R.color.forest_dark : R.color.surface), Ui.dp(this, 12));
            bg.setStroke(Ui.dp(this, 1), Ui.color(this, on ? R.color.forest_dark : R.color.border));
            cell.setBackground(bg);
            cell.setSelected(on);
            cell.setEnabled(!sending);
            cell.setOnClickListener(v -> {
                deliverAfter = value;
                problem = null;
                render();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / 2), GridLayout.spec(i % 2, 1f));
            lp.width = 0;
            lp.setMargins(i % 2 == 0 ? 0 : Ui.dp(this, 5), Ui.dp(this, 10), i % 2 == 0 ? Ui.dp(this, 5) : 0, 0);
            grid.addView(cell, lp);
        }
        content.addView(grid, matchWrap(0));
    }

    // ===== 寄出 / Sending =====

    private void send() {
        File file;
        try {
            file = readyFile();
        } catch (IOException e) {
            file = null;
        }
        if (file == null || !file.exists()) {
            retake("照片不見了，請再拍一次。");     // 暫存檔可能被系統清掉 / The system may have cleared the cache
            return;
        }
        PostcardApi.Request r = new PostcardApi.Request();
        r.checkInId = checkInId;
        r.deliveryType = toFriend ? "FRIEND" : "SELF";
        r.recipientUsername = toFriend ? friendUsername : null;
        r.replyToId = replyTo > 0 ? replyTo : null;
        r.message = message.trim();
        r.handwriting = hand;
        r.photoTakenAt = takenAt;
        r.photoLatitude = photoLat;
        r.photoLongitude = photoLng;
        r.deliverAfter = toFriend ? null : deliverAfter;
        sending = true;
        problem = null;
        render();
        Api.call(api.send(RequestBody.create(MediaType.get("application/json"), new Gson().toJson(r)),
                MultipartBody.Part.createFormData("photo", "photo.jpg", RequestBody.create(MediaType.get("image/jpeg"), file))),
                this, this::onSent, this::onSendFailed);
    }

    private void onSent(Postcard saved) {
        sending = false;
        if (saved.inTransit()) {
            sentMark = preview;
            sentStamp = null;
            arrival = PostcardTexts.arrival(placeName, saved.deliverAt);
        } else {
            sentMark = saved.postmark;
            sentStamp = saved.stamp;
            arrival = null;
        }
        goTo(3);
        card.stampDown();
    }

    // 草稿都留著：照片有問題回到拍照，其他原因留在這一步 / The draft stays: photo problems go back to the camera step
    private void onSendFailed(ApiError e) {
        sending = false;
        if (e.is("PHOTO_NOT_ON_SITE") || e.is("PHOTO_INVALID") || e.is("PHOTO_REQUIRED") || e.is("FILE_TOO_LARGE")) {
            retake(e.message);
            return;
        }
        if (e.is("NOT_FRIENDS") && replyTo == 0) {
            friendUsername = null;
            friends = null;
        }
        // 後端認得重送的同一張，不會寄兩次 / The backend recognizes a resend, so it is never sent twice
        problem = e.isNetwork() ? "連不到後端，不確定有沒有寄出。照片和文字都還在，直接再按一次「蓋章寄出」就好，不會寄兩張。" : e.message;
        render();
    }

    private void retake(String why) {
        shot = false;
        photo = null;
        step = 0;
        problem = why;
        render();
    }

    // ----- 4 寄出了 / Sent -----

    private void renderSent() {
        TextView title = text(toFriend ? "已經寄給" + friendName : "寄給未來的自己了", 24, true, R.color.text_primary);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(title, matchWrap(14));
        TextView sub = text(!toFriend ? (arrival != null && arrival.startsWith("預計") ? "運送中，" : "") + arrival
                : friendName + "會收到「來自" + (sentMark.elevationM != null ? " " + sentMark.elevationM + " 公尺" : sentMark.place)
                + "的明信片」", 14, false, R.color.text_secondary);
        sub.setGravity(Gravity.CENTER_HORIZONTAL);
        content.addView(sub, matchWrap(6));
        card.setPostmark(sentMark, sentStamp);
        card.showBack(true);
        card.write(message.trim(), recipientLabel(""), myName(), hand);
        content.addView(card, matchWrap(16));

        LinearLayout box = Rows.card(this);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        box.addView(text("郵戳", 12, false, R.color.text_secondary));
        box.addView(text(PostcardTexts.postmark(sentMark), 15, true, R.color.text_primary), matchWrap(4));
        TextView tag = text("", 12, false, R.color.text_primary);
        Ui.verifyTag(tag, true, "GPS 已驗證");
        tag.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        box.addView(tag, lp);
        content.addView(box);

        if (replyTo == 0) {
            addBack("再寄一張", v -> goTo(2));
        }
        addNext("到收件匣", true, v -> {
            startActivity(new Intent(this, PostcardInboxActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
    }
}

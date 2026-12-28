package com.sportmap.app.checkin;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.sportmap.app.R;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.postcard.PostcardWriteActivity;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 3 打卡流程（工作包 D）：選擇方式 → 驗證 → 完成。
 * App 先檢查一次讓使用者馬上知道結果，按「完成打卡」時後端會再驗證一次，以後端為準。
 *
 * Screen 3: check-in flow (work package D): method → verify → done.
 * The app checks first for quick feedback; the backend verifies again on submit and has the final say.
 */
public class CheckInActivity extends BaseActivity {

    public static final String EXTRA_PLACE_NAME = "place_name";

    // 三種打卡方式 / The three check-in methods
    private static final String GPS = "GPS";
    private static final String PHOTO = "PHOTO";
    private static final String MANUAL = "MANUAL";

    // 和後端 CheckInService 相同的門檻 / Same limits as the backend CheckInService
    private static final int MAX_DISTANCE_M = 200;
    private static final double MAX_ACCURACY_M = 100;

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("uuuu/M/d").withResolverStyle(ResolverStyle.STRICT);

    private static final String NO_BACKEND = "連不到後端，請確認網路後再試一次。";

    // 測試時可以換成假的 / Replaced with fakes in tests
    @VisibleForTesting
    static PositionSource positionSource = new PositionSource.Fused();
    @VisibleForTesting
    static PlaceApi placeApi = ApiClient.create(PlaceApi.class);
    @VisibleForTesting
    static CheckInApi checkInApi = ApiClient.create(CheckInApi.class);

    private int step = 0;               // 0 選方式、1 驗證、2 完成 / 0 method, 1 verify, 2 done
    private String method = GPS;
    private String placeName;

    private Place place;                // 從後端查到的地點 / The place looked up from the backend
    private CheckInApi.Request pending; // 檢查通過、可以送出的打卡 / A check-in that passed and can be sent
    private CheckInApi.Result result;   // 後端回傳的結果 / The backend's answer
    // 每次換步驟或重新檢查就加 1，過期的背景結果會被丟掉
    // Goes up on every step change or re-check, so stale background results are dropped
    private int session = 0;

    private ActivityResultLauncher<String[]> askLocation;
    private ActivityResultLauncher<String[]> pickPhoto;

    private LinearLayout listMethods;
    private MaterialButton btnNext;
    private MaterialButton btnRestart;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_check_in);

        placeName = getIntent().getStringExtra(EXTRA_PLACE_NAME);
        if (placeName == null) {
            placeName = "合歡山主峰";
        }
        ((TextView) findViewById(R.id.text_place)).setText(placeName);

        listMethods = findViewById(R.id.list_methods);
        btnNext = findViewById(R.id.btn_next);
        btnRestart = findViewById(R.id.btn_restart);

        askLocation = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
            if (step == 1 && GPS.equals(method)) {
                if (granted.containsValue(true)) {
                    startVerify();
                } else {
                    showLocationDenied();
                }
            }
        });
        pickPhoto = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            // 沒選照片（uri 是 null）就維持原樣 / Nothing changes when no photo was picked
            if (uri != null && step == 1 && PHOTO.equals(method)) {
                checkPhoto(uri);
            }
        });

        btnNext.setOnClickListener(v -> {
            if (step == 2) {
                finish();   // 回到地圖 / Back to the map
            } else if (step == 0) {
                goTo(1);
            } else if (MANUAL.equals(method) && place != null) {
                submitManual();
            } else if (pending != null) {
                submit(pending);
            } else if (PHOTO.equals(method) && place != null) {
                pickPhoto.launch(new String[]{"image/*"});
            } else {
                startVerify();
            }
        });
        btnRestart.setOnClickListener(v -> {
            method = GPS;
            goTo(0);
        });

        // 在驗證步驟按返回，回到選擇方式 / Back from the verify step returns to the method step
        OnBackPressedCallback back = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (step == 1) {
                    goTo(0);
                } else {
                    finish();
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);
        findViewById(R.id.btn_back).setOnClickListener(v -> back.handleOnBackPressed());

        ((TextView) findViewById(R.id.edit_manual_date)).setText(LocalDate.now(TAIPEI).format(DATE));
        render();
    }

    private void goTo(int newStep) {
        session++;
        step = newStep;
        render();
        if (step == 1) {
            startVerify();
        }
    }

    // 背景結果回來時，畫面還在同一次檢查才處理 / Only handle a result if the screen is still on the same check
    private boolean isCurrent(int startedIn) {
        return startedIn == session && !isFinishing() && !isDestroyed();
    }

    // 依目前步驟更新整個畫面 / Redraw the screen for the current step
    private void render() {
        // 步驟切換時淡入淡出 / Cross-fade between steps
        android.transition.TransitionManager.beginDelayedTransition(findViewById(R.id.check_in_root),
                new android.transition.Fade().setDuration(180));
        renderSteps();
        findViewById(R.id.step_method).setVisibility(step == 0 ? View.VISIBLE : View.GONE);
        findViewById(R.id.step_verify).setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        findViewById(R.id.step_done).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        btnRestart.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        setNext(step == 2 ? "回到地圖" : "下一步", true);

        if (step == 0) {
            showMethods();
        } else if (step == 2) {
            showDone();
        }
    }

    private void setNext(String text, boolean enabled) {
        btnNext.setText(text);
        btnNext.setEnabled(enabled);
    }

    private void renderSteps() {
        LinearLayout row = findViewById(R.id.row_steps);
        row.removeAllViews();
        String[] labels = {"選擇方式", "驗證", "完成"};
        for (int i = 0; i < labels.length; i++) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_step, row, false);
            Ui.tintBackground(item.findViewById(R.id.bar), i <= step ? R.color.forest : R.color.border);
            TextView label = item.findViewById(R.id.text_label);
            label.setText(labels[i]);
            label.setTextColor(Ui.color(this, i <= step ? R.color.text_primary : R.color.text_secondary));
            if (i == step) {
                label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
            }
            if (i > 0) {
                ((ViewGroup.MarginLayoutParams) item.getLayoutParams()).setMarginStart(Ui.dp(this, 6));
            }
            row.addView(item);
        }
    }

    // 步驟 1：三張方式卡片，選中的有綠色粗框 / Step 1: three method cards; the chosen one has a green border
    private void showMethods() {
        listMethods.removeAllViews();
        addMethod(GPS, "GPS", "GPS 定位打卡", true, "比對目前位置與地點距離，需在 200 公尺內。");
        addMethod(PHOTO, "照片", "照片定位補登", true, "讀取照片 EXIF 的拍攝位置與時間，適合事後補登。");
        addMethod(MANUAL, "手動", "手動打卡", false, "沒有定位資料時使用，不列入排行榜與稀有徽章。");
    }

    private void addMethod(String id, String shortLabel, String title, boolean verified, String desc) {
        View card = LayoutInflater.from(this).inflate(R.layout.item_method, listMethods, false);
        TextView shortText = card.findViewById(R.id.text_short);
        shortText.setText(shortLabel);
        shortText.setBackgroundResource(verified ? R.drawable.bg_tag_verified : R.drawable.bg_tag_backfill);
        shortText.setTextColor(Ui.color(this, verified ? R.color.status_verified_text : R.color.status_backfill_text));
        ((TextView) card.findViewById(R.id.text_title)).setText(title);
        Ui.verifyTag(card.findViewById(R.id.text_tag), verified, verified ? "列入排行榜" : "標記補登");
        ((TextView) card.findViewById(R.id.text_desc)).setText(desc);
        card.setBackgroundResource(id.equals(method) ? R.drawable.bg_card_selected : R.drawable.bg_card);
        card.setOnClickListener(v -> {
            method = id;
            showMethods();
        });
        listMethods.addView(card);
    }

    // ===== 步驟 2：驗證 / Step 2: verify =====

    // 開始驗證：先向後端查地點的 id 與座標，再依方式檢查
    // Start verifying: look up the place's id and coordinates, then check by method
    private void startVerify() {
        session++;
        pending = null;
        findViewById(R.id.image_photo).setVisibility(View.GONE);
        findViewById(R.id.group_manual).setVisibility(MANUAL.equals(method) ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.text_verify_title)).setText(
                GPS.equals(method) ? "正在驗證你的位置" : PHOTO.equals(method) ? "分析照片資訊" : "手動補登");
        clearChecks();
        if (place == null) {
            loadPlace();
        } else if (GPS.equals(method)) {
            checkGps();
        } else if (PHOTO.equals(method)) {
            note("請選一張在「" + placeName + "」拍的照片，需要有拍攝位置與時間。", true);
            setNext("選擇照片", true);
        } else {
            LinearLayout checks = clearChecks();
            addCheck(checks, "定位資料", "無", false);
            addCheck(checks, "照片資料", "無", false);
            note("這次打卡會標示「補登」，地點仍會點亮，但不列入排行榜與稀有徽章。", false);
            setNext("完成打卡", true);
        }
    }

    private void loadPlace() {
        note("正在讀取地點資料…", true);
        setNext("檢查中…", false);
        int startedIn = session;
        placeApi.listPlaces().enqueue(new Callback<List<Place>>() {
            @Override
            public void onResponse(@NonNull Call<List<Place>> call, @NonNull Response<List<Place>> response) {
                if (!isCurrent(startedIn)) {
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    fail(NO_BACKEND);
                    return;
                }
                for (Place p : response.body()) {
                    if (placeName.equals(p.name)) {
                        place = p;
                        startVerify();
                        return;
                    }
                }
                fail("後端找不到「" + placeName + "」這個地點。");
            }

            @Override
            public void onFailure(@NonNull Call<List<Place>> call, @NonNull Throwable t) {
                if (isCurrent(startedIn)) {
                    fail(NO_BACKEND);
                }
            }
        });
    }

    private void checkGps() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                && !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            note("請允許定位權限。", true);
            setNext("檢查中…", false);
            askLocation.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        addCheck(findViewById(R.id.list_checks), "定位權限", "已開啟", true);
        note("正在取得目前位置…", true);
        setNext("檢查中…", false);
        int startedIn = session;
        positionSource.getCurrent(this, location -> {
            if (isCurrent(startedIn)) {
                showGpsResult(location);
            }
        });
    }

    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void showLocationDenied() {
        addCheck(clearChecks(), "定位權限", "未開啟", false);
        fail("沒有定位權限，無法使用 GPS 打卡。若按了沒反應，請到手機設定開啟，或改用其他打卡方式。");
    }

    private void showGpsResult(@Nullable Location location) {
        LinearLayout checks = clearChecks();
        addCheck(checks, "定位權限", "已開啟", true);
        if (location == null) {
            fail("拿不到目前位置，請開啟手機定位後再試一次。");
            return;
        }
        int distance = distanceTo(location.getLatitude(), location.getLongitude());
        boolean near = distance <= MAX_DISTANCE_M;
        boolean accurate = location.hasAccuracy() && location.getAccuracy() <= MAX_ACCURACY_M;
        addCheck(checks, "與地點距離", distanceText(distance), near);
        addCheck(checks, "定位精準度", location.hasAccuracy()
                ? "± " + Math.round(location.getAccuracy()) + " m" : "未知", accurate);
        if (!near) {
            fail("離地點太遠，需在 " + MAX_DISTANCE_M + " 公尺內才能打卡。");
        } else if (!accurate) {
            fail("定位精準度不足，請到空曠處再試一次。");
        } else {
            CheckInApi.Request r = request();
            r.latitude = location.getLatitude();
            r.longitude = location.getLongitude();
            r.accuracyM = (double) location.getAccuracy();
            pass(r);
        }
    }

    private void checkPhoto(Uri uri) {
        session++;
        pending = null;
        ImageView image = findViewById(R.id.image_photo);
        image.setVisibility(View.VISIBLE);
        // 用 Glide 縮圖，避免大照片佔滿記憶體 / Glide downsamples so large photos do not exhaust memory
        com.bumptech.glide.Glide.with(this).load(uri).into(image);
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new java.io.IOException("empty stream");
            }
            showPhotoResult(PhotoInfo.read(in));
        } catch (java.io.IOException | SecurityException e) {
            clearChecks();
            fail("這張照片讀不到，請換一張。");
        }
    }

    @VisibleForTesting
    void showPhotoResult(PhotoInfo info) {
        LinearLayout checks = clearChecks();
        boolean hasPos = info.latLng != null;
        addCheck(checks, "EXIF 拍攝位置", hasPos
                ? String.format(Locale.US, "%.3f, %.3f", info.latLng[0], info.latLng[1]) : "無", hasPos);
        int distance = hasPos ? distanceTo(info.latLng[0], info.latLng[1]) : 0;
        boolean near = hasPos && distance <= MAX_DISTANCE_M;
        if (hasPos) {
            addCheck(checks, "與地點距離", distanceText(distance), near);
        }
        boolean hasTime = info.takenAt != null;
        addCheck(checks, "拍攝時間", hasTime
                ? info.takenAt.format(DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")) : "無", hasTime);
        if (!hasPos) {
            fail("這張照片沒有位置資訊，請換一張，或改用手動打卡。");
        } else if (!near) {
            fail("照片不是在這個地點拍的，需在 " + MAX_DISTANCE_M + " 公尺內。");
        } else if (!hasTime) {
            fail("這張照片沒有拍攝時間，請換一張，或改用手動打卡。");
        } else {
            CheckInApi.Request r = request();
            r.latitude = info.latLng[0];
            r.longitude = info.latLng[1];
            r.takenAt = info.takenAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            pass(r);
        }
    }

    private void submitManual() {
        TextView input = findViewById(R.id.edit_manual_date);
        LocalDate today = LocalDate.now(TAIPEI);
        LocalDate date;
        try {
            date = LocalDate.parse(input.getText().toString().trim(), DATE);
        } catch (DateTimeParseException e) {
            input.setError("請輸入日期，例如 2026/01/18");
            return;
        }
        if (date.isAfter(today)) {
            input.setError("造訪日期不能在未來");
            return;
        }
        input.setError(null);
        CheckInApi.Request r = request();
        // 今天的話不送時間，由後端填現在 / For today send nothing; the backend uses the current time
        if (date.isBefore(today)) {
            r.takenAt = date.atTime(12, 0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
        submit(r);
    }

    private CheckInApi.Request request() {
        CheckInApi.Request r = new CheckInApi.Request();
        r.placeId = place.id;
        r.method = method;
        return r;
    }

    private int distanceTo(double lat, double lng) {
        float[] out = new float[1];
        Location.distanceBetween(lat, lng, place.latitude, place.longitude, out);
        return Math.round(out[0]);
    }

    private static String distanceText(int meters) {
        return meters < 1000 ? meters + " m" : String.format(Locale.US, "%.1f km", meters / 1000.0);
    }

    // 檢查通過，可以送出 / Checks passed; ready to send
    private void pass(CheckInApi.Request r) {
        pending = r;
        note("檢查通過，按「完成打卡」送出後會列入排行榜。", true);
        setNext("完成打卡", true);
    }

    // 沒通過：顯示原因，按鈕變成重試 / Failed: show why; the button becomes a retry
    private void fail(String reason) {
        pending = null;
        note(reason, false);
        setNext(PHOTO.equals(method) && place != null ? "選擇照片" : "重新檢查", true);
    }

    // ===== 送出到後端 / Send to the backend =====

    private void submit(CheckInApi.Request r) {
        setNext("送出中…", false);
        session++;
        int startedIn = session;
        checkInApi.create(r).enqueue(new Callback<CheckInApi.Result>() {
            @Override
            public void onResponse(@NonNull Call<CheckInApi.Result> call, @NonNull Response<CheckInApi.Result> response) {
                if (!isCurrent(startedIn)) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    result = response.body();
                    goTo(2);
                } else if (response.code() == 422) {
                    reject(rejectionReason(response));
                } else {
                    sendFailed("後端發生錯誤（" + response.code() + "），這次打卡沒有儲存。");
                }
            }

            @Override
            public void onFailure(@NonNull Call<CheckInApi.Result> call, @NonNull Throwable t) {
                if (isCurrent(startedIn)) {
                    sendFailed("連不到後端，無法確認這次打卡是否已儲存，請確認網路後再試一次。");
                }
            }
        });
    }

    // 後端擋下：要重新檢查 / Rejected by the backend: check again
    private void reject(String reason) {
        if (MANUAL.equals(method)) {
            sendFailed(reason);
        } else {
            fail(reason);
        }
    }

    // 沒送成功：保留檢查結果，可以直接再送一次 / Not sent: keep the result so it can be sent again
    private void sendFailed(String reason) {
        note(reason, false);
        setNext("完成打卡", true);
    }

    private static String rejectionReason(Response<?> response) {
        try (okhttp3.ResponseBody body = response.errorBody()) {
            CheckInApi.Rejection r = new Gson().fromJson(body.charStream(), CheckInApi.Rejection.class);
            if (r != null && r.reason != null) {
                return r.reason;
            }
        } catch (RuntimeException ignored) {
            // 格式不對就用下面的預設訊息 / Fall back to the default message below
        }
        return "沒有通過防作弊檢查。";
    }

    private void note(String text, boolean ok) {
        TextView note = findViewById(R.id.text_verify_note);
        note.setText(text);
        note.setBackgroundResource(ok ? R.drawable.bg_note_verified : R.drawable.bg_note_backfill);
        note.setTextColor(Ui.color(this, ok ? R.color.status_verified_text : R.color.status_backfill_text));
    }

    private LinearLayout clearChecks() {
        LinearLayout checks = findViewById(R.id.list_checks);
        checks.removeAllViews();
        return checks;
    }

    private void addCheck(LinearLayout list, String label, String value, boolean ok) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_check_row, list, false);
        ImageView icon = row.findViewById(R.id.image_icon);
        icon.setImageResource(ok ? R.drawable.ic_check : R.drawable.ic_warn);
        Ui.tint(icon, R.color.text_on_dark);
        Ui.tintBackground(icon, ok ? R.color.forest : R.color.status_backfill_dot);
        ((TextView) row.findViewById(R.id.text_label)).setText(label);
        ((TextView) row.findViewById(R.id.text_value)).setText(value);
        list.addView(row);
    }

    // 步驟 3：完成畫面 / Step 3: done
    private void showDone() {
        boolean verified = result.verified;
        // 只有通過驗證的 GPS 打卡能寄明信片 / Only a verified GPS check-in may send a postcard
        View postcard = findViewById(R.id.btn_send_postcard);
        postcard.setVisibility(verified && GPS.equals(method) ? View.VISIBLE : View.GONE);
        postcard.setOnClickListener(v -> startActivity(
                PostcardWriteActivity.intent(this, result.id, result.checkedInAt, place)));
        ImageView pin = findViewById(R.id.image_done_pin);
        Ui.tint(pin, verified ? R.color.forest : R.color.status_backfill_dot);
        Ui.tintBackground(pin, verified ? R.color.sage : R.color.status_backfill_bg);
        ((TextView) findViewById(R.id.text_done_place)).setText(placeName + " · 第 " + result.visitNumber + " 次造訪");
        Ui.verifyTag(findViewById(R.id.text_done_tag), verified, verified ? "已驗證 · 列入排行榜" : "補登 · 不列入排行榜");

        // 徽章要等第 4 份的 API，先用示範資料 / Badges wait for share 4's API; demo data for now
        ImageView badge = findViewById(R.id.image_badge);
        Ui.tint(badge, R.color.rarity_epic);
        Ui.tintBackground(badge, R.color.rarity_epic_bg);
        ((TextView) findViewById(R.id.text_badge_head)).setText(
                verified ? "獲得新徽章（示範資料）" : "補登不會獲得稀有徽章，這枚徽章仍未解鎖（示範資料）");
    }
}

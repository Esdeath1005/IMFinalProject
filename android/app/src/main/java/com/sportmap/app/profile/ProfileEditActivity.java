package com.sportmap.app.profile;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.Profile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/**
 * 畫面 16 編輯個人資料（工作包 B），已接後端：
 * 頭像（上傳照片／移除）、暱稱、使用者名稱 @ID（即時檢查有沒有人用）、自我介紹、所在地區、生日、性別（選填）、
 * 常玩的運動。按「儲存」存到後端並跳「已更新」；「預覽」看別人看到的個人頁。
 * 稱號與紀念牆精選徽章屬於工作包 G，目前仍是示範資料。
 *
 * Screen 16: edit profile (work package B), wired to the backend: avatar upload/remove, nickname, @username with a
 * live availability check, bio, region, birthday, gender (optional) and favorite sports. "Save" stores the changes;
 * "Preview" shows the public profile. Titles and featured badges belong to package G and are still demo data.
 */
public class ProfileEditActivity extends SimplePageActivity {

    private static final String[] BADGES = {"雪季限定", "百岳初登", "夜行者", "初次點亮"};
    private static final int[] BADGE_ICONS = {R.drawable.ic_snow, R.drawable.ic_mountain, R.drawable.ic_moon, R.drawable.ic_pin_outline};
    private static final int[] BADGE_INK = {R.color.rarity_epic, R.color.rarity_rare, R.color.rarity_common, R.color.rarity_common};
    private static final int[] BADGE_BG = {R.color.rarity_epic_bg, R.color.rarity_rare_bg, R.color.rarity_common_bg, R.color.rarity_common_bg};
    private static final String[] GENDERS = {"MALE", "FEMALE", "OTHER", "UNDISCLOSED"};
    private static final String[] GENDER_LABELS = {"男", "女", "其他", "不透露"};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String> featured = new ArrayList<>(List.of("雪季限定", "百岳初登", "夜行者"));

    private LinearLayout avatarRow;
    private TextInputLayout nameField;
    private TextInputLayout usernameField;
    private TextInputLayout bioField;
    private TextInputLayout regionField;
    private TextView birthdayValue;
    private ChipGroup genderGroup;
    private ChipGroup sportsGroup;
    private GridLayout badgeGrid;
    private TextView badgeTitle;
    private TextView badgeHint;
    private MaterialButton save;
    private boolean warn = false;

    private Profile loaded;
    private String birthday;          // yyyy-MM-dd 或 null / or null
    private String originalUsername = "trail_walker";
    private boolean filling = false;  // 載入資料時不要標成未儲存 / Don't mark unsaved while filling in

    // 選照片 / Photo picker
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    uploadAvatar(uri);
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("編輯個人資料");
        filling = true;

        // 頭像＋更換／移除 / Avatar with change and remove buttons
        avatarRow = new LinearLayout(this);
        avatarRow.setGravity(Gravity.CENTER_VERTICAL);
        avatarRow.addView(Avatars.create(this, "山林小徑", null, 72, 0));
        MaterialButton change = outlined("更換頭像");
        change.setId(R.id.btn_change_avatar);
        change.setOnClickListener(v -> {
            if (Pages.requireSignIn(this)) {
                pickPhoto.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
        clp.setMarginStart(Ui.dp(this, 14));
        avatarRow.addView(change, clp);
        TextView remove = text("移除", 14, true, R.color.status_backfill_text);
        remove.setGravity(Gravity.CENTER);
        remove.setMinHeight(Ui.dp(this, 44));
        remove.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        remove.setOnClickListener(v -> {
            if (Pages.requireSignIn(this)) {
                Api.call(api.removeAvatar(), this, me -> {
                    fill(me);
                    Pages.saved(this);
                }, Api.toast(this));
            }
        });
        avatarRow.addView(remove);
        content.addView(avatarRow, matchWrap(6));

        nameField = input("暱稱", "山林小徑", false, 12);
        nameField.setId(R.id.field_nickname);
        content.addView(nameField, matchWrap(16));

        usernameField = input("使用者名稱", "trail_walker", false, 21);
        usernameField.setId(R.id.field_username);
        usernameField.setPrefixText("@");
        usernameField.setHelperText("3～20 字，小寫英文開頭，可用英文、數字、底線、句點");
        content.addView(usernameField, matchWrap(12));
        Fields.watch(usernameField, () -> {
            if (!filling) {
                handler.removeCallbacksAndMessages("check");
                handler.postAtTime(this::checkUsername, "check", android.os.SystemClock.uptimeMillis() + 500);
            }
        });

        bioField = input("自我介紹", "週末爬山、平日晨跑。目標是蓋滿 22 縣市的章！", true, 150);
        bioField.setCounterEnabled(true);
        bioField.setCounterMaxLength(150);
        content.addView(bioField, matchWrap(12));

        // 居住縣市：從 22 縣市清單選（規格第 3 節），樣式沿用同一頁的輸入框，點了跳出選單
        // County: picked from the 22 counties (spec section 3); same input style, tapping opens a list
        regionField = input("居住縣市（選填）", "", false, 4);
        regionField.setId(R.id.field_region);
        regionField.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        if (regionField.getEditText() != null) {
            regionField.getEditText().setFocusable(false);
            regionField.getEditText().setCursorVisible(false);
            regionField.getEditText().setOnClickListener(v -> pickCounty());
        }
        regionField.setEndIconOnClickListener(v -> pickCounty());
        content.addView(regionField, matchWrap(12));

        // 生日（選填）/ Birthday (optional)
        LinearLayout birthdayRow = new LinearLayout(this);
        birthdayRow.setGravity(Gravity.CENTER_VERTICAL);
        birthdayRow.setBackgroundResource(R.drawable.bg_card);
        birthdayRow.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        birthdayRow.setMinimumHeight(Ui.dp(this, 52));
        birthdayRow.addView(text("生日（選填）", 15, false, R.color.text_primary),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        birthdayValue = text("未設定", 14, true, R.color.forest);
        birthdayValue.setId(R.id.text_birthday);
        birthdayValue.setMinHeight(Ui.dp(this, 44));
        birthdayValue.setGravity(Gravity.CENTER_VERTICAL);
        birthdayValue.setOnClickListener(v -> pickBirthday());
        birthdayRow.addView(birthdayValue);
        TextView clear = text("清除", 13, false, R.color.text_secondary);
        clear.setMinHeight(Ui.dp(this, 44));
        clear.setGravity(Gravity.CENTER_VERTICAL);
        clear.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 4), 0);
        clear.setOnClickListener(v -> {
            birthday = null;
            showBirthday();
            markUnsaved();
        });
        birthdayRow.addView(clear);
        content.addView(birthdayRow, matchWrap(12));

        addSection(content, "性別（選填）");
        genderGroup = chips(GENDER_LABELS, true, false);
        genderGroup.setId(R.id.chips_gender);
        content.addView(genderGroup, matchWrap(6));

        addSection(content, "常玩的運動（可複選）");
        String[] sportLabels = new String[Sports.ORDER.length];
        for (int i = 0; i < Sports.ORDER.length; i++) {
            sportLabels[i] = Sports.label(Sports.ORDER[i]);
        }
        sportsGroup = chips(sportLabels, false, false);
        sportsGroup.setId(R.id.chips_sports);
        ((Chip) sportsGroup.getChildAt(0)).setChecked(true);
        ((Chip) sportsGroup.getChildAt(2)).setChecked(true);
        content.addView(sportsGroup, matchWrap(6));

        // 以下屬於工作包 G（示範資料）/ Owned by package G (demo data)
        addSection(content, "配戴稱號");
        ChipGroup titles = chips(new String[]{"北台灣山友", "雪地行者", "破曉跑者"}, true, true);
        ((Chip) titles.getChildAt(0)).setChecked(true);
        content.addView(titles, matchWrap(6));

        badgeTitle = addSection(content, "");
        badgeGrid = new GridLayout(this);
        badgeGrid.setColumnCount(4);
        content.addView(badgeGrid, matchWrap(8));
        badgeHint = text("", 12, false, R.color.text_secondary);
        content.addView(badgeHint, matchWrap(6));
        renderBadges();

        MaterialButton preview = addBottomSecondary("預覽", 1f);
        preview.setId(R.id.btn_preview);
        preview.setOnClickListener(v -> startActivity(new Intent(this, ProfilePreviewActivity.class)));
        save = addBottomPrimary("儲存", 2f);
        save.setId(R.id.btn_save_profile);
        save.setOnClickListener(v -> saveAll());

        filling = false;
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            return;
        }
        Api.call(api.me(), this, this::fill, Api.toast(this));
    }

    // 把後端資料填進表單 / Fill the form with the backend's data
    private void fill(Profile me) {
        filling = true;
        loaded = me;
        originalUsername = me.username;
        avatarRow.removeViewAt(0);
        avatarRow.addView(Avatars.create(this, me.displayName, me.avatarUrl, 72, 0), 0);
        setText(nameField, me.displayName);
        setText(usernameField, me.username);
        usernameField.setError(null);
        setText(bioField, me.bio == null ? "" : me.bio);
        setText(regionField, me.region == null ? "" : me.region);
        birthday = me.birthday;
        showBirthday();
        genderGroup.clearCheck();
        for (int i = 0; i < GENDERS.length; i++) {
            if (GENDERS[i].equals(me.gender)) {
                ((Chip) genderGroup.getChildAt(i)).setChecked(true);
            }
        }
        for (int i = 0; i < Sports.ORDER.length; i++) {
            ((Chip) sportsGroup.getChildAt(i)).setChecked(me.favoriteSports != null && me.favoriteSports.contains(Sports.ORDER[i]));
        }
        filling = false;
        save.setText("儲存");
        save.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest_dark)));
    }

    private void showBirthday() {
        birthdayValue.setText(birthday == null ? "未設定" : birthday.replace('-', '/'));
    }

    private void pickBirthday() {
        LocalDate initial = birthday == null ? LocalDate.of(2003, 1, 1) : LocalDate.parse(birthday);
        DatePickerDialog dialog = new DatePickerDialog(this, (view, y, m, d) -> {
            birthday = LocalDate.of(y, m + 1, d).toString();
            showBirthday();
            markUnsaved();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    // @ID 即時檢查 / Live @username check
    private void checkUsername() {
        String name = Fields.text(usernameField).trim().toLowerCase();
        if (name.isEmpty() || name.equals(originalUsername)) {
            usernameField.setError(null);
            usernameField.setHelperText("3～20 字，小寫英文開頭，可用英文、數字、底線、句點");
            return;
        }
        Api.call(api.usernameAvailable(name), this, r -> {
            if (r.available) {
                usernameField.setError(null);
                usernameField.setHelperText("✓ @" + r.username + " 可以使用");
            } else {
                usernameField.setError(r.reason);
            }
        }, e -> { });
    }

    private void saveAll() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        String name = Fields.text(nameField).trim();
        if (name.isEmpty()) {
            nameField.setError("暱稱不能空白");
            return;
        }
        nameField.setError(null);
        Map<String, Object> changes = new HashMap<>();
        changes.put("displayName", name);
        changes.put("bio", Fields.text(bioField).trim());
        changes.put("region", Fields.text(regionField).trim());
        if (birthday == null) {
            changes.put("clearBirthday", true);
        } else {
            changes.put("birthday", birthday);
        }
        int g = checkedIndex(genderGroup);
        changes.put("gender", g < 0 ? "" : GENDERS[g]);
        List<String> sports = new ArrayList<>();
        for (int i = 0; i < Sports.ORDER.length; i++) {
            if (((Chip) sportsGroup.getChildAt(i)).isChecked()) {
                sports.add(Sports.ORDER[i]);
            }
        }
        changes.put("favoriteSports", sports);

        save.setEnabled(false);
        save.setText("儲存中…");
        String newUsername = Fields.text(usernameField).trim().toLowerCase();
        Runnable saveRest = () -> Api.call(api.updateMe(changes), this, me -> {
            fill(me);
            Session.updateNames(me.username, me.displayName);
            save.setEnabled(true);
            save.setText("已儲存");
            save.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest)));
            Pages.saved(this);
        }, this::saveFailed);
        if (!newUsername.isEmpty() && !newUsername.equals(originalUsername)) {
            Map<String, Object> body = new HashMap<>();
            body.put("username", newUsername);
            Api.call(api.changeUsername(body), this, me -> saveRest.run(), e -> {
                usernameField.setError(e.message);
                saveFailed(e);
            });
        } else {
            saveRest.run();
        }
    }

    private void saveFailed(com.sportmap.app.common.network.ApiError e) {
        save.setEnabled(true);
        save.setText("儲存");
        Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show();
    }

    // ===== 頭像上傳 / Avatar upload =====

    // 縮到最長邊 1024px、JPEG 85% 再上傳，避免超過 5 MB / Shrink to 1024 px JPEG before uploading (5 MB limit)
    private void uploadAvatar(Uri uri) {
        Toast.makeText(this, "上傳中…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            byte[] jpeg = null;
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1024) {
                    sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                Bitmap bitmap;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    bitmap = BitmapFactory.decodeStream(in, null, opts);
                }
                if (bitmap != null) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
                    jpeg = out.toByteArray();
                }
            } catch (Exception ignored) {
                jpeg = null;
            }
            byte[] result = jpeg;
            handler.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (result == null) {
                    Toast.makeText(this, "讀不到這張照片，請換一張", Toast.LENGTH_SHORT).show();
                    return;
                }
                RequestBody body = RequestBody.create(MediaType.parse("image/jpeg"), result);
                MultipartBody.Part part = MultipartBody.Part.createFormData("file", "avatar.jpg", body);
                Api.call(api.uploadAvatar(part), this, me -> {
                    fill(me);
                    Pages.saved(this);
                }, Api.toast(this));
            });
        }).start();
    }

    // ===== 元件 / Widgets =====

    private MaterialButton outlined(String label) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setTextColor(Ui.color(this, R.color.forest));
        b.setStrokeColorResource(R.color.forest);
        b.setCornerRadius(Ui.dp(this, 19));
        return b;
    }

    // 縣市選單：第一項「不公開」清空 / County list; the first item, 不公開, clears it
    private void pickCounty() {
        String[] items = new String[TaiwanCounties.ALL.length + 1];
        items[0] = "不公開";
        System.arraycopy(TaiwanCounties.ALL, 0, items, 1, TaiwanCounties.ALL.length);
        String current = Fields.text(regionField).trim();
        int checked = 0;
        for (int i = 1; i < items.length; i++) {
            if (items[i].equals(current)) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("居住縣市")
                .setSingleChoiceItems(items, checked, (dialog, which) -> {
                    setText(regionField, which == 0 ? "" : items[which]);
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private TextInputLayout input(String hint, String value, boolean multi, int maxLength) {
        TextInputLayout layout = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setText(value);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        if (multi) {
            edit.setMinLines(3);
            edit.setGravity(Gravity.TOP);
        } else {
            edit.setSingleLine(true);
        }
        layout.addView(edit);
        Fields.watch(layout, this::markUnsaved);
        return layout;
    }

    private static void setText(TextInputLayout layout, String s) {
        if (layout.getEditText() != null) {
            layout.getEditText().setText(s);
        }
    }

    private ChipGroup chips(String[] labels, boolean single, boolean required) {
        ChipGroup group = new ChipGroup(this);
        group.setSingleSelection(single);
        group.setSelectionRequired(required);
        group.setChipSpacingHorizontal(Ui.dp(this, 6));
        for (String label : labels) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(label);
            chip.setOnCheckedChangeListener((b, c) -> markUnsaved());
            group.addView(chip);
        }
        return group;
    }

    private static int checkedIndex(ChipGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            if (((Chip) group.getChildAt(i)).isChecked()) {
                return i;
            }
        }
        return -1;
    }

    private void markUnsaved() {
        if (save != null && !filling) {
            save.setText("儲存");
            save.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest_dark)));
        }
    }

    // 精選徽章：點一下加入／移除，已滿 3 枚就提示 / Featured badges: tap to add or remove; warn when three are chosen
    private void renderBadges() {
        badgeTitle.setText("紀念牆精選徽章（已選 " + featured.size() + " / 3）");
        badgeHint.setText(warn ? "最多選 3 枚，請先取消一枚再選。" : "點選徽章加入或移除，數字是在紀念牆上的順序。（徽章資料由成就功能提供，目前為示範）");
        badgeHint.setTextColor(Ui.color(this, warn ? R.color.status_backfill_text : R.color.text_secondary));
        badgeGrid.removeAllViews();
        for (int i = 0; i < BADGES.length; i++) {
            final String name = BADGES[i];
            int order = featured.indexOf(name);
            boolean on = order >= 0;

            FrameLayout tile = new FrameLayout(this);
            tile.setBackgroundResource(on ? R.drawable.bg_card_selected : R.drawable.bg_card);
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setContentDescription(name + (on ? "，已選第 " + (order + 1) + " 個" : "，未選"));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            ImageView icon = new ImageView(this);
            icon.setImageResource(BADGE_ICONS[i]);
            icon.setBackgroundResource(R.drawable.bg_circle);
            Ui.tintBackground(icon, BADGE_BG[i]);
            Ui.tint(icon, BADGE_INK[i]);
            int p = Ui.dp(this, 10);
            icon.setPadding(p, p, p, p);
            col.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
            TextView n = text(name, 12, true, R.color.text_primary);
            n.setGravity(Gravity.CENTER_HORIZONTAL);
            n.setPadding(0, Ui.dp(this, 4), 0, 0);
            col.addView(n);
            tile.addView(col);
            if (on) {
                TextView num = text(String.valueOf(order + 1), 11, true, R.color.text_on_dark);
                num.setGravity(Gravity.CENTER);
                num.setBackgroundResource(R.drawable.bg_circle);
                Ui.tintBackground(num, R.color.forest);
                FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.TOP | Gravity.END);
                nlp.setMargins(0, Ui.dp(this, 6), Ui.dp(this, 6), 0);
                tile.addView(num, nlp);
            }
            tile.setOnClickListener(v -> {
                if (featured.contains(name)) {
                    featured.remove(name);
                    warn = false;
                } else if (featured.size() >= 3) {
                    warn = true;
                } else {
                    featured.add(name);
                    warn = false;
                }
                markUnsaved();
                renderBadges();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            int m = Ui.dp(this, 4);
            lp.setMargins(m, m, m, m);
            badgeGrid.addView(tile, lp);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** 測試用 / For tests */
    public List<String> getFeatured() {
        return featured;
    }

    /** 測試用：目前生日 / For tests: the current birthday */
    public String getBirthday() {
        return birthday;
    }

    /** 文字改變時呼叫 / Calls back whenever text changes */
    static final class Fields {
        private Fields() {
        }

        static String text(TextInputLayout layout) {
            CharSequence s = layout.getEditText() == null ? null : layout.getEditText().getText();
            return s == null ? "" : s.toString();
        }

        static void watch(TextInputLayout layout, Runnable onChange) {
            if (layout.getEditText() == null) {
                return;
            }
            layout.getEditText().addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    onChange.run();
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {
                }
            });
        }
    }
}

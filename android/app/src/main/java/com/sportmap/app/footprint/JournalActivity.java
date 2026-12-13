package com.sportmap.app.footprint;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.map.PlaceDetailActivity;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 6 日誌詳情／寫日誌（工作包 E）。右上角按鈕切換「檢視」與「編輯」。
 * 從時間軸帶入打卡 id 時，內容從後端讀取、按「儲存」寫回後端；沒有 id 時顯示示範資料。
 * 相簿與軌跡要等照片上傳功能，有 id 時先隱藏。
 *
 * Screen 6: journal detail and editor (work package E). The top-right button switches between
 * viewing and editing. With a check-in id from the timeline, contents load from and save to the
 * backend; without one, demo data is shown. The album and track wait for photo upload and are hidden
 * when there is an id.
 */
public class JournalActivity extends BaseActivity {

    public static final String EXTRA_PLACE = "place";
    public static final String EXTRA_CHECKIN_ID = "checkin_id";

    private static final String[] WEEKDAYS = {"週一", "週二", "週三", "週四", "週五", "週六", "週日"};
    private static final String[] TAG_KEYS = {"天氣", "心情", "難度感受"};

    // 測試時可以換成假的 / Replaced with a fake in tests
    @VisibleForTesting
    public static JournalApi api = ApiClient.create(JournalApi.class);

    // 照片示意圖 / Placeholder photos
    private static final int[] PHOTOS = {R.drawable.photo_snow, R.drawable.photo_forest, R.drawable.photo_sunset,
            R.drawable.photo_peak, R.drawable.photo_deep, R.drawable.photo_clay};

    // 標籤群組與選項 / Tag groups and their options
    private final Map<String, String[]> tagOptions = new LinkedHashMap<>();
    // 目前選的標籤 / Currently chosen tags
    private final Map<String, String> tags = new LinkedHashMap<>();

    private boolean editing = false;
    private String title = "合歡山主峰 雪季登頂";
    private String note = "清晨五點從松雪樓出發，步道上的積雪大概到腳踝。登頂時剛好雲海散開，可以看到奇萊北峰。這是第三次來，但第一次遇到下雪！";
    private String place;

    private long checkInId;                 // 0 = 示範資料 / 0 = demo data
    private JournalApi.Journal journal;     // 後端讀到的內容 / What the backend returned
    private boolean loadFailed = false;
    private boolean saving = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_journal);

        place = getIntent().getStringExtra(EXTRA_PLACE);
        if (place == null) {
            place = "合歡山主峰";
        }
        tagOptions.put("天氣", new String[]{"晴", "多雲", "雨", "雪"});
        tagOptions.put("心情", new String[]{"超開心", "還不錯", "好累"});
        tagOptions.put("難度感受", new String[]{"輕鬆", "剛好", "吃力"});
        checkInId = getIntent().getLongExtra(EXTRA_CHECKIN_ID, 0);

        if (isDemo()) {
            // 示範資料 / Demo data
            tags.put("天氣", "晴");
            tags.put("心情", "超開心");
            tags.put("難度感受", "輕鬆");
            buildAlbum();
            buildTrackStats();
            buildDemoRecord();
            buildEditPhotos();
            buildTagPickers();
        } else {
            for (int id : new int[]{R.id.row_photos_top, R.id.row_photos_bottom, R.id.card_track,
                    R.id.text_edit_photos_title, R.id.scroll_edit_photos, R.id.card_track_linked}) {
                findViewById(id).setVisibility(View.GONE);
            }
            title = "讀取中…";
            note = "";
            load();
        }

        findViewById(R.id.btn_edit).setOnClickListener(v -> toggleEdit());
        findViewById(R.id.btn_view_place).setOnClickListener(v -> startActivity(
                new Intent(this, PlaceDetailActivity.class).putExtra(PlaceDetailActivity.EXTRA_NAME, place)));
        findViewById(R.id.btn_share).setOnClickListener(v ->
                Toast.makeText(this, "分享功能開發中", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btn_add_photo).setOnClickListener(v ->
                Toast.makeText(this, "選擇照片功能開發中", Toast.LENGTH_SHORT).show());
        render();
    }

    // 檢視 ↔ 編輯；按「儲存」時把輸入內容存回來 / View ↔ edit; "Save" keeps what was typed
    private void toggleEdit() {
        if (editing && !isDemo()) {
            save();
            return;
        }
        if (editing) {
            title = text(R.id.edit_title, title);
            note = text(R.id.edit_note, note);
        } else if (!isDemo()) {
            ((TextInputEditText) findViewById(R.id.edit_title)).setText(journal.title);
            ((TextInputEditText) findViewById(R.id.edit_note)).setText(journal.note);
        } else {
            ((TextInputEditText) findViewById(R.id.edit_title)).setText(title);
            ((TextInputEditText) findViewById(R.id.edit_note)).setText(note);
        }
        editing = !editing;
        showMode();
    }

    private void showMode() {
        TransitionManager.beginDelayedTransition(findViewById(R.id.journal_root), new Fade().setDuration(180));
        render();
    }

    private String text(int id, String fallback) {
        CharSequence s = ((TextInputEditText) findViewById(id)).getText();
        return s == null || s.toString().trim().isEmpty() ? fallback : s.toString().trim();
    }

    private void render() {
        findViewById(R.id.group_view).setVisibility(editing ? View.GONE : View.VISIBLE);
        findViewById(R.id.group_edit).setVisibility(editing ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.text_header)).setText(editing ? "編輯日誌" : "日誌");

        // 編輯鈕：檢視時沙色、編輯時深綠「儲存」/ Edit button: sand when viewing, dark green "Save" when editing
        MaterialButton edit = findViewById(R.id.btn_edit);
        edit.setText(saving ? "儲存中…" : editing ? "儲存" : "編輯");
        // 讀取中、讀取失敗、儲存中都不能按 / Disabled while loading, after a failed load, and while saving
        edit.setEnabled(isDemo() || (journal != null && !saving));
        edit.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, editing ? R.color.forest_dark : R.color.sand)));
        edit.setTextColor(Ui.color(this, editing ? R.color.text_on_dark : R.color.text_primary));

        ChipGroup viewTags = findViewById(R.id.group_view_tags);
        viewTags.removeAllViews();
        if (isDemo()) {
            ((TextView) findViewById(R.id.text_meta)).setText("2026/01/18 週日 · 南投縣 · 登山");
            ((TextView) findViewById(R.id.text_title)).setText(title);
            ((TextView) findViewById(R.id.text_note)).setText(note);
            addViewTag(viewTags, "天氣 " + tags.get("天氣") + " · -2°C");
            addViewTag(viewTags, "心情 " + tags.get("心情"));
            addViewTag(viewTags, "難度 " + tags.get("難度感受"));
            return;
        }
        if (journal == null) {
            ((TextView) findViewById(R.id.text_meta)).setText(place);
            ((TextView) findViewById(R.id.text_title)).setText(loadFailed ? "讀不到這篇日誌" : "讀取中…");
            ((TextView) findViewById(R.id.text_note)).setText(loadFailed ? "連不到後端，請確認網路後再回來看看。" : "");
            return;
        }
        ((TextView) findViewById(R.id.text_meta)).setText(meta(journal));
        ((TextView) findViewById(R.id.text_title)).setText(
                journal.title != null ? journal.title : journal.placeName + "（還沒有標題）");
        ((TextView) findViewById(R.id.text_note)).setText(
                journal.note != null ? journal.note : "還沒有寫心得，按右上角「編輯」開始寫。");
        // 沒選的標籤不顯示 / Unchosen tags are not shown
        if (journal.weather != null) {
            addViewTag(viewTags, "天氣 " + journal.weather);
        }
        if (journal.mood != null) {
            addViewTag(viewTags, "心情 " + journal.mood);
        }
        if (journal.difficulty != null) {
            addViewTag(viewTags, "難度 " + journal.difficulty);
        }
    }

    private boolean isDemo() {
        return checkInId <= 0;
    }

    // ===== 後端 / Backend =====

    private void load() {
        api.get(checkInId).enqueue(new Callback<JournalApi.Journal>() {
            @Override
            public void onResponse(@NonNull Call<JournalApi.Journal> call, @NonNull Response<JournalApi.Journal> response) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    show(response.body());
                } else {
                    loadFailed = true;
                    render();
                }
            }

            @Override
            public void onFailure(@NonNull Call<JournalApi.Journal> call, @NonNull Throwable t) {
                if (!isFinishing() && !isDestroyed()) {
                    loadFailed = true;
                    render();
                }
            }
        });
    }

    private void show(JournalApi.Journal loaded) {
        journal = loaded;
        place = loaded.placeName;
        tags.clear();
        putTag("天氣", loaded.weather);
        putTag("心情", loaded.mood);
        putTag("難度感受", loaded.difficulty);
        LinearLayout pickers = findViewById(R.id.group_tag_pickers);
        pickers.removeAllViews();
        buildTagPickers();
        buildRecord(loaded);
        render();
    }

    private void putTag(String key, @Nullable String value) {
        if (value != null) {
            tags.put(key, value);
        }
    }

    // 按「儲存」：送到後端，成功才離開編輯模式；失敗時保留打的字
    // "Save": send to the backend and leave edit mode only on success; keep the typed text on failure
    private void save() {
        JournalApi.Content content = new JournalApi.Content();
        content.title = text(R.id.edit_title, null);
        content.note = text(R.id.edit_note, null);
        content.weather = tags.get(TAG_KEYS[0]);
        content.mood = tags.get(TAG_KEYS[1]);
        content.difficulty = tags.get(TAG_KEYS[2]);
        saving = true;
        render();
        api.save(checkInId, content).enqueue(new Callback<JournalApi.Journal>() {
            @Override
            public void onResponse(@NonNull Call<JournalApi.Journal> call, @NonNull Response<JournalApi.Journal> response) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                saving = false;
                if (response.isSuccessful() && response.body() != null) {
                    journal = response.body();
                    editing = false;
                    showMode();
                } else {
                    saveFailed(response.code() == 400 ? "標題或心得太長了，請縮短一點" : "儲存失敗（" + response.code() + "）");
                }
            }

            @Override
            public void onFailure(@NonNull Call<JournalApi.Journal> call, @NonNull Throwable t) {
                if (!isFinishing() && !isDestroyed()) {
                    saving = false;
                    saveFailed("連不到後端，日誌還沒儲存，請確認網路後再按一次「儲存」");
                }
            }
        });
    }

    private void saveFailed(String message) {
        render();
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    // 例如「2026/01/18 週日 · 南投縣 · 登山」/ e.g. "2026/01/18 Sun · county · sport"
    private static String meta(JournalApi.Journal j) {
        String date = "";
        LocalDateTime time = parse(j.checkedInAt);
        if (time != null) {
            date = time.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")) + " "
                    + WEEKDAYS[time.getDayOfWeek().getValue() - 1] + " · ";
        }
        return date + j.county + " · " + Sports.label(j.sportType);
    }

    @Nullable
    private static LocalDateTime parse(@Nullable String s) {
        try {
            return s == null ? null : LocalDateTime.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private void addViewTag(ChipGroup group, String text) {
        TextView tag = new TextView(this);
        tag.setText(text);
        tag.setTextSize(12);
        tag.setTextColor(Ui.color(this, R.color.text_primary));
        tag.setBackgroundResource(R.drawable.bg_tag_sand);
        int h = Ui.dp(this, 10);
        tag.setPadding(h, Ui.dp(this, 4), h, Ui.dp(this, 4));
        group.addView(tag);
    }

    // 相簿：第一張大圖佔兩列高 / Album: the first photo is two rows tall
    private void buildAlbum() {
        LinearLayout top = findViewById(R.id.row_photos_top);
        LinearLayout bottom = findViewById(R.id.row_photos_bottom);
        int gap = Ui.dp(this, 6);
        int small = (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40) - gap * 2) / 3;

        top.addView(photo(PHOTOS[0]), new LinearLayout.LayoutParams(small * 2 + gap, small * 2 + gap));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(small, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.setMarginStart(gap);
        column.addView(photo(PHOTOS[1]), new LinearLayout.LayoutParams(small, small));
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(small, small);
        second.topMargin = gap;
        column.addView(photo(PHOTOS[2]), second);
        top.addView(column, colLp);

        for (int i = 3; i < 6; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(small, small);
            if (i > 3) {
                lp.setMarginStart(gap);
            }
            bottom.addView(photo(PHOTOS[i]), lp);
        }
    }

    private ImageView photo(int drawable) {
        ImageView image = new ImageView(this);
        image.setImageResource(drawable);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundResource(R.drawable.bg_photo);
        image.setClipToOutline(true);   // 照片圓角 / Rounded photo corners
        image.setContentDescription("日誌照片");
        return image;
    }

    private void buildTrackStats() {
        LinearLayout row = findViewById(R.id.row_track_stats);
        String[][] stats = {{"距離", "2.2 km"}, {"時間", "1:48"}, {"爬升", "+312 m"}, {"最高", "3,417 m"}};
        for (String[] s : stats) {
            View box = LayoutInflater.from(this).inflate(R.layout.item_stat_box, row, false);
            box.setBackground(null);
            ((TextView) box.findViewById(R.id.text_label)).setText(s[0]);
            TextView value = box.findViewById(R.id.text_value);
            value.setText(s[1]);
            value.setTextSize(15);
            row.addView(box);
        }
    }

    private void buildDemoRecord() {
        String[][] rows = {{"驗證方式", "GPS 已驗證"}, {"抵達時間", "06:42"}, {"與地點距離", "38 m"}, {"這次獲得", "雪季限定徽章（史詩）"}};
        addRecordRows(rows, true);
    }

    // 打卡紀錄卡片：驗證方式、時間、距離 / Check-in record card: method, time, distance
    private void buildRecord(JournalApi.Journal j) {
        String method = "GPS".equals(j.method) ? "GPS 已驗證" : "PHOTO".equals(j.method) ? "照片驗證" : "補登";
        LocalDateTime time = parse(j.checkedInAt);
        String when = time == null ? "—" : "MANUAL".equals(j.method)
                ? time.format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                : time.format(DateTimeFormatter.ofPattern("HH:mm"));
        String[][] rows = j.distanceM == null
                ? new String[][]{{"驗證方式", method}, {"打卡時間", when}}
                : new String[][]{{"驗證方式", method}, {"打卡時間", when}, {"與地點距離", j.distanceM + " m"}};
        addRecordRows(rows, j.verified);
    }

    private void addRecordRows(String[][] rows, boolean verified) {
        LinearLayout list = findViewById(R.id.list_record);
        for (String[] r : rows) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_record_row, list, false);
            ((TextView) row.findViewById(R.id.text_label)).setText(r[0]);
            TextView value = row.findViewById(R.id.text_value);
            value.setText(r[1]);
            if ("驗證方式".equals(r[0])) {
                value.setTextColor(Ui.color(this, verified ? R.color.status_verified_text : R.color.status_backfill_text));
                value.setTypeface(null, android.graphics.Typeface.BOLD);
            }
            list.addView(row);
        }
    }

    private void buildEditPhotos() {
        LinearLayout row = findViewById(R.id.row_edit_photos);
        int size = Ui.dp(this, 76);
        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginStart(Ui.dp(this, 8));
            row.addView(photo(PHOTOS[i]), lp);
        }
    }

    // 編輯模式的標籤選擇（每組單選）/ Tag pickers in edit mode (one choice per group)
    private void buildTagPickers() {
        LinearLayout container = findViewById(R.id.group_tag_pickers);
        for (Map.Entry<String, String[]> group : tagOptions.entrySet()) {
            TextView label = new TextView(this);
            label.setText(group.getKey());
            label.setTextAppearance(R.style.TextAppearance_SportMap_Section);
            label.setTextSize(14);
            label.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 6));
            container.addView(label);

            ChipGroup chips = new ChipGroup(this);
            chips.setSingleSelection(true);
            // 示範資料一定有選；真的日誌可以不選 / Demo always has a choice; a real journal may have none
            chips.setSelectionRequired(isDemo());
            chips.setChipSpacingHorizontal(Ui.dp(this, 6));
            for (String option : group.getValue()) {
                Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, chips, false);
                chip.setText(option);
                chip.setChecked(option.equals(tags.get(group.getKey())));
                chip.setOnCheckedChangeListener((b, checked) -> {
                    if (checked) {
                        tags.put(group.getKey(), option);
                    } else if (option.equals(tags.get(group.getKey()))) {
                        tags.remove(group.getKey());   // 再按一次取消 / Tap again to clear
                    }
                });
                chips.addView(chip);
            }
            container.addView(chips);
        }
    }
}

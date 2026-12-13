package com.sportmap.app.footprint;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInApi;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 5 足跡時間軸（工作包 E）：年度回顧入口、去年今天、依月份排列的打卡紀錄。
 * 紀錄從後端 GET /api/checkins 讀取；連不到後端時改顯示示範資料。
 * 年度回顧卡片與「去年今天」目前仍是示範資料。
 *
 * Screen 5: footprints timeline (work package E): year review entry, on-this-day card,
 * check-ins grouped by month. Records come from GET /api/checkins; demo data when the backend
 * is unreachable. The year review and on-this-day cards are still demo data.
 */
public class TimelineFragment extends Fragment {

    // 示範資料：日期、運動、地點、標題、距離、時間、額外數據、照片數、驗證方式
    // Demo data: date, sport, place, title, distance, time, extra, photo count, verification
    private static final String[][] DEMO = {
            {"2026-11-29", "RUN", "大佳河濱路跑", "週日晨跑，破 10K 個人紀錄", "10.5 km", "58 分", "配速 5'31\"", "2", "GPS"},
            {"2026-11-15", "BIKE", "太魯閣峽谷", "從新城騎到天祥", "18.6 km", "1 時 40 分", "+420 m", "9", "GPS"},
            {"2026-10-25", "BIKE", "日月潭環湖", "環湖一圈，風很大", "30.2 km", "2 時 15 分", "+260 m", "8", "照片驗證"},
            {"2026-10-04", "HIKE", "七星山", "主東峰連走", "4.1 km", "2 時 30 分", "+540 m", "6", "GPS"},
            {"2026-01-18", "HIKE", "合歡山主峰", "雪季登頂", "2.2 km", "1 時 48 分", "+312 m", "12", "GPS"},
    };

    private static final String[] WEEKDAYS = {"週一", "週二", "週三", "週四", "週五", "週六", "週日"};
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    // 測試時可以換成假的 / Replaced with a fake in tests
    @VisibleForTesting
    public static CheckInApi api = ApiClient.create(CheckInApi.class);

    /** 時間軸的一列 / One row of the timeline */
    private static class Row {
        long checkInId;     // 0 = 示範資料 / 0 = demo data
        LocalDateTime time;
        String sport;
        String place;
        String title;
        String stats;
        String photos;      // null = 不顯示 / null hides it
        String verifyLabel;
        boolean verified;
    }

    private final List<Row> rows = new ArrayList<>();
    private boolean loaded = false;
    private boolean demoNoticeShown = false;
    private LinearLayout list;
    private String sportFilter = null;   // null = 全部 / all

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_timeline, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.list_entries);
        view.findViewById(R.id.card_year_review).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), YearReviewActivity.class)));

        ChipGroup chips = view.findViewById(R.id.chip_group_sport);
        addChip(chips, "全部", null, true);
        for (String sport : Sports.ORDER) {
            addChip(chips, Sports.label(sport), sport, false);
        }
        showEntries();
    }

    // 每次回到這頁都重新讀，寫完日誌回來就會看到新標題
    // Reload whenever the page shows again, so a new journal title appears after editing
    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    // 向後端要打卡紀錄，失敗就用示範資料 / Load check-ins from the backend, or demo data on failure
    private void load() {
        api.list().enqueue(new Callback<List<CheckInApi.Entry>>() {
            @Override
            public void onResponse(@NonNull Call<List<CheckInApi.Entry>> call,
                                   @NonNull Response<List<CheckInApi.Entry>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    show(fromBackend(response.body()), false);
                } else {
                    show(demoRows(), true);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<CheckInApi.Entry>> call, @NonNull Throwable t) {
                if (getView() != null) {
                    show(demoRows(), true);
                }
            }
        });
    }

    private void show(List<Row> loadedRows, boolean isDemo) {
        rows.clear();
        rows.addAll(loadedRows);
        loaded = true;
        if (isDemo && !demoNoticeShown) {
            demoNoticeShown = true;
            Toast.makeText(requireContext(), "連不到後端，先顯示示範資料", Toast.LENGTH_SHORT).show();
        }
        showEntries();
    }

    private static List<Row> fromBackend(List<CheckInApi.Entry> entries) {
        List<Row> result = new ArrayList<>();
        for (CheckInApi.Entry e : entries) {
            Row r = new Row();
            try {
                r.time = LocalDateTime.parse(e.checkedInAt);
            } catch (DateTimeParseException | NullPointerException ex) {
                continue;   // 時間格式不對就略過這筆 / Skip a record with a bad time
            }
            r.sport = e.sportType;
            r.place = e.placeName;
            r.checkInId = e.id;
            r.title = e.journalTitle != null ? e.journalTitle : "第 " + e.visitNumber + " 次造訪";
            r.verified = e.verified;
            if ("GPS".equals(e.method)) {
                r.verifyLabel = "GPS 已驗證";
            } else if ("PHOTO".equals(e.method)) {
                r.verifyLabel = "照片驗證";
            } else {
                r.verifyLabel = "補登";
            }
            // 手動補登只有日期，不顯示時間 / Manual backfills only have a date, so no time is shown
            r.stats = "MANUAL".equals(e.method) ? "沒有定位資料"
                    : r.time.format(HOUR_MINUTE) + " 打卡" + (e.distanceM != null ? "    距地點 " + e.distanceM + " m" : "");
            result.add(r);
        }
        return result;
    }

    private static List<Row> demoRows() {
        List<Row> result = new ArrayList<>();
        for (String[] d : DEMO) {
            Row r = new Row();
            r.time = LocalDateTime.parse(d[0] + "T00:00:00");
            r.sport = d[1];
            r.place = d[2];
            r.title = d[3];
            r.stats = d[4] + "    " + d[5] + "    " + d[6];
            r.photos = d[7] + " 張照片";
            r.verifyLabel = d[8];
            r.verified = true;
            result.add(r);
        }
        return result;
    }

    private void addChip(ChipGroup group, String label, String sport, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, group, false);
        chip.setText(label);
        chip.setChecked(checked);
        chip.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) {
                sportFilter = sport;
                showEntries();
            }
        });
        group.addView(chip);
    }

    // 依篩選重建清單，月份變了就加月份標題 / Rebuild the list; add a month header when the month changes
    private void showEntries() {
        list.removeAllViews();
        if (!loaded) {
            addMessage("正在讀取打卡紀錄…");
            return;
        }
        String lastMonth = "";
        for (Row r : rows) {
            if (sportFilter != null && !sportFilter.equals(r.sport)) {
                continue;
            }
            String month = r.time.getYear() + " 年 " + r.time.getMonthValue() + " 月";
            if (!month.equals(lastMonth)) {
                lastMonth = month;
                TextView header = new TextView(requireContext());
                header.setText(month);
                header.setTextSize(14);
                header.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
                header.setPadding(0, Ui.dp(requireContext(), 14), 0, 0);
                list.addView(header);
            }
            list.addView(entryView(r));
        }
        if (list.getChildCount() == 0) {
            addMessage(rows.isEmpty() ? "還沒有打卡紀錄，到地圖打第一次卡吧" : "還沒有這類運動的日誌");
        }
    }

    private void addMessage(String text) {
        TextView message = new TextView(requireContext());
        message.setText(text);
        message.setTextAppearance(R.style.TextAppearance_SportMap_Secondary);
        message.setPadding(0, Ui.dp(requireContext(), 20), 0, 0);
        list.addView(message);
    }

    private View entryView(Row r) {
        View item = LayoutInflater.from(requireContext()).inflate(R.layout.item_journal_entry, list, false);
        ((TextView) item.findViewById(R.id.text_day)).setText(String.valueOf(r.time.getDayOfMonth()));
        ((TextView) item.findViewById(R.id.text_weekday)).setText(WEEKDAYS[r.time.getDayOfWeek().getValue() - 1]);
        Ui.tintBackground(item.findViewById(R.id.dot_sport), Sports.color(r.sport));
        ((TextView) item.findViewById(R.id.text_sport)).setText(Sports.label(r.sport));
        Ui.verifyTag(item.findViewById(R.id.text_verify), r.verified, r.verifyLabel);
        ((TextView) item.findViewById(R.id.text_place)).setText(r.place);
        ((TextView) item.findViewById(R.id.text_title)).setText(r.title);
        ((TextView) item.findViewById(R.id.text_stats)).setText(r.stats);
        TextView photos = item.findViewById(R.id.text_photos);
        if (r.photos == null) {
            photos.setVisibility(View.GONE);
        } else {
            photos.setText(r.photos);
        }
        item.setOnClickListener(v -> startActivity(new Intent(requireContext(), JournalActivity.class)
                .putExtra(JournalActivity.EXTRA_PLACE, r.place)
                .putExtra(JournalActivity.EXTRA_CHECKIN_ID, r.checkInId)));
        return item;
    }
}

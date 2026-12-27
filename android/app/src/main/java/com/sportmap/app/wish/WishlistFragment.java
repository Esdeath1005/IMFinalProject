package com.sportmap.app.wish;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.footprint.JournalActivity;
import com.sportmap.app.trip.TripPlanActivity;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 31 願望清單：選年份看 12 個月想去哪裡和年度達成率；去打卡後，後端會自動把願望變成「已實現」。
 * 每次回到這頁都重新讀，所以打完卡回來就會更新。連不到後端時顯示示範資料。
 *
 * Screen 31: wish list. Pick a year to see where you want to go each month and the year's completion rate. The
 * backend fulfills a wish once you check in there; the list reloads whenever it is shown again, so a new check-in
 * appears at once. Demo data is shown when the backend is unreachable.
 */
public class WishlistFragment extends Fragment {

    private static final int NO_MONTH = 0;      // 還沒排月份 / No month chosen
    private static final int AUTO_MONTH = -1;   // 載入後再決定顯示哪個月 / Decide which month to show after loading
    private static final int MAX_DOTS = 5;

    private static final String STATE_YEAR = "year";
    private static final String STATE_MONTH = "month";

    // 新增選單也用這個；測試時可以換成假的 / Also used by the add sheet; replaced with a fake in tests
    static WishApi api = ApiClient.create(WishApi.class);
    @VisibleForTesting
    static Clock clock = Clock.system(ZoneId.of("Asia/Taipei"));

    private int year;
    private int month = AUTO_MONTH;
    @Nullable
    private WishApi.YearWishes data;   // null = 還在讀 / null while loading
    private boolean isDemo;
    private boolean demoNoticeShown;
    // 換年份後，舊的回應要丟掉 / Drops answers for a year that is no longer shown
    private int loadNumber;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wishlist, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        int thisYear = today().getYear();
        year = savedInstanceState == null ? thisYear : savedInstanceState.getInt(STATE_YEAR, thisYear);
        month = savedInstanceState == null ? AUTO_MONTH : savedInstanceState.getInt(STATE_MONTH, AUTO_MONTH);

        ChipGroup years = view.findViewById(R.id.chips_wish_year);
        for (int y = thisYear - 1; y <= thisYear + 1; y++) {
            addYearChip(years, y);
        }
        view.findViewById(R.id.btn_wish_no_month).setOnClickListener(v -> {
            month = NO_MONTH;
            render();
        });
        view.findViewById(R.id.btn_wish_add).setOnClickListener(v -> openAddSheet());
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_YEAR, year);
        outState.putInt(STATE_MONTH, month);
    }

    private void addYearChip(ChipGroup group, int chipYear) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, group, false);
        chip.setId(View.generateViewId());
        // 年份由 onSaveInstanceState 自己記，不讓系統還原 / The year is saved by the fragment, not by the chip
        chip.setSaveEnabled(false);
        chip.setText(chipYear + " 年");
        chip.setChecked(chipYear == year);
        chip.setOnCheckedChangeListener((button, checked) -> {
            if (checked && chipYear != year) {
                year = chipYear;
                month = AUTO_MONTH;
                data = null;
                render();
                load();
            }
        });
        group.addView(chip);
    }

    // ===== 讀取 / Loading =====

    private void load() {
        final int number = ++loadNumber;
        final int loadedYear = year;
        api.year(loadedYear).enqueue(new Callback<WishApi.YearWishes>() {
            @Override
            public void onResponse(@NonNull Call<WishApi.YearWishes> call,
                                   @NonNull Response<WishApi.YearWishes> response) {
                if (getView() == null || number != loadNumber) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    show(response.body(), false);
                } else {
                    showDemo(response.code() == 401 ? "登入後才有自己的願望清單，先顯示示範資料" : "讀不到願望清單，先顯示示範資料");
                }
            }

            @Override
            public void onFailure(@NonNull Call<WishApi.YearWishes> call, @NonNull Throwable t) {
                if (getView() != null && number == loadNumber) {
                    showDemo("連不到後端，先顯示示範資料");
                }
            }
        });
    }

    private void showDemo(String reason) {
        if (!demoNoticeShown) {
            demoNoticeShown = true;
            toast(reason);
        }
        show(WishDemo.year(year, today()), true);
    }

    private void show(WishApi.YearWishes loaded, boolean demo) {
        if (loaded.wishes == null) {
            loaded.wishes = new ArrayList<>();
        }
        data = loaded;
        isDemo = demo;
        if (month == AUTO_MONTH) {
            month = firstMonthToShow(loaded.wishes);
        }
        render();
    }

    // 今年先看這個月；其他年份先看第一個有願望的月份 / This year opens on this month; other years on the first month with a wish
    private int firstMonthToShow(List<WishApi.Wish> wishes) {
        LocalDate today = today();
        if (year == today.getYear()) {
            return today.getMonthValue();
        }
        int first = 13;
        for (WishApi.Wish w : wishes) {
            if (w.targetMonth != null) {
                first = Math.min(first, w.targetMonth);
            }
        }
        if (first <= 12) {
            return first;
        }
        return wishes.isEmpty() ? 1 : NO_MONTH;
    }

    // ===== 畫面 / Rendering =====

    private void render() {
        View root = requireView();
        List<WishApi.Wish> wishes = data == null ? new ArrayList<>() : data.wishes;

        root.findViewById(R.id.text_wish_demo).setVisibility(data != null && isDemo ? View.VISIBLE : View.GONE);
        text(root, R.id.text_wish_rate_title).setText(year + " 年願望達成率");
        text(root, R.id.text_wish_rate).setText(data == null ? "–" : data.ratePercent + "%");
        text(root, R.id.text_wish_summary).setText(data == null ? "正在讀取願望清單…" : summary(data));
        View bar = root.findViewById(R.id.bar_wish_rate);
        LinearLayout.LayoutParams barParams = (LinearLayout.LayoutParams) bar.getLayoutParams();
        barParams.weight = data == null ? 0 : data.ratePercent;
        bar.setLayoutParams(barParams);

        renderMonths(root.findViewById(R.id.grid_wish_months), wishes);

        TextView noMonth = text(root, R.id.btn_wish_no_month);
        noMonth.setText("還沒排月份 " + inMonth(wishes, NO_MONTH).size());
        noMonth.setSelected(month == NO_MONTH);

        text(root, R.id.text_wish_list_title).setText(month == NO_MONTH ? "還沒排月份"
                : month == AUTO_MONTH ? year + " 年" : year + " 年 " + month + " 月");
        // 過去的年份不能再加願望 / No new wishes for a past year
        boolean canAdd = year >= today().getYear();
        root.findViewById(R.id.btn_wish_add).setVisibility(canAdd ? View.VISIBLE : View.GONE);

        LinearLayout list = root.findViewById(R.id.list_wishes);
        list.removeAllViews();
        if (data == null) {
            return;
        }
        List<WishApi.Wish> shown = inMonth(wishes, month);
        for (WishApi.Wish w : shown) {
            list.addView(card(list, w));
        }
        if (shown.isEmpty()) {
            list.addView(emptyMessage(canAdd ? "這裡還沒有願望，按「新增願望」挑一個想去的地點。" : "這裡沒有願望。"));
        }
    }

    private static String summary(WishApi.YearWishes d) {
        int left = d.total - d.fulfilled;
        return d.total + " 個願望，已實現 " + d.fulfilled + " 個" + (left > 0 ? "，還有 " + left + " 個" : "") + "。"
                + (d.lastYearRatePercent != null ? "前一年是 " + d.lastYearRatePercent + "%。" : "");
    }

    private void renderMonths(LinearLayout grid, List<WishApi.Wish> wishes) {
        grid.removeAllViews();
        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(requireContext());
            line.setBaselineAligned(false);
            for (int col = 0; col < 4; col++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(60), 1f);
                lp.topMargin = dp(8);
                lp.setMarginStart(col == 0 ? 0 : dp(8));
                line.addView(monthCell(row * 4 + col + 1, wishes), lp);
            }
            grid.addView(line);
        }
    }

    // 一個月份格：月份和圓點，實心是已實現、空心是還沒去 / A month cell: solid dots are fulfilled, hollow ones are not
    private View monthCell(int cellMonth, List<WishApi.Wish> wishes) {
        List<WishApi.Wish> inside = inMonth(wishes, cellMonth);
        boolean on = month == cellMonth;
        LinearLayout cell = new LinearLayout(requireContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setBackgroundResource(on ? R.drawable.bg_month_selected : R.drawable.bg_month);
        cell.setSelected(on);

        TextView label = new TextView(requireContext());
        label.setText(cellMonth + " 月");
        label.setTextSize(14);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        label.setTextColor(Ui.color(requireContext(), R.color.text_primary));
        cell.addView(label);

        LinearLayout dots = new LinearLayout(requireContext());
        dots.setGravity(Gravity.CENTER);
        int done = 0;
        for (int i = 0; i < inside.size(); i++) {
            boolean fulfilled = inside.get(i).fulfilledAt != null;
            done += fulfilled ? 1 : 0;
            if (i < MAX_DOTS) {
                View dot = new View(requireContext());
                dot.setBackgroundResource(fulfilled ? R.drawable.bg_dot_done : R.drawable.bg_dot_open);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
                lp.setMarginStart(i == 0 ? 0 : dp(4));
                dots.addView(dot, lp);
            }
        }
        LinearLayout.LayoutParams dotsParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
        dotsParams.topMargin = dp(6);
        cell.addView(dots, dotsParams);

        cell.setContentDescription(cellMonth + " 月，" + inside.size() + " 個願望，已實現 " + done + " 個");
        cell.setOnClickListener(v -> {
            month = cellMonth;
            render();
        });
        return cell;
    }

    private View card(LinearLayout list, WishApi.Wish w) {
        View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_wish, list, false);
        boolean done = w.fulfilledAt != null;
        Ui.tintBackground(card.findViewById(R.id.dot_wish_sport), Sports.color(w.sport));
        text(card, R.id.text_wish_sub).setText(w.county + " · " + Sports.label(w.sport));
        text(card, R.id.text_wish_place).setText(w.placeName);
        text(card, R.id.text_wish_hint).setText(done
                ? w.fulfilledAt.substring(0, 10).replace('-', '/') + " 打卡後自動實現"
                : "到這裡打卡就會自動變成已實現");
        TextView note = text(card, R.id.text_wish_note);
        note.setText("備註：" + w.note);
        note.setVisibility(w.note == null || w.note.isEmpty() ? View.GONE : View.VISIBLE);

        TextView tag = text(card, R.id.text_wish_tag);
        if (done) {
            Ui.verifyTag(tag, Boolean.TRUE.equals(w.verified), "已實現 · " + methodLabel(w.method));
        } else if (w.overdue) {
            Ui.verifyTag(tag, false, w.targetMonth == null ? "這一年沒去成" : "這個月沒去成");
        } else {
            tag.setText("想去");
            tag.setBackgroundResource(R.drawable.bg_tag_sand);
            tag.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
        }

        card.findViewById(R.id.row_wish_actions).setVisibility(done ? View.GONE : View.VISIBLE);
        TextView journal = text(card, R.id.btn_wish_journal);
        journal.setVisibility(done ? View.VISIBLE : View.GONE);
        journal.setOnClickListener(v -> startActivity(new Intent(requireContext(), JournalActivity.class)
                .putExtra(JournalActivity.EXTRA_PLACE, w.placeName)
                .putExtra(JournalActivity.EXTRA_CHECKIN_ID, w.fulfilledCheckInId == null ? 0L : w.fulfilledCheckInId)));

        card.findViewById(R.id.btn_wish_plan).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TripPlanActivity.class)
                        .putExtra(TripPlanActivity.EXTRA_PLACE_ID, w.placeId)));
        MaterialButton move = card.findViewById(R.id.btn_wish_move);
        if (w.targetMonth == null && w.targetYear >= today().getYear()) {
            move.setText("排月份");
            move.setOnClickListener(v -> chooseMonth(w));
        } else {
            int next = nextYear(w);
            move.setText("移到 " + next + " 年");
            move.setOnClickListener(v -> change(w, next, w.targetMonth, "已移到 " + next + " 年"));
        }
        View remove = card.findViewById(R.id.btn_wish_remove);
        remove.setContentDescription("移除 " + w.placeName);
        remove.setOnClickListener(v -> confirmRemove(w));
        return card;
    }

    // 下一個還沒過去的同月份；去年 8 月的願望在今年 12 月要移到明年，不是今年
    // The next year whose same month is not over: in December, last August's wish moves to next year, not this one
    private int nextYear(WishApi.Wish w) {
        int next = w.targetYear + 1;
        while (isPast(next, w.targetMonth, today())) {
            next++;
        }
        return next;
    }

    /** 這個年月已經過去了嗎（這個月不算），規則和後端 Wish.isPast 一樣 / Whether it is over; same rule as the backend's Wish.isPast */
    static boolean isPast(int year, @Nullable Integer month, LocalDate today) {
        return year < today.getYear()
                || (year == today.getYear() && month != null && month < today.getMonthValue());
    }

    private static String methodLabel(String method) {
        if ("GPS".equals(method)) {
            return "GPS 已驗證";
        }
        return "PHOTO".equals(method) ? "照片驗證" : "補登";
    }

    private View emptyMessage(String message) {
        TextView t = new TextView(requireContext());
        t.setText(message);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
        t.setBackgroundResource(R.drawable.bg_empty_dashed);
        t.setPadding(dp(14), dp(18), dp(14), dp(18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        t.setLayoutParams(lp);
        return t;
    }

    // ===== 新增、改時間、移除 / Add, reschedule, remove =====

    private void openAddSheet() {
        if (data == null) {
            return;
        }
        Set<String> taken = new HashSet<>();
        for (WishApi.Wish w : data.wishes) {
            taken.add(w.placeName);
        }
        // 正在看的月份還沒過去才預選 / Preselect the month on screen unless it is over
        int preset = month > 0 && !isPast(year, month, today()) ? month : NO_MONTH;
        new AddWishSheet(requireContext(), year, preset, taken, today(), added -> {
            if (getView() == null) {
                return;
            }
            month = added.targetMonth == null ? NO_MONTH : added.targetMonth;
            toast("已加入「" + added.placeName + "」");
            load();
        }).show();
    }

    // 選還沒過去的月份 / Pick a month that is not over
    private void chooseMonth(WishApi.Wish w) {
        List<Integer> months = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            if (!isPast(w.targetYear, m, today())) {
                months.add(m);
                labels.add(m + " 月");
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("想在 " + w.targetYear + " 年的哪個月去？")
                .setItems(labels.toArray(new String[0]), (d, which) ->
                        change(w, w.targetYear, months.get(which), "已排到 " + labels.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void change(WishApi.Wish w, int newYear, @Nullable Integer newMonth, String done) {
        WishApi.UpdateRequest request = new WishApi.UpdateRequest();
        request.targetYear = newYear;
        request.targetMonth = newMonth;
        request.note = w.note;   // 不送會被清空 / Would be cleared if left out
        if (refuseDemo()) {
            return;
        }
        api.update(w.id, request).enqueue(new Reload<>(done));
    }

    private void confirmRemove(WishApi.Wish w) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("移除「" + w.placeName + "」？")
                .setMessage("會從 " + w.targetYear + " 年的願望清單移除。")
                .setPositiveButton("移除", (d, which) -> {
                    if (!refuseDemo()) {
                        api.delete(w.id).enqueue(new Reload<>("已移除"));
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // 示範資料不能改，順便再試著連一次 / Demo wishes cannot be changed; try the backend again instead
    private boolean refuseDemo() {
        if (isDemo) {
            toast("這是示範資料，連上後端並登入後才能修改");
            load();
        }
        return isDemo;
    }

    /** 改完重新讀清單；失敗就顯示原因，清單不變 / Reloads after a change; on failure shows why and keeps the list */
    private class Reload<T> implements Callback<T> {
        private final String done;

        Reload(String done) {
            this.done = done;
        }

        @Override
        public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
            if (getView() == null) {
                return;
            }
            toast(response.isSuccessful() ? done : ApiError.from(response).message);
            load();
        }

        @Override
        public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
            if (getView() != null) {
                toast(ApiError.network().message);
            }
        }
    }

    // ===== 小工具 / Helpers =====

    private static List<WishApi.Wish> inMonth(List<WishApi.Wish> wishes, int month) {
        List<WishApi.Wish> out = new ArrayList<>();
        for (WishApi.Wish w : wishes) {
            if ((w.targetMonth == null ? NO_MONTH : w.targetMonth) == month) {
                out.add(w);
            }
        }
        return out;
    }

    private static LocalDate today() {
        return LocalDate.now(clock);
    }

    private static TextView text(View root, int id) {
        return root.findViewById(id);
    }

    private int dp(int value) {
        return Ui.dp(requireContext(), value);
    }

    private void toast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }
}

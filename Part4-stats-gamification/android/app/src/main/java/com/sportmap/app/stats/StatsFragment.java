package com.sportmap.app.stats;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 7 統計儀表板（工作包 F）：運動量、習慣分析、地區分布、進步趨勢。
 * 先顯示示範資料，再向後端 GET /api/stats 查週、月、年三期，查到就換成從打卡算出來的真資料；
 * 連不到後端就維持示範資料（標「示範資料」）。
 *
 * Screen 7: stats dashboard (work package F): activity, habits, regions and trend.
 * Shows demo data first, then asks the backend (GET /api/stats) for the week, month and year; each answer replaces
 * the demo numbers with figures computed from check-ins. Without a backend the demo data stays (labelled 示範資料).
 */
public class StatsFragment extends Fragment {

    // ===== 示範資料 / Demo data =====
    // 每期：標籤、每根長條的四種運動距離（登山、水上、路跑、自行車）、上一期總距離、比較字
    // Per period: labels, distance per sport per bar (hike, water, run, bike), previous total, comparison word
    private static final String[] PERIOD_IDS = {"week", "month", "year"};
    private static final String[] PERIOD_LABELS = {"週", "月", "年"};
    private static final String[] RANGES = {"11/23–11/29", "2026 年 11 月", "2026 年"};
    private static final String[] UNITS = {"", "", "月"};
    private static final String[][] BAR_LABELS = {
            {"一", "二", "三", "四", "五", "六", "日"},
            {"第1週", "第2週", "第3週", "第4週"},
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"}};
    private static final double[][][] ROWS = {
            {{0, 0, 0, 0}, {0, 0, 5, 0}, {0, 0, 0, 0}, {2, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 10.5, 0}},
            {{3, 0, 8, 10}, {0, 0, 10, 0}, {4, 0, 6, 19}, {2, 0, 6, 0}},
            {{8, 0, 22, 30}, {4, 0, 18, 0}, {10, 0, 25, 40}, {12, 0, 20, 35}, {9, 6, 24, 30}, {6, 14, 15, 20},
                    {5, 18, 10, 25}, {4, 16, 12, 30}, {10, 4, 20, 35}, {14, 0, 22, 48}, {9, 0, 30, 29}, {3, 0, 8, 0}}};
    private static final double[] PREV_DIST = {14, 84, 593};
    private static final String[] COMPARE = {"比上週", "比上月", "比去年"};
    // 時數、爬升、打卡次數（值、變化）/ Hours, climb, check-ins (value, change)
    private static final String[][][] KPI = {
            {{"2.8", "+0.6 h 比上週"}, {"140", "+40 m 比上週"}, {"3", "+1 次 比上週"}},
            {{"9.5", "-1.2 h 比上月"}, {"860", "-18% 比上月"}, {"8", "-2 次 比上月"}},
            {{"96", "+12% 比去年"}, {"7,820", "+25% 比去年"}, {"86", "+21 次 比去年"}}};

    private static final String[] DAYS = {"一", "二", "三", "四", "五", "六", "日"};
    private static final String[] SLOTS = {"清晨", "上午", "下午", "晚上"};
    private static final int[][] HEAT = {{1, 0, 1, 2, 0, 6, 9}, {0, 1, 0, 0, 1, 5, 4}, {0, 0, 1, 0, 0, 3, 2}, {3, 2, 4, 1, 2, 0, 0}};
    // 熱度圖用單一綠色由淺到深 / Heatmap uses one green hue from light to dark
    private static final int[] RAMP = {0xFFEEEAE0, 0xFFC9DDC6, 0xFF8FBF92, 0xFF4F9659, 0xFF2E6B3A};

    private static final String[][] REGIONS = {{"台北", "18"}, {"南投", "11"}, {"花蓮", "7"}, {"新北", "6"}, {"台中", "4"}, {"宜蘭", "2"}};
    private static final String[] PACE_LABELS = {"6月", "7月", "8月", "9月", "10月", "11月"};
    private static final double[] PACE = {365, 358, 350, 344, 338, 331};

    /**
     * 一期要顯示的全部內容。先放示範資料，後端回應後整個換掉。
     * Everything one period shows. Starts as demo data and is replaced as a whole when the backend answers.
     */
    static final class Period {
        String range;            // 期間文字 / period text
        boolean demo = true;     // 標「示範資料」/ labelled 示範資料
        String unit;             // 長條名稱後面的字 / bar-name suffix
        String[] barLabels;
        double[][] rows;
        String[][] kpi;          // [距離、時數、爬升、次數][值、變化] / [distance, hours, climb, count][value, change]
        int[][] heat;
        String habit;
        String habitBold;
        String[][] regions;      // [短名稱, 次數] / [label, count]
        String[] paceLabels;
        double[] pace;
        double paceMin;          // 折線圖下緣（秒／公里）/ bottom of the pace axis in s/km
        double paceMax;          // 折線圖上緣 / top of the pace axis
        int countiesVisited;     // 已造訪縣市 / counties visited
        int countiesTotal;       // 全部縣市 / all counties
    }

    private final Period[] periods = new Period[PERIOD_IDS.length];
    private int period = 2;   // 預設「年」/ Default: year
    private View root;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        for (int i = 0; i < periods.length; i++) {
            periods[i] = demoPeriod(i);
        }
        ChipGroup chips = view.findViewById(R.id.chip_group_period);
        for (int i = 0; i < PERIOD_IDS.length; i++) {
            final int index = i;
            Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, chips, false);
            chip.setText(PERIOD_LABELS[i]);
            chip.setChecked(i == period);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    period = index;
                    showPeriod();
                }
            });
            chips.addView(chip);
        }

        buildLegend(view.findViewById(R.id.group_legend));
        view.findViewById(R.id.link_unlit).setOnClickListener(v ->
                ((BottomNavigationView) requireActivity().findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_map));

        StackedBarChartView bars = view.findViewById(R.id.chart_bars);
        bars.setOnBarSelectedListener(this::showBarDetail);
        LineChartView pace = view.findViewById(R.id.chart_pace);
        pace.setOnPointSelectedListener(this::showPace);
        showPeriod();
        load();
    }

    // ===== 向後端查三期 / Ask the backend for the three periods =====
    private void load() {
        StatsApi api = ApiClient.create(StatsApi.class);
        for (int i = 0; i < PERIOD_IDS.length; i++) {
            final int index = i;
            api.stats(PERIOD_IDS[i]).enqueue(new Callback<StatsResponse>() {
                @Override
                public void onResponse(@NonNull Call<StatsResponse> call, @NonNull Response<StatsResponse> response) {
                    if (isAdded() && root != null && response.isSuccessful() && response.body() != null) {
                        applyResponse(index, response.body());
                    }
                }

                @Override
                public void onFailure(@NonNull Call<StatsResponse> call, @NonNull Throwable t) {
                    // 連不到後端：保留示範資料 / Backend unreachable: keep the demo data
                }
            });
        }
    }

    /**
     * 套用後端的一期資料（測試也會直接呼叫）。index：0 週、1 月、2 年。
     * Applies one period from the backend (tests call this directly). index: 0 week, 1 month, 2 year.
     */
    public void applyResponse(int index, StatsResponse r) {
        periods[index] = fromResponse(r);
        if (index == period && root != null) {
            showPeriod();
        }
    }

    /** 這一期目前是不是示範資料 / Whether a period still shows demo data */
    public boolean isDemo(int index) {
        return periods[index].demo;
    }

    // 示範資料組成一期 / Build a period from the demo constants
    private static Period demoPeriod(int i) {
        Period p = new Period();
        p.range = RANGES[i];
        p.unit = UNITS[i];
        p.barLabels = BAR_LABELS[i];
        p.rows = ROWS[i];
        double dist = 0;
        for (double[] r : p.rows) {
            dist += StackedBarChartView.total(r);
        }
        long change = Math.round((dist - PREV_DIST[i]) / PREV_DIST[i] * 100);
        p.kpi = new String[][]{
                {formatKm(dist), (change >= 0 ? "+" : "") + change + "% " + COMPARE[i]},
                KPI[i][0], KPI[i][1], KPI[i][2]};
        p.heat = HEAT;
        p.habit = "你最常在週日清晨運動，平均每月打卡 7.2 次。";
        p.habitBold = "週日清晨";
        p.regions = REGIONS;
        p.paceLabels = PACE_LABELS;
        p.pace = PACE;
        p.paceMin = 325;
        p.paceMax = 370;
        p.countiesVisited = REGIONS.length;
        p.countiesTotal = 22;
        return p;
    }

    // 後端回應組成一期 / Build a period from a backend response
    static Period fromResponse(StatsResponse r) {
        Period p = new Period();
        p.range = r.label;
        p.demo = r.demo;
        p.unit = r.barUnit == null ? "" : r.barUnit;
        p.barLabels = r.barLabels.toArray(new String[0]);
        p.rows = r.bars;
        String word = r.compareWord == null ? "" : r.compareWord;
        StatsResponse.Totals cur = r.current;
        StatsResponse.Totals prev = r.previous;
        String distDelta;
        if (prev.distanceKm > 0) {
            long change = Math.round((cur.distanceKm - prev.distanceKm) / prev.distanceKm * 100);
            distDelta = (change >= 0 ? "+" : "") + change + "% " + word;
        } else {
            distDelta = signed1(cur.distanceKm - prev.distanceKm) + " km " + word;
        }
        p.kpi = new String[][]{
                {formatKm(cur.distanceKm), distDelta},
                {format1(cur.hours), signed1(cur.hours - prev.hours) + " h " + word},
                {String.format(Locale.US, "%,d", cur.climbM), signedInt(cur.climbM - prev.climbM) + " m " + word},
                {String.valueOf(cur.checkins), signedInt(cur.checkins - prev.checkins) + " 次 " + word}};
        p.heat = r.heat;
        p.habit = r.habit;
        p.habitBold = r.habitBold == null ? "" : r.habitBold;
        p.regions = new String[r.regions.size()][];
        for (int i = 0; i < r.regions.size(); i++) {
            p.regions[i] = new String[]{r.regions.get(i).label, String.valueOf(r.regions.get(i).count)};
        }
        p.paceLabels = r.paceLabels.toArray(new String[0]);
        p.pace = r.paceSeconds == null ? new double[0] : r.paceSeconds;
        p.countiesVisited = r.countiesVisited;
        p.countiesTotal = r.countiesTotal;
        // 刻度依資料上下留 10 秒、取 5 秒的倍數 / Axis padded by 10 s around the data, rounded to 5 s
        if (p.pace.length > 0) {
            double lo = p.pace[0];
            double hi = p.pace[0];
            for (double v : p.pace) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            p.paceMin = Math.floor((lo - 10) / 5) * 5;
            p.paceMax = Math.ceil((hi + 10) / 5) * 5;
        }
        return p;
    }

    // ===== 期間切換：指標、長條圖、比例、習慣、地區、趨勢 / Period change: KPIs, bars, share, habits, regions, trend =====
    private void showPeriod() {
        Period p = periods[period];
        double dist = 0;
        for (double[] r : p.rows) {
            dist += StackedBarChartView.total(r);
        }
        ((TextView) root.findViewById(R.id.text_range)).setText(p.demo ? p.range + " · 示範資料" : p.range);

        // 指標 / KPIs
        GridLayout grid = root.findViewById(R.id.grid_kpi);
        grid.removeAllViews();
        addKpi(grid, "總距離", p.kpi[0][0], "km", p.kpi[0][1]);
        addKpi(grid, "運動時數", p.kpi[1][0], "小時", p.kpi[1][1]);
        addKpi(grid, "累積爬升", p.kpi[2][0], "m", p.kpi[2][1]);
        addKpi(grid, "打卡次數", p.kpi[3][0], "次", p.kpi[3][1]);

        // 長條圖：預設選最後一根有資料的 / Bars: select the last bar that has data
        int last = 0;
        for (int i = 0; i < p.rows.length; i++) {
            if (StackedBarChartView.total(p.rows[i]) > 0) {
                last = i;
            }
        }
        StackedBarChartView bars = root.findViewById(R.id.chart_bars);
        bars.setData(p.barLabels, p.rows, last);
        showBarDetail(last);

        showShare(p.rows, dist, p);
        buildHeatmap(root.findViewById(R.id.grid_heat), p.heat);
        buildRegions(root.findViewById(R.id.list_regions), p.regions);
        ((TextView) root.findViewById(R.id.text_regions_summary)).setText(regionsSummary(p));
        buildPace(p);
    }

    private static String formatKm(double km) {
        return km == Math.floor(km) ? String.format(Locale.US, "%,d", (long) km) : String.format(Locale.US, "%.1f", km);
    }

    private static String format1(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    private static String signed1(double v) {
        double r = Math.round(v * 10) / 10.0;
        return (r >= 0 ? "+" : "") + format1(r);
    }

    private static String signedInt(int v) {
        return (v >= 0 ? "+" : "") + String.format(Locale.US, "%,d", v);
    }

    private void addKpi(GridLayout grid, String label, String value, String unit, String delta) {
        View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_kpi, grid, false);
        ((TextView) card.findViewById(R.id.text_label)).setText(label);
        SpannableStringBuilder v = new SpannableStringBuilder(value + " " + unit);
        v.setSpan(new android.text.style.AbsoluteSizeSpan(13, true), value.length(), v.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        v.setSpan(new StyleSpan(Typeface.NORMAL), value.length(), v.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) card.findViewById(R.id.text_value)).setText(v);
        ((TextView) card.findViewById(R.id.text_delta)).setText(delta);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        int m = Ui.dp(requireContext(), 5);
        lp.setMargins(grid.getChildCount() % 2 == 0 ? 0 : m, m, grid.getChildCount() % 2 == 0 ? m : 0, m);
        grid.addView(card, lp);
    }

    // 長條上方的說明：選到哪根就顯示那根的細項 / Detail box above the bars for the selected bar
    private void showBarDetail(int index) {
        Period p = periods[period];
        if (index < 0 || index >= p.rows.length) {
            return;
        }
        double[] r = p.rows[index];
        ((TextView) root.findViewById(R.id.text_bar_title)).setText(
                p.barLabels[index] + p.unit + " · 共 " + formatKm(StackedBarChartView.total(r)) + " km");
        StringBuilder body = new StringBuilder();
        for (int j = 0; j < 4; j++) {
            if (j > 0) {
                body.append("　");
            }
            body.append(Sports.label(Sports.ORDER[j])).append(" ").append(formatKm(r[j]));
        }
        ((TextView) root.findViewById(R.id.text_bar_body)).setText(body);
    }

    // 圖例：運動色小方塊＋名稱（文字用文字色）/ Legend: sport swatch + name in text color
    private void buildLegend(ChipGroup group) {
        for (String sport : Sports.ORDER) {
            group.addView(swatchLabel(sport, Sports.label(sport), 12));
        }
    }

    private TextView swatchLabel(String sport, String text, int sizeSp) {
        Context c = requireContext();
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setTextColor(Ui.color(c, R.color.text_primary));
        GradientDrawable sw = new GradientDrawable();
        sw.setColor(Ui.color(c, Sports.color(sport)));
        sw.setCornerRadius(Ui.dp(c, 3));
        int s = Ui.dp(c, 10);
        sw.setSize(s, s);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(sw, null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(c, 5));
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    // 運動類型比例：一條 100% 長條＋下面四欄百分比 / Share: one 100% bar plus four percentage columns
    private void showShare(double[][] rows, double dist, Period p) {
        Context c = requireContext();
        LinearLayout bar = root.findViewById(R.id.bar_share);
        LinearLayout legend = root.findViewById(R.id.row_share_legend);
        bar.removeAllViews();
        legend.removeAllViews();
        StringBuilder aria = new StringBuilder("運動類型比例：");
        for (int j = 0; j < 4; j++) {
            double sum = 0;
            for (double[] r : rows) {
                sum += r[j];
            }
            long pct = Math.round(dist == 0 ? 0 : sum / dist * 100);
            String sport = Sports.ORDER[j];
            aria.append(Sports.label(sport)).append(" ").append(pct).append("%、");
            if (pct > 0) {
                View seg = new View(c);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Ui.color(c, Sports.color(sport)));
                bg.setCornerRadius(Ui.dp(c, 4));
                seg.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct);
                if (bar.getChildCount() > 0) {
                    lp.setMarginStart(Ui.dp(c, 2));
                }
                bar.addView(seg, lp);
            }
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(swatchLabel(sport, Sports.label(sport), 12));
            TextView pt = new TextView(c);
            pt.setText(pct + "%");
            pt.setTextSize(16);
            pt.setTypeface(Typeface.DEFAULT_BOLD);
            pt.setTextColor(Ui.color(c, R.color.text_primary));
            col.addView(pt);
            legend.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        bar.setContentDescription(aria.toString());

        // 習慣分析：加粗最常運動的星期與時段 / Habit summary with the busiest weekday and slot in bold
        SpannableStringBuilder s = new SpannableStringBuilder(p.habit == null ? "" : p.habit);
        int a = p.habitBold.isEmpty() ? -1 : s.toString().indexOf(p.habitBold);
        if (a >= 0) {
            int b = a + p.habitBold.length();
            s.setSpan(new StyleSpan(Typeface.BOLD), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(Ui.color(c, R.color.text_primary)), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ((TextView) root.findViewById(R.id.text_habit_summary)).setText(s);
    }

    // 星期 × 時段 熱度圖 / Weekday × time-of-day heatmap
    private void buildHeatmap(GridLayout grid, int[][] heat) {
        Context c = requireContext();
        grid.removeAllViews();
        grid.addView(heatText("", false), heatParams(true));
        for (String d : DAYS) {
            TextView t = heatText(d, false);
            t.setGravity(Gravity.CENTER);
            grid.addView(t, heatParams(false));
        }
        // 顏色深淺依這一期最多的格子分 5 級 / 5 shades scaled to the busiest cell of this period
        int max = 0;
        for (int[] row : heat) {
            for (int v : row) {
                max = Math.max(max, v);
            }
        }
        for (int s = 0; s < SLOTS.length; s++) {
            grid.addView(heatText(SLOTS[s], false), heatParams(true));
            for (int d = 0; d < 7; d++) {
                int v = heat[s][d];
                int level = v == 0 ? 0 : Math.max(1, Math.min(4, (int) Math.ceil(v * 4.0 / Math.max(max, 8))));
                TextView cell = heatText(v == 0 ? "" : String.valueOf(v), true);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(RAMP[level]);
                bg.setCornerRadius(Ui.dp(c, 4));
                cell.setBackground(bg);
                cell.setTextColor(level >= 3 ? Ui.color(c, R.color.text_on_dark) : Ui.color(c, R.color.text_primary));
                cell.setContentDescription("週" + DAYS[d] + SLOTS[s] + " " + v + " 次");
                GridLayout.LayoutParams lp = heatParams(false);
                lp.height = Ui.dp(c, 26);
                grid.addView(cell, lp);
            }
        }
    }

    private TextView heatText(String text, boolean cell) {
        TextView t = new TextView(requireContext());
        t.setText(text);
        t.setTextSize(11);
        t.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
        t.setGravity(cell ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        return t;
    }

    private GridLayout.LayoutParams heatParams(boolean labelColumn) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED),
                labelColumn ? GridLayout.spec(GridLayout.UNDEFINED) : GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = labelColumn ? Ui.dp(requireContext(), 36) : 0;
        int m = Ui.dp(requireContext(), 1.5f);
        lp.setMargins(m, m, m, m);
        return lp;
    }

    // 縣市造訪次數排行（單一顏色）/ County visit ranking (single color)
    private void buildRegions(LinearLayout list, String[][] regions) {
        Context c = requireContext();
        list.removeAllViews();
        if (regions.length == 0) {
            TextView empty = new TextView(c);
            empty.setText("這段期間還沒有打卡");
            empty.setTextSize(13);
            empty.setTextColor(Ui.color(c, R.color.text_secondary));
            list.addView(empty);
            return;
        }
        int max = Integer.parseInt(regions[0][1]);
        for (String[] r : regions) {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
            TextView name = new TextView(c);
            name.setText(r[0]);
            name.setTextSize(13);
            name.setTextColor(Ui.color(c, R.color.text_primary));
            row.addView(name, new LinearLayout.LayoutParams(Ui.dp(c, 40), ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout track = new LinearLayout(c);
            View fill = new View(c);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Ui.color(c, R.color.forest));
            float rad = Ui.dp(c, 4);
            bg.setCornerRadii(new float[]{0, 0, rad, rad, rad, rad, 0, 0});
            fill.setBackground(bg);
            int n = Integer.parseInt(r[1]);
            track.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(c, 14), n));
            track.addView(new View(c), new LinearLayout.LayoutParams(0, Ui.dp(c, 14), max - n));
            row.addView(track, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView count = new TextView(c);
            count.setText(r[1]);
            count.setTextSize(15);
            count.setTypeface(Typeface.DEFAULT_BOLD);
            count.setTextColor(Ui.color(c, R.color.text_primary));
            count.setGravity(Gravity.END);
            row.addView(count, new LinearLayout.LayoutParams(Ui.dp(c, 32), ViewGroup.LayoutParams.WRAP_CONTENT));
            list.addView(row);
        }
    }

    // 「已造訪 6 個縣市，還有 16 個縣市等你點亮」/ "Visited 6 counties, 16 still to light up"
    static String regionsSummary(Period p) {
        int left = Math.max(0, p.countiesTotal - p.countiesVisited);
        return left == 0 ? "已造訪全部 " + p.countiesTotal + " 個縣市！"
                : "已造訪 " + p.countiesVisited + " 個縣市，還有 " + left + " 個縣市等你點亮";
    }

    /**
     * 配速說明：最後一個月和前一個有路跑的月份比，例如「比上個月快 7 秒」。
     * Pace caption: the last month compared with the previous month that has runs, e.g. 比上個月快 7 秒.
     */
    static String paceHint(Period p) {
        String hint = "每公里秒數，越低越快";
        int n = p.pace.length;
        if (n < 2) {
            return hint;
        }
        long diff = Math.round(p.pace[n - 1] - p.pace[n - 2]);
        String than = isPreviousMonth(p.paceLabels[n - 2], p.paceLabels[n - 1]) ? "比上個月" : "比" + p.paceLabels[n - 2];
        if (diff == 0) {
            return hint + " · 和" + (than.equals("比上個月") ? "上個月" : p.paceLabels[n - 2]) + "一樣";
        }
        return hint + " · " + than + (diff < 0 ? "快 " : "慢 ") + Math.abs(diff) + " 秒";
    }

    // 「11月」是不是「12月」的前一個月（12 月的前一個月是 1 月的前面）/ Whether one month label directly precedes another
    private static boolean isPreviousMonth(String before, String after) {
        try {
            int a = Integer.parseInt(before.replace("月", "").trim());
            int b = Integer.parseInt(after.replace("月", "").trim());
            return b - a == 1 || (a == 12 && b == 1);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // 配速折線：點資料點會更新上方說明 / Pace line: tapping a point updates the caption
    private void buildPace(Period p) {
        ((TextView) root.findViewById(R.id.text_pace_hint)).setText(paceHint(p));
        LineChartView chart = root.findViewById(R.id.chart_pace);
        if (p.pace.length == 0) {
            chart.setData(new String[0], new double[0], 300, 400, formatPace(300), formatPace(400), -1);
            ((TextView) root.findViewById(R.id.text_pace)).setText("最近 6 個月沒有路跑紀錄");
            return;
        }
        chart.setData(p.paceLabels, p.pace, p.paceMin, p.paceMax, formatPace(p.paceMin), formatPace(p.paceMax),
                p.pace.length - 1);
        showPace(p.pace.length - 1);
    }

    private void showPace(int index) {
        Period p = periods[period];
        if (index < 0 || index >= p.pace.length) {
            return;
        }
        SpannableStringBuilder s = new SpannableStringBuilder(p.paceLabels[index] + " 平均配速 " + formatPace(p.pace[index]) + " /km");
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, p.paceLabels[index].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) root.findViewById(R.id.text_pace)).setText(s);
    }

    private static String formatPace(double seconds) {
        int s = (int) seconds;
        return (s / 60) + "'" + String.format(Locale.US, "%02d", s % 60) + "\"";
    }
}

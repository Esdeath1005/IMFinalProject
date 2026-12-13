package com.sportmap.stats;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.sportmap.gamification.Counties;

/**
 * 統計儀表板的計算（功能 #14，課程要求的「資訊分析」）。全部從打卡資料算出來，沒有寫死的數字。
 * Statistics for the dashboard (feature #14, the course's "information analysis" requirement).
 * Everything is computed from check-ins; nothing is hard-coded.
 *
 * 期間 / Periods:
 * - week：星期一到星期日，7 根長條 / Monday to Sunday, 7 bars
 * - month：1 號到月底，每 7 天一根長條（第 1～5 週）/ 1st to month end, one bar per 7 days
 * - year：1～12 月，12 根長條 / January to December, 12 bars
 * 「上一期」比較同樣長度：今天在這一期裡面時，只拿上一期的同一段（例如去年 1/1～12/13）來比，標示「同期」。
 * The previous period covers the same span: when today falls inside this period, only the same part of the
 * previous one is compared (e.g. last year's Jan 1–Dec 13) and the word says 同期 (same period).
 */
@Service
public class StatsService {

    static final String[] WEEKDAYS = {"一", "二", "三", "四", "五", "六", "日"};
    static final String[] SLOTS = {"清晨", "上午", "下午", "晚上"};
    static final int PACE_MONTHS = 6;
    static final int TOP_REGIONS = 6;

    private final CheckinSource source;

    public StatsService(CheckinSource source) {
        this.source = source;
    }

    /** 目前使用者的統計 / Statistics for a user */
    public StatsView stats(long userId, String range, LocalDate date) {
        return compute(source.forUser(userId), range, date, source.isSample());
    }

    /**
     * 純計算，不碰資料庫，測試可以直接呼叫。range 不是 week／month／year 會丟 IllegalArgumentException。
     * Pure calculation without the database, so tests can call it directly.
     * Throws IllegalArgumentException when range is not week, month or year.
     */
    static StatsView compute(List<CheckinRecord> all, String range, LocalDate date, boolean demo) {
        String r = range == null ? "year" : range.toLowerCase(Locale.ROOT);
        LocalDate from;
        LocalDate next;
        LocalDate prevFrom;
        String label;
        String unit = "";
        String word;
        List<String> labels = new ArrayList<>();
        switch (r) {
            case "week" -> {
                from = date.with(DayOfWeek.MONDAY);
                next = from.plusDays(7);
                prevFrom = from.minusDays(7);
                label = from.getMonthValue() + "/" + from.getDayOfMonth() + "–"
                        + next.minusDays(1).getMonthValue() + "/" + next.minusDays(1).getDayOfMonth();
                labels.addAll(List.of(WEEKDAYS));
                word = "比上週";
            }
            case "month" -> {
                from = date.withDayOfMonth(1);
                next = from.plusMonths(1);
                prevFrom = from.minusMonths(1);
                label = from.getYear() + " 年 " + from.getMonthValue() + " 月";
                int weeks = (from.lengthOfMonth() + 6) / 7;
                for (int i = 1; i <= weeks; i++) {
                    labels.add("第" + i + "週");
                }
                word = "比上月";
            }
            case "year" -> {
                from = date.withDayOfYear(1);
                next = from.plusYears(1);
                prevFrom = from.minusYears(1);
                label = from.getYear() + " 年";
                for (int m = 1; m <= 12; m++) {
                    labels.add(String.valueOf(m));
                }
                unit = "月";
                word = "比去年";
            }
            default -> throw new IllegalArgumentException("range 只能是 week、month、year / range must be week, month or year");
        }

        // 上一期：今天在這一期裡面就只比同一段 / Previous period: the same span when today is inside this one
        LocalDate prevNext = from;
        if (!date.isBefore(from) && date.plusDays(1).isBefore(next)) {
            long elapsed = ChronoUnit.DAYS.between(from, date.plusDays(1));
            LocalDate sameSpan = prevFrom.plusDays(elapsed);
            if (sameSpan.isBefore(prevNext)) {
                prevNext = sameSpan;
            }
            word += "同期";
        }

        List<CheckinRecord> inRange = between(all, from, next);
        List<CheckinRecord> inPrev = between(all, prevFrom, prevNext);

        // 長條：每根四種運動的公里數 / Bars: km per sport per bar
        double[][] bars = new double[labels.size()][4];
        for (CheckinRecord c : inRange) {
            LocalDate d = c.checkedInAt().toLocalDate();
            int i = switch (r) {
                case "week" -> d.getDayOfWeek().getValue() - 1;
                case "month" -> (d.getDayOfMonth() - 1) / 7;
                default -> d.getMonthValue() - 1;
            };
            bars[i][c.sport().ordinal()] += c.distanceKm();
        }
        for (double[] bar : bars) {
            for (int j = 0; j < bar.length; j++) {
                bar[j] = round1(bar[j]);
            }
        }

        // 星期 × 時段 / Weekday × time of day
        int[][] heat = new int[SLOTS.length][7];
        for (CheckinRecord c : inRange) {
            heat[slot(c.checkedInAt().getHour())][c.checkedInAt().getDayOfWeek().getValue() - 1]++;
        }

        String[] habit = habit(r, heat, inRange.size(), from, next, date);
        return new StatsView(r, label, from, next.minusDays(1), unit, labels, bars, totals(inRange), totals(inPrev),
                word, heat, habit[0], habit[1], regions(inRange), paceLabels(all, date), paceValues(all, date),
                countiesVisited(all, date), Counties.ALL.size(), demo);
    }

    // 時段：清晨 4–7 點、上午 8–11 點、下午 12–16 點、其他算晚上 / Slots: dawn 4–7, morning 8–11, afternoon 12–16, else evening
    static int slot(int hour) {
        if (hour >= 4 && hour < 8) {
            return 0;
        }
        if (hour >= 8 && hour < 12) {
            return 1;
        }
        if (hour >= 12 && hour < 17) {
            return 2;
        }
        return 3;
    }

    private static List<CheckinRecord> between(List<CheckinRecord> all, LocalDate from, LocalDate next) {
        List<CheckinRecord> out = new ArrayList<>();
        for (CheckinRecord c : all) {
            LocalDate d = c.checkedInAt().toLocalDate();
            if (!d.isBefore(from) && d.isBefore(next)) {
                out.add(c);
            }
        }
        return out;
    }

    private static StatsView.Totals totals(List<CheckinRecord> list) {
        double km = 0;
        int minutes = 0;
        int climb = 0;
        for (CheckinRecord c : list) {
            km += c.distanceKm();
            minutes += c.minutes();
            climb += c.climbM();
        }
        return new StatsView.Totals(round1(km), round1(minutes / 60.0), climb, list.size());
    }

    /**
     * 習慣分析：最常運動的星期與時段，加上平均頻率。回傳 {整句, 要加粗的部分}。
     * Habit summary: the busiest weekday and time slot plus the average frequency. Returns {sentence, bold part}.
     */
    private static String[] habit(String range, int[][] heat, int count, LocalDate from, LocalDate next, LocalDate date) {
        if (count == 0) {
            return new String[]{"這段期間還沒有打卡紀錄，去打第一次卡吧！", ""};
        }
        int bestSlot = 0;
        int bestDay = 0;
        for (int s = 0; s < heat.length; s++) {
            for (int d = 0; d < 7; d++) {
                if (heat[s][d] > heat[bestSlot][bestDay]) {
                    bestSlot = s;
                    bestDay = d;
                }
            }
        }
        String bold = "週" + WEEKDAYS[bestDay] + SLOTS[bestSlot];
        // 已經過的天數（今天在期間內就算到今天）/ Days elapsed (up to today when today is inside the period)
        LocalDate end = date.isBefore(next) && !date.isBefore(from) ? date.plusDays(1) : next;
        long days = Math.max(1, ChronoUnit.DAYS.between(from, end));
        String tail = switch (range) {
            case "year" -> "平均每月打卡 " + format1(count / Math.max(1.0, days / 30.4)) + " 次。";
            case "month" -> "平均每週打卡 " + format1(count / Math.max(1.0, days / 7.0)) + " 次。";
            default -> "這週打卡 " + count + " 次。";
        };
        return new String[]{"你最常在" + bold + "運動，" + tail, bold};
    }

    // 縣市造訪次數，多的在前，一樣多照集章冊順序 / Visits per county, most first, ties in stamp-book order
    private static List<StatsView.RegionCount> regions(List<CheckinRecord> list) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (CheckinRecord c : list) {
            counts.merge(Counties.normalize(c.county()), 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparingInt(e -> order(e.getKey())))
                .limit(TOP_REGIONS)
                .map(e -> new StatsView.RegionCount(e.getKey(), Counties.shortName(e.getKey()), e.getValue()))
                .toList();
    }

    // 「已造訪 N 個縣市」：到 date 為止打過卡的縣市，和集章冊一樣不分期間
    // "Visited N counties": counties checked in up to date, all time like the stamp book
    private static int countiesVisited(List<CheckinRecord> all, LocalDate date) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (CheckinRecord c : all) {
            if (!c.checkedInAt().toLocalDate().isAfter(date) && Counties.ALL.contains(Counties.normalize(c.county()))) {
                seen.add(Counties.normalize(c.county()));
            }
        }
        return seen.size();
    }

    private static int order(String county) {
        int i = Counties.ALL.indexOf(county);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    /**
     * 進步趨勢：今天往前 6 個月，每月路跑的平均配速＝總分鐘 ÷ 總公里（距離是 0 的不算）。沒跑步的月份不列出。
     * Trend: for the 6 months up to today, each month's running pace = total minutes / total km
     * (runs without a distance are skipped). Months without runs are left out.
     */
    private static double[][] paceByMonth(List<CheckinRecord> all, LocalDate date) {
        LocalDate first = date.withDayOfMonth(1).minusMonths(PACE_MONTHS - 1);
        double[][] sums = new double[PACE_MONTHS][2];   // [月][分鐘, 公里] / [month][minutes, km]
        for (CheckinRecord c : all) {
            if (c.sport() != com.sportmap.place.SportType.RUN || c.distanceKm() <= 0) {
                continue;
            }
            LocalDate d = c.checkedInAt().toLocalDate();
            long i = ChronoUnit.MONTHS.between(first, d.withDayOfMonth(1));
            if (i >= 0 && i < PACE_MONTHS && !d.isAfter(date)) {
                sums[(int) i][0] += c.minutes();
                sums[(int) i][1] += c.distanceKm();
            }
        }
        return sums;
    }

    private static List<String> paceLabels(List<CheckinRecord> all, LocalDate date) {
        double[][] sums = paceByMonth(all, date);
        LocalDate first = date.withDayOfMonth(1).minusMonths(PACE_MONTHS - 1);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < PACE_MONTHS; i++) {
            if (sums[i][1] > 0) {
                out.add(first.plusMonths(i).getMonthValue() + "月");
            }
        }
        return out;
    }

    private static double[] paceValues(List<CheckinRecord> all, LocalDate date) {
        double[][] sums = paceByMonth(all, date);
        List<Double> out = new ArrayList<>();
        for (double[] s : sums) {
            if (s[1] > 0) {
                out.add((double) Math.round(s[0] * 60 / s[1]));
            }
        }
        return out.stream().mapToDouble(Double::doubleValue).toArray();
    }

    static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static String format1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}

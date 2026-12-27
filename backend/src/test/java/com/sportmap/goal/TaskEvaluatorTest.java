package com.sportmap.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sportmap.place.SportType;
import com.sportmap.stats.CheckinRecord;

/**
 * 每種任務條件各一個案例。2026-12-21 是星期一。
 * One case per task condition. 2026-12-21 is a Monday.
 */
class TaskEvaluatorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);
    private static final Map<Long, String> DIFFICULTIES = Map.of(1L, "入門", 2L, "進階", 3L, "入門");

    // 七星山（入門）、玉山（進階、百岳）、大佳河濱（入門）/ Three sample places
    private static CheckinRecord qixing(int day, int hour) {
        return new CheckinRecord(1, 1, 1, "七星山", SportType.HIKE, "台北市", at(day, hour), 4.8, 320, 180, true, 1120, null);
    }

    private static CheckinRecord yushan(int day, int hour) {
        return new CheckinRecord(2, 1, 2, "玉山主峰", SportType.HIKE, "南投縣", at(day, hour), 21.8, 1340, 900, true, 3952, 1);
    }

    private static CheckinRecord dajia(int day, int hour) {
        return new CheckinRecord(3, 1, 3, "大佳河濱路跑", SportType.RUN, "台北市", at(day, hour), 5, 0, 40, false, null, null);
    }

    // day 0 = 12/21（一）/ day 0 is Monday 12/21
    private static LocalDateTime at(int day, int hour) {
        return MONDAY.plusDays(day).atTime(hour, 0);
    }

    // 三次打卡：週一早上、週三晚上、週六早上 / Monday morning, Wednesday evening, Saturday morning
    private static final List<CheckinRecord> THREE = List.of(qixing(0, 8), dajia(2, 19), yushan(5, 6));

    @Test
    void ordinaryTypes() {
        assertEquals(3, count(task(PackTaskType.CHECKINS).build(), THREE));
        assertEquals(3, count(task(PackTaskType.PLACES).build(), THREE));
        assertEquals(1, count(task(PackTaskType.BAIYUE).build(), THREE));
        assertEquals(2, count(task(PackTaskType.COUNTIES).build(), THREE));
        assertEquals(2, count(task(PackTaskType.SPORTS).build(), THREE));
        assertEquals(31, count(task(PackTaskType.DISTANCE_KM).build(), THREE));
        assertEquals(1660, count(task(PackTaskType.CLIMB_M).build(), THREE));
    }

    @Test
    void filtersSharedWithBadges() {
        assertEquals(2, count(task(PackTaskType.CHECKINS).sport(SportType.HIKE).build(), THREE));
        assertEquals(1, count(task(PackTaskType.CHECKINS).region("CENTRAL").build(), THREE));
        assertEquals(3, count(task(PackTaskType.CHECKINS).months("12,1").build(), THREE));
        assertEquals(1, count(task(PackTaskType.CHECKINS).minElevation(3000).build(), THREE));
        assertEquals(1, count(task(PackTaskType.CHECKINS).hours(18, 24).build(), THREE));
    }

    @Test
    void packOnlyFilters() {
        assertEquals(1, count(task(PackTaskType.CHECKINS).places("七星山").build(), THREE));
        assertEquals(2, count(task(PackTaskType.CHECKINS).places("七星山", "大佳河濱路跑").build(), THREE));
        assertEquals(2, count(task(PackTaskType.CHECKINS).weekdays(1, 2, 3, 4, 5).build(), THREE));
        assertEquals(2, count(task(PackTaskType.CHECKINS).difficulty("入門").build(), THREE));
        // 條件可以一起用 / Filters combine
        assertEquals(1, count(task(PackTaskType.CHECKINS).weekdays(3).hours(18, 24).difficulty("入門").build(), THREE));
    }

    @Test
    void reachingTheTarget() {
        TaskEvaluator.Progress p = TaskEvaluator.evaluate(task(PackTaskType.CHECKINS).target(2).build(), false, THREE,
                DIFFICULTIES, MONDAY);
        // 數字停在目標，時間是第 2 次打卡 / Capped at the target; reached at the second check-in
        assertEquals(new TaskEvaluator.Progress(2, 2, true, at(2, 19)), p);
    }

    @Test
    void backfillsCountOnlyWhenAllowed() {
        ThemePackTask all = task(PackTaskType.CHECKINS).build();
        assertEquals(3, TaskEvaluator.evaluate(all, false, THREE, DIFFICULTIES, MONDAY).current());
        assertEquals(2, TaskEvaluator.evaluate(all, true, THREE, DIFFICULTIES, MONDAY).current());
    }

    @Test
    void perWeekCountsMondayToSunday() {
        ThemePackTask task = task(PackTaskType.CHECKINS).target(3).perWeek().build();
        // 週日和隔天週一是不同週 / Sunday and the next Monday are different weeks
        List<CheckinRecord> split = List.of(qixing(5, 8), qixing(6, 8), qixing(7, 8));
        assertEquals(new TaskEvaluator.Progress(2, 3, false, null), perWeek(task, split, MONDAY.plusDays(6)));
        // 換週就重新算 / A new week starts over
        assertEquals(new TaskEvaluator.Progress(1, 3, false, null), perWeek(task, split, MONDAY.plusDays(7)));
        assertEquals(new TaskEvaluator.Progress(0, 3, false, null), perWeek(task, split, MONDAY.plusDays(14)));

        // 達標之後，過了那一週仍然算完成 / Once reached it stays done in later weeks
        List<CheckinRecord> together = List.of(qixing(0, 8), qixing(3, 8), qixing(6, 23));
        assertEquals(new TaskEvaluator.Progress(3, 3, true, at(6, 23)), perWeek(task, together, MONDAY.plusDays(14)));
    }

    /** 跨年的那一週不會被切開 / The week across New Year is not split */
    @Test
    void perWeekAcrossNewYear() {
        List<CheckinRecord> newYear = List.of(qixing(8, 8), qixing(10, 8), qixing(11, 8));   // 12/29、12/31、1/1
        ThemePackTask task = task(PackTaskType.CHECKINS).target(3).perWeek().build();
        assertEquals(true, perWeek(task, newYear, MONDAY.plusDays(11)).done());
    }

    @Test
    void groupJoin() {
        ThemePackTask task = task(PackTaskType.GROUP_JOIN).target(2).build();
        assertEquals(new TaskEvaluator.Progress(1, 2, false, null), TaskEvaluator.groupJoin(task, 1));
        assertEquals(new TaskEvaluator.Progress(2, 2, true, null), TaskEvaluator.groupJoin(task, 5));
    }

    private static int count(ThemePackTask task, List<CheckinRecord> checkins) {
        return TaskEvaluator.evaluate(task, false, checkins, DIFFICULTIES, MONDAY).current();
    }

    private static TaskEvaluator.Progress perWeek(ThemePackTask task, List<CheckinRecord> checkins, LocalDate today) {
        return TaskEvaluator.evaluate(task, false, checkins, DIFFICULTIES, today);
    }

    private static Builder task(PackTaskType type) {
        return new Builder(type);
    }

    // 只寫要測的條件 / Lets each case name only the filters it tests
    private static final class Builder {
        private final PackTaskType type;
        private int target = 9999;
        private SportType sport;
        private String region;
        private String months;
        private Integer minElevation;
        private Integer from;
        private Integer to;
        private List<String> places;
        private List<Integer> weekdays;
        private String difficulty;
        private boolean perWeek;

        Builder(PackTaskType type) { this.type = type; }
        Builder target(int v) { target = v; return this; }
        Builder sport(SportType v) { sport = v; return this; }
        Builder region(String v) { region = v; return this; }
        Builder months(String v) { months = v; return this; }
        Builder minElevation(int v) { minElevation = v; return this; }
        Builder hours(int f, int t) { from = f; to = t; return this; }
        Builder places(String... v) { places = List.of(v); return this; }
        Builder weekdays(Integer... v) { weekdays = List.of(v); return this; }
        Builder difficulty(String v) { difficulty = v; return this; }
        Builder perWeek() { perWeek = true; return this; }

        ThemePackTask build() {
            return new ThemePackTask(null, 1, new PackFile.Task("任務", "提示", type, target, sport, region, months,
                    minElevation, from, to, places, weekdays, difficulty, perWeek));
        }
    }
}

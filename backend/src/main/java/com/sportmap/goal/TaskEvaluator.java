package com.sportmap.goal;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.sportmap.gamification.Rule;
import com.sportmap.gamification.RuleEvaluator;
import com.sportmap.stats.CheckinRecord;

/**
 * 算出一個主題包任務的進度。純計算，不碰資料庫。
 * 先用主題包才有的條件（地點、星期幾、難度、同一週）過濾，其他條件交給第 4 份的 RuleEvaluator。
 *
 * Works out one pack task's progress. Pure calculation, no database.
 * The pack-only filters (places, weekdays, difficulty, one week) are applied here; share 4's RuleEvaluator does the rest.
 */
final class TaskEvaluator {

    private TaskEvaluator() {
    }

    /**
     * 任務進度 / Task progress.
     *
     * @param current   目前數字，最多到 target / current number, capped at target
     * @param reachedAt 達成那次打卡的時間；還沒達成，或是揪團任務，是 null
     *                  time of the completing check-in; null if not reached or for GROUP_JOIN
     */
    record Progress(int current, int target, boolean done, LocalDateTime reachedAt) {
    }

    /**
     * 打卡類任務 / Check-in tasks.
     *
     * @param checkins     開始主題包之後的打卡，由舊到新 / check-ins since the pack was started, oldest first
     * @param difficulties 地點 id → 難度 / place id to difficulty
     * @param today        今天（台北）/ today in Taipei
     */
    static Progress evaluate(ThemePackTask task, boolean verifiedOnly, List<CheckinRecord> checkins,
                             Map<Long, String> difficulties, LocalDate today) {
        Set<String> places = split(task.getPlaceNames());
        Set<String> weekdays = split(task.getWeekdays());
        List<CheckinRecord> matching = checkins.stream()
                .filter(c -> places.isEmpty() || places.contains(c.placeName()))
                .filter(c -> weekdays.isEmpty()
                        || weekdays.contains(String.valueOf(c.checkedInAt().getDayOfWeek().getValue())))
                .filter(c -> task.getDifficulty() == null
                        || task.getDifficulty().equals(difficulties.get(c.placeId())))
                .toList();
        Rule rule = rule(task);
        if (!task.isPerWeek()) {
            return of(RuleEvaluator.evaluate(rule, verifiedOnly, matching));
        }

        // 每週分開算（星期一開始）。有任何一週達標就完成，否則顯示這一週的次數
        // Each week (from Monday) is counted separately. Any week that reaches the goal completes the task;
        // until then this week's count is shown
        Map<LocalDate, List<CheckinRecord>> weeks = matching.stream().collect(Collectors.groupingBy(
                c -> monday(c.checkedInAt().toLocalDate()), TreeMap::new, Collectors.toList()));
        for (List<CheckinRecord> week : weeks.values()) {
            RuleEvaluator.Progress p = RuleEvaluator.evaluate(rule, verifiedOnly, week);
            if (p.reached()) {
                return of(p);
            }
        }
        return of(RuleEvaluator.evaluate(rule, verifiedOnly, weeks.getOrDefault(monday(today), List.of())));
    }

    /** 揪團任務 / GROUP_JOIN tasks */
    static Progress groupJoin(ThemePackTask task, int joined) {
        return new Progress(Math.min(joined, task.getTarget()), task.getTarget(), joined >= task.getTarget(), null);
    }

    private static Progress of(RuleEvaluator.Progress p) {
        return new Progress(p.current(), p.target(), p.reached(), p.reachedAt());
    }

    private static Rule rule(ThemePackTask task) {
        Rule rule = new Rule(task.getTaskType().ruleType(), task.getTarget())
                .sport(task.getSport()).region(task.getRegion()).months(task.getMonths());
        if (task.getMinElevation() != null) {
            rule.minElevation(task.getMinElevation());
        }
        if (task.getHourFrom() != null && task.getHourTo() != null) {
            rule.hours(task.getHourFrom(), task.getHourTo());
        }
        return rule;
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static Set<String> split(String values) {
        return values == null ? Set.of() : Arrays.stream(values.split(",")).collect(Collectors.toSet());
    }
}

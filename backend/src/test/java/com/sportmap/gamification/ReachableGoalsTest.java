package com.sportmap.gamification;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.stats.CheckinRecord;

/**
 * 每枚徽章、每個稱號都要拿得到：假設有人在資料庫的每個地點、每個月的清晨和晚上都打過卡，條件就應該全部達成。
 * 目標比地點數還多（例如自行車只有 10 個地點卻要 12 個）時，這個測試會失敗。
 *
 * Every badge and title must be reachable: someone who checked in at every place, every month, at dawn and in the
 * evening should meet them all. It fails when a goal exceeds the places we have (e.g. 12 cycling places out of 10).
 */
@SpringBootTest
class ReachableGoalsTest {

    @Autowired
    private PlaceRepository places;

    @Test
    void everyBadgeAndTitleCanBeEarnedWithTheSeededPlaces() {
        List<CheckinRecord> everywhere = new ArrayList<>();
        long id = 1;
        for (int month = 1; month <= 12; month++) {
            for (Place place : places.findAll()) {
                for (int hour : new int[] {5, 19}) {
                    everywhere.add(CheckinRecord.of(id++, 1, place, LocalDateTime.of(2026, month, 1, hour, 0),
                            null, null, null, true));
                }
            }
        }
        assertAll(Stream.concat(
                GamificationSeeder.badges().stream().map(a -> goal("徽章 " + a.getName(), a.getRule(), everywhere)),
                GamificationSeeder.titles().stream().map(t -> goal("稱號 " + t.getName(), t.getRule(), everywhere))));
    }

    private static org.junit.jupiter.api.function.Executable goal(String name, Rule rule, List<CheckinRecord> checkins) {
        return () -> assertEquals(rule.getTarget(), RuleEvaluator.evaluate(rule, true, checkins).current(), name);
    }
}

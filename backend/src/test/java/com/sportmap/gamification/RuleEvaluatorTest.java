package com.sportmap.gamification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sportmap.place.SportType;
import com.sportmap.stats.CheckinRecord;

/**
 * 徽章／稱號條件的單元測試，不用資料庫（工作包 G）/ Unit tests of badge and title conditions (work package G).
 */
class RuleEvaluatorTest {

    private static CheckinRecord c(long placeId, SportType sport, String county, String at, boolean verified,
                                   Integer elevation, Integer baiyue) {
        return new CheckinRecord(0, 1, placeId, "地點" + placeId, sport, county, LocalDateTime.parse(at), 5, 100, 60,
                verified, elevation, baiyue);
    }

    @Test
    void backfilledCheckinsDoNotCountForRareBadges() {
        Rule rule = new Rule(RuleType.CHECKINS, 1);
        List<CheckinRecord> backfill = List.of(c(1, SportType.HIKE, "台北市", "2030-01-01T07:00", false, null, null));
        assertFalse(RuleEvaluator.evaluate(rule, true, backfill).reached());
        assertTrue(RuleEvaluator.evaluate(rule, false, backfill).reached());
    }

    @Test
    void seasonalBadgeNeedsTheMonthAndTheElevation() {
        Rule snow = new Rule(RuleType.CHECKINS, 1).months("12,1,2").minElevation(3000);
        assertFalse(RuleEvaluator.matches(snow, c(1, SportType.HIKE, "南投縣", "2030-07-01T07:00", true, 3417, 37)));
        assertFalse(RuleEvaluator.matches(snow, c(2, SportType.HIKE, "台北市", "2030-12-01T07:00", true, 1120, null)));
        assertTrue(RuleEvaluator.matches(snow, c(1, SportType.HIKE, "南投縣", "2030-01-15T07:00", true, 3417, 37)));
    }

    @Test
    void hoursCanWrapPastMidnight() {
        Rule night = new Rule(RuleType.CHECKINS, 1).hours(18, 4);
        assertTrue(RuleEvaluator.matches(night, c(1, SportType.RUN, "台北市", "2030-01-01T23:00", true, null, null)));
        assertTrue(RuleEvaluator.matches(night, c(1, SportType.RUN, "台北市", "2030-01-01T02:00", true, null, null)));
        assertFalse(RuleEvaluator.matches(night, c(1, SportType.RUN, "台北市", "2030-01-01T12:00", true, null, null)));
    }

    @Test
    void reachedAtIsTheCheckinThatCompletedIt() {
        Rule places = new Rule(RuleType.PLACES, 2).region(Counties.NORTH);
        List<CheckinRecord> data = List.of(
                c(1, SportType.HIKE, "台北市", "2030-01-01T07:00", true, null, null),
                c(1, SportType.HIKE, "台北市", "2030-01-02T07:00", true, null, null),   // 同一個地點 / same place
                c(9, SportType.HIKE, "南投縣", "2030-01-03T07:00", true, null, null),   // 不是北部 / not north
                c(2, SportType.RUN, "新北市", "2030-01-04T07:00", true, null, null));
        RuleEvaluator.Progress p = RuleEvaluator.evaluate(places, false, data);
        assertEquals(2, p.current());
        assertEquals(LocalDateTime.parse("2030-01-04T07:00"), p.reachedAt());
    }

    @Test
    void baiyueCountsDistinctPeaksAndProgressIsCapped() {
        List<CheckinRecord> data = List.of(
                c(1, SportType.HIKE, "南投縣", "2030-01-01T07:00", true, 3417, 37),
                c(1, SportType.HIKE, "南投縣", "2030-02-01T07:00", true, 3417, 37),
                c(2, SportType.HIKE, "南投縣", "2030-03-01T07:00", true, 3952, 1));
        assertEquals(2, RuleEvaluator.evaluate(new Rule(RuleType.BAIYUE, 3), false, data).current());
        assertEquals(1, RuleEvaluator.evaluate(new Rule(RuleType.BAIYUE, 1), false, data).current());
    }

    @Test
    void sportsEachUsesTheLeastPlayedSport() {
        List<CheckinRecord> data = List.of(
                c(1, SportType.HIKE, "台北市", "2030-01-01T07:00", true, null, null),
                c(1, SportType.HIKE, "台北市", "2030-01-02T07:00", true, null, null),
                c(2, SportType.WATER, "台北市", "2030-01-03T07:00", true, null, null),
                c(3, SportType.RUN, "台北市", "2030-01-04T07:00", true, null, null));
        assertEquals(0, RuleEvaluator.evaluate(new Rule(RuleType.SPORTS_EACH, 2), false, data).current());
        assertEquals(3, RuleEvaluator.evaluate(new Rule(RuleType.SPORTS, 4), false, data).current());
    }

    @Test
    void eastWestCountsTheSmallerSide() {
        Rule rule = new Rule(RuleType.EAST_WEST, 2).sport(SportType.BIKE);
        List<CheckinRecord> data = List.of(
                c(1, SportType.BIKE, "台北市", "2030-01-01T07:00", true, null, null),
                c(2, SportType.BIKE, "台中市", "2030-01-02T07:00", true, null, null),
                c(3, SportType.BIKE, "花蓮縣", "2030-01-03T07:00", true, null, null),
                c(4, SportType.BIKE, "澎湖縣", "2030-01-04T07:00", true, null, null));   // 離島不算 / islands don't count
        assertEquals(1, RuleEvaluator.evaluate(rule, false, data).current());
        assertEquals("EAST", Counties.side("宜蘭縣"));
        assertEquals("WEST", Counties.side("屏東縣"));
    }

    @Test
    void countyShortNames() {
        assertEquals("台北", Counties.shortName("臺北市"));
        assertEquals("新竹市", Counties.shortName("新竹市"));
        assertEquals("嘉義縣", Counties.shortName("嘉義縣"));
        assertEquals(22, Counties.ALL.size());
        assertEquals(Counties.EAST, Counties.region("台東縣"));
    }
}

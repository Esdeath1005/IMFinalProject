package com.sportmap.stats;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sportmap.place.SportType;

/**
 * 統計計算的單元測試，不用資料庫（工作包 F）/ Unit tests of the statistics, no database (work package F).
 */
class StatsServiceTest {

    private static CheckinRecord r(SportType sport, String county, String at, double km, int climb, int minutes) {
        return new CheckinRecord(0, 1, 1, "測試地點", sport, county, LocalDateTime.parse(at), km, climb, minutes, true,
                null, null);
    }

    @Test
    void yearBarsAndTotalsComeFromCheckins() {
        List<CheckinRecord> data = List.of(
                r(SportType.HIKE, "台北市", "2030-03-05T07:00", 10, 500, 300),
                r(SportType.RUN, "台北市", "2030-03-20T06:00", 5, 0, 30),
                r(SportType.BIKE, "新北市", "2029-03-01T09:00", 20, 0, 80));
        StatsView v = StatsService.compute(data, "year", LocalDate.of(2030, 12, 31), false);
        assertEquals(12, v.bars().length);
        assertEquals("3", v.barLabels().get(2));
        assertEquals("月", v.barUnit());
        // 順序：登山、水上、路跑、自行車 / Order: hike, water, run, bike
        assertArrayEquals(new double[]{10, 0, 5, 0}, v.bars()[2]);
        assertEquals(new StatsView.Totals(15, 5.5, 500, 2), v.current());
        assertEquals(new StatsView.Totals(20, 1.3, 0, 1), v.previous());
        // 12/31 是最後一天，整年都過完了，所以不是「同期」/ Dec 31 ends the year, so not 同期
        assertEquals("比去年", v.compareWord());
    }

    @Test
    void unfinishedPeriodComparesTheSameSpan() {
        List<CheckinRecord> data = List.of(
                r(SportType.BIKE, "新北市", "2029-03-01T09:00", 20, 0, 80),
                r(SportType.BIKE, "新北市", "2029-06-01T09:00", 30, 0, 120));
        // 今天 3/10：去年只比 1/1～3/10 / Today Mar 10: last year is compared from Jan 1 to Mar 10 only
        StatsView v = StatsService.compute(data, "year", LocalDate.of(2030, 3, 10), false);
        assertEquals(1, v.previous().checkins());
        assertEquals("比去年同期", v.compareWord());
    }

    @Test
    void weekUsesMondayToSundayAndFillsTheHeatmap() {
        // 2030-06-05 是星期三 / June 5, 2030 is a Wednesday
        StatsView v = StatsService.compute(List.of(r(SportType.HIKE, "台北市", "2030-06-05T06:00", 4, 300, 150)),
                "week", LocalDate.of(2030, 6, 5), false);
        assertEquals("6/3–6/9", v.label());
        assertEquals(7, v.bars().length);
        assertEquals(4, v.bars()[2][0]);
        assertEquals(1, v.heat()[0][2]);   // 清晨、週三 / dawn, Wednesday
        assertEquals("週三清晨", v.habitBold());
    }

    @Test
    void monthHasOneBarPerSevenDays() {
        StatsView v = StatsService.compute(List.of(r(SportType.RUN, "台北市", "2030-03-29T18:00", 8, 0, 48)),
                "month", LocalDate.of(2030, 3, 31), false);
        assertEquals(5, v.bars().length);   // 31 天 → 5 根 / 31 days → 5 bars
        assertEquals(8, v.bars()[4][2]);
        assertEquals("2030 年 3 月", v.label());
    }

    @Test
    void paceSkipsMonthsWithoutRuns() {
        List<CheckinRecord> data = List.of(
                r(SportType.RUN, "台北市", "2030-04-02T06:00", 10, 0, 60),
                r(SportType.BIKE, "台北市", "2030-05-02T06:00", 20, 0, 80),
                r(SportType.RUN, "台北市", "2030-06-02T06:00", 10, 0, 55));
        StatsView v = StatsService.compute(data, "year", LocalDate.of(2030, 6, 15), false);
        assertEquals(List.of("4月", "6月"), v.paceLabels());
        assertArrayEquals(new double[]{360, 330}, v.paceSeconds());
    }

    @Test
    void regionsAreSortedAndShortened() {
        List<CheckinRecord> data = List.of(
                r(SportType.RUN, "臺北市", "2030-04-02T06:00", 5, 0, 30),
                r(SportType.RUN, "台北市", "2030-04-03T06:00", 5, 0, 30),
                r(SportType.HIKE, "南投縣", "2030-04-04T06:00", 5, 0, 30));
        StatsView v = StatsService.compute(data, "year", LocalDate.of(2030, 6, 15), false);
        assertEquals("台北", v.regions().get(0).label());
        assertEquals(2, v.regions().get(0).count());
        assertEquals("南投", v.regions().get(1).label());
        // 臺北市和台北市算同一個 / 臺北市 and 台北市 are the same county
        assertEquals(2, v.countiesVisited());
        assertEquals(22, v.countiesTotal());
    }

    @Test
    void unknownRangeIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> StatsService.compute(List.of(), "decade", LocalDate.of(2030, 1, 1), false));
    }

    @Test
    void timeSlots() {
        assertEquals(0, StatsService.slot(4));
        assertEquals(1, StatsService.slot(8));
        assertEquals(2, StatsService.slot(16));
        assertEquals(3, StatsService.slot(17));
        assertEquals(3, StatsService.slot(2));
    }
}

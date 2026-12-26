package com.sportmap.app.trip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/**
 * 爬升剖面的計算（不需要 Android）/ Elevation profile calculations (no Android needed).
 */
public class ElevationProfileTest {

    // 多打很多個 0 不能讓畫面卡死 / Many extra zeros must not freeze the screen
    @Test
    public void absurdNumbersDrawNothing() {
        assertNull(ElevationProfile.of(null, 99999999999.0, 300, null));
        assertNull(ElevationProfile.of(null, Double.POSITIVE_INFINITY, 300, null));
        assertNull(ElevationProfile.of(null, 3, Integer.MAX_VALUE, null));
        ElevationProfile most = ElevationProfile.of(null, ElevationProfile.MAX_UP_KM, ElevationProfile.MAX_CLIMB_M, null);
        int step = ElevationProfileView.tickMinutes(most.minutesAt(1));
        assertTrue(step > 0 && most.minutesAt(1) / step <= 5);
    }

    static ElevationApi.Route yushan() {
        ElevationApi.Route r = new ElevationApi.Route();
        r.placeId = 2;
        r.source = "測試來源";
        r.points = Arrays.asList(new ElevationApi.Point(0, 2600, "塔塔加登山口"),
                new ElevationApi.Point(8.5, 3402, "排雲山莊"), new ElevationApi.Point(10.9, 3952, "玉山主峰"));
        return r;
    }

    @Test
    public void timeToTheSummitIsTheUphillPartOfTheEstimate() {
        ElevationProfile[] profiles = {ElevationProfile.of(null, 2.2, 312, 3417), ElevationProfile.of(yushan(), 10.9, 1340, 3952)};
        for (ElevationProfile p : profiles) {
            // 上山走單程＋全部爬升，下山只走單程 / Up: one way plus all the climb; down: one way only
            double down = p.upKm / 2 * 60;
            assertEquals(TripPlanActivity.walkingMinutes(p.upKm * 2, p.climbM), p.minutesAt(1) + down, 0.5);
            assertEquals(0, p.minutesAt(0), 0.001);
            for (int i = 1; i <= 20; i++) {
                assertTrue(p.minutesAt(i / 20.0) > p.minutesAt((i - 1) / 20.0));
            }
            assertEquals(0.4, p.positionAfter(p.minutesAt(0.4)), 0.001);
        }
    }

    @Test
    public void estimateIsLabeledAndEndsAtTheSummit() {
        ElevationProfile p = ElevationProfile.of(null, 2.2, 312, 3417);
        assertTrue(p.estimated);
        assertEquals(3105, p.heightAt(0), 0.01);
        assertEquals(3417, p.heightAt(1), 0.01);
        assertEquals(-1, p.steepestEnd());   // 推估的線不說哪裡最陡 / An estimate never claims a steepest section
        assertEquals(14, Math.round(p.averageGrade()));
        // 不知道海拔：只說比登山口高多少 / Unknown elevation: only the height gained
        ElevationProfile gain = ElevationProfile.of(null, 1.5, 300, null);
        assertFalse(gain.absolute);
        assertEquals("+300 m", ElevationProfileView.meters(gain, gain.heightAt(1)));
    }

    @Test
    public void routePointsAreUsedOnlyForThatRoute() {
        ElevationProfile p = ElevationProfile.of(yushan(), 10.9, 1340, 3952);
        assertFalse(p.estimated);
        assertEquals(3402, p.heightAt(8.5 / 10.9), 0.01);
        assertEquals(2, p.steepestEnd());
        assertEquals(23, Math.round(p.grade(2)));
        // 行程只走 3 km：不是同一條路，改用推估 / A 3 km trip is another route, so it is estimated
        assertTrue(ElevationProfile.of(yushan(), 3, 400, 3952).estimated);
        ElevationApi.Route empty = new ElevationApi.Route();
        assertTrue(ElevationProfile.of(empty, 2.2, 312, 3417).estimated);
    }

    @Test
    public void noChartWithoutDistanceOrClimb() {
        assertNull(ElevationProfile.of(null, 0, 300, 1000));
        assertNull(ElevationProfile.of(null, 2, 0, 1000));
    }

    @Test
    public void descentsDoNotCountAsClimb() {
        ElevationApi.Route r = new ElevationApi.Route();
        r.points = Arrays.asList(new ElevationApi.Point(0, 1000, null), new ElevationApi.Point(1, 1200, null),
                new ElevationApi.Point(2, 1100, null), new ElevationApi.Point(3, 1200, null));
        ElevationProfile p = ElevationProfile.of(r, 3, 300, 1200);
        // 下坡那 1 km 只花走路時間 30 分 / The descending km takes only the 30 walking minutes
        assertEquals(30, p.minutesAt(2 / 3.0) - p.minutesAt(1 / 3.0), 0.01);
        assertEquals(120, p.minutesAt(1), 0.01);
    }

    @Test
    public void ticksStayReadable() {
        assertEquals(60, ElevationProfileView.tickMinutes(97));
        assertEquals(120, ElevationProfileView.tickMinutes(461));
        assertTrue(100000 / ElevationProfileView.tickMinutes(100000) <= 5);
        assertEquals("05:44", ElevationProfileView.clock(300, 44));
        assertEquals("+44 分", ElevationProfileView.clock(-1, 44));
    }
}

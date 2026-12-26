package com.sportmap.app.trip;

import androidx.annotation.Nullable;

import java.util.List;

/**
 * 上山路段的爬升剖面（登山口到山頂，單程）：任何位置的海拔與走到那裡要幾分鐘。
 * 有沿途海拔就用真的點；沒有就用距離和爬升推估一條線（estimated = true，畫面要標「示意，非實測」）。
 * 時間和 TripPlanActivity.walkingMinutes 用同一個公式，走到山頂的時間等於預估時間的上山部分。
 *
 * Elevation profile of the way up (trailhead to summit): the elevation anywhere on it and the minutes to get there.
 * Uses the real points when the route has them, else a curve estimated from distance and climb (estimated = true,
 * which the screen must label 示意，非實測). Times use the TripPlanActivity.walkingMinutes formula, so the time to the
 * summit equals the uphill part of the estimate.
 */
public final class ElevationProfile {

    // 合理的上限，超過就是打錯了；沒有上限時，超大的數字會讓時間刻度算不完 / Sane limits: beyond them it is a typo, and a huge
    // number would keep the time ticks from ever finishing
    static final double MAX_UP_KM = 1000;
    static final int MAX_CLIMB_M = 20000;

    // 推估用的形狀：走了幾成的路、爬了幾成的高度（越接近山頂越陡）/ Estimated shape: share of distance → share of climb
    private static final double[][] SHAPE = {{0, 0}, {.2, .1}, {.4, .3}, {.6, .56}, {.8, .82}, {1, 1}};

    /** 單程公里 / One-way km */
    public final double upKm;
    /** 爬升公尺，算時間用 / Climb in meters, used for the times */
    public final int climbM;
    public final boolean estimated;
    /** 資料出處，推估的是 null / Data source, null when estimated */
    @Nullable
    public final String source;
    /** false = 不知道海拔，只能說「比登山口高多少」/ false = only the height above the trailhead is known */
    public final boolean absolute;

    // 每個點：走了幾成的路、高度（公尺）、累積爬升幾成 / Per point: share of distance, height (m), share of climb done
    private final double[] distance;
    private final double[] height;
    private final double[] climbed;

    private ElevationProfile(double upKm, int climbM, boolean estimated, @Nullable String source, boolean absolute,
                             double[] distance, double[] height) {
        this.upKm = upKm;
        this.climbM = climbM;
        this.estimated = estimated;
        this.source = source;
        this.absolute = absolute;
        this.distance = distance;
        this.height = height;
        climbed = new double[height.length];
        for (int i = 1; i < height.length; i++) {
            climbed[i] = climbed[i - 1] + Math.max(0, height[i] - height[i - 1]);   // 下坡不算爬升 / Descents add no climb
        }
        double total = climbed[climbed.length - 1];
        for (int i = 0; i < climbed.length; i++) {
            climbed[i] = total == 0 ? 0 : climbed[i] / total;
        }
    }

    /**
     * 做出剖面；沒有距離或爬升時回 null（不畫圖）。
     * Builds the profile, or null (no chart) without a distance or climb.
     *
     * @param route   後端的沿途海拔，可以是 null / the backend's route points, may be null
     * @param summitM 山頂海拔，不知道是 null / summit elevation, null if unknown
     */
    @Nullable
    public static ElevationProfile of(@Nullable ElevationApi.Route route, double upKm, int climbM, @Nullable Integer summitM) {
        // 沒填，或數字大到不可能是一趟登山（多打了幾個 0）就不畫 / Not filled in, or far too large for a hike (extra zeros typed)
        if (!(upKm > 0 && upKm <= MAX_UP_KM) || climbM <= 0 || climbM > MAX_CLIMB_M) {
            return null;
        }
        if (fits(route, upKm)) {
            List<ElevationApi.Point> points = route.points;
            double first = points.get(0).km;
            double span = points.get(points.size() - 1).km - first;
            double[] d = new double[points.size()];
            double[] h = new double[points.size()];
            for (int i = 0; i < d.length; i++) {
                d[i] = (points.get(i).km - first) / span;
                h[i] = points.get(i).elevationM;
            }
            return new ElevationProfile(upKm, climbM, false, route.source, true, d, h);
        }
        boolean absolute = summitM != null && summitM >= climbM;
        double base = absolute ? summitM - climbM : 0;
        double[] d = new double[SHAPE.length];
        double[] h = new double[SHAPE.length];
        for (int i = 0; i < d.length; i++) {
            d[i] = SHAPE[i][0];
            h[i] = base + SHAPE[i][1] * climbM;
        }
        return new ElevationProfile(upKm, climbM, true, null, absolute, d, h);
    }

    // 行程的距離和沿途資料差超過 5% 就不是同一條路，改用推估 / More than 5% off the route's length means another route: estimate
    private static boolean fits(@Nullable ElevationApi.Route route, double upKm) {
        if (route == null || route.points == null || route.points.size() < 2) {
            return false;
        }
        double span = route.points.get(route.points.size() - 1).km - route.points.get(0).km;
        return span > 0 && Math.abs(span - upKm) <= upKm * 0.05;
    }

    public int pointCount() {
        return distance.length;
    }

    /** 第 i 個點在全程的位置（0–1）/ Position of point i along the route, 0–1 */
    public double pointAt(int i) {
        return distance[i];
    }

    /** f（0 = 登山口、1 = 山頂）那裡的高度 / Height at f, where 0 = trailhead and 1 = summit */
    public double heightAt(double f) {
        return interpolate(height, f);
    }

    /** 從登山口走到 f 要幾分鐘，不含休息 / Minutes from the trailhead to f, rest not included */
    public double minutesAt(double f) {
        return Math.max(0, Math.min(1, f)) * upKm / TripPlanActivity.HIKE_KMH * 60
                + interpolate(climbed, f) * climbM / 300.0 * 30;
    }

    /** 走了 minutes 分鐘時在哪裡（0–1）/ Where one is after this many minutes, 0–1 */
    public double positionAfter(double minutes) {
        double lo = 0;
        double hi = 1;
        for (int i = 0; i < 30; i++) {
            double mid = (lo + hi) / 2;
            if (minutesAt(mid) < minutes) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** 最陡一段的終點索引（起點是前一個點）；推估的線沒有意義，回 -1 / End index of the steepest section; -1 when estimated */
    public int steepestEnd() {
        if (estimated) {
            return -1;
        }
        int best = 1;
        for (int i = 2; i < distance.length; i++) {
            if (grade(i) > grade(best)) {
                best = i;
            }
        }
        return best;
    }

    /** 前一個點到第 i 個點的坡度（%）/ Grade from the previous point to point i, in percent */
    public double grade(int i) {
        return (height[i] - height[i - 1]) / ((distance[i] - distance[i - 1]) * upKm * 1000) * 100;
    }

    /** 全程平均坡度（%）/ Average grade in percent */
    public double averageGrade() {
        return (height[height.length - 1] - height[0]) / (upKm * 1000) * 100;
    }

    public double lowest() {
        double v = height[0];
        for (double h : height) {
            v = Math.min(v, h);
        }
        return v;
    }

    public double highest() {
        double v = height[0];
        for (double h : height) {
            v = Math.max(v, h);
        }
        return v;
    }

    private double interpolate(double[] values, double f) {
        double at = Math.max(0, Math.min(1, f));
        for (int i = 1; i < distance.length; i++) {
            if (at <= distance[i]) {
                return values[i - 1] + (values[i] - values[i - 1]) * (at - distance[i - 1]) / (distance[i] - distance[i - 1]);
            }
        }
        return values[values.length - 1];
    }
}

package com.sportmap.place;

import java.util.ArrayList;
import java.util.List;

/**
 * GET /api/places/{id}/elevation 的回傳格式：登山口到山頂的爬升剖面。
 * 沒有沿途海拔的地點 points 是空的，由 App 用距離和爬升推估（畫面標「示意，非實測」）。
 *
 * Response of GET /api/places/{id}/elevation: the profile from the trailhead to the summit.
 * Places without points return an empty list and the app estimates a curve, labeled 示意，非實測.
 *
 * @param source              資料出處，沒有資料是 null / where the data comes from, null without data
 * @param distanceKm          單程里程 / one-way km
 * @param climbM              路上往上爬的公尺數加總（下坡不扣）/ sum of the uphill parts (descents not subtracted)
 * @param averageGradePercent 起點到終點的平均坡度（%）/ average grade from start to end in percent
 * @param steepest            最陡的一段，沒有資料是 null / the steepest section, null without data
 */
public record ElevationView(Long placeId, String source, double distanceKm, int climbM, int averageGradePercent,
                            Section steepest, List<Point> points) {

    /** 沿途的一個點 / One point on the route */
    public record Point(double km, int elevationM, String name) {
    }

    /** 路線的一段與平均坡度 / A section of the route and its average grade */
    public record Section(double fromKm, double toKm, int gradePercent) {
    }

    /** 由沿途的點算出坡度，點要依里程排好 / Compute the grades from points sorted by km */
    public static ElevationView of(Long placeId, List<ProfilePoint> rows) {
        if (rows.size() < 2) {
            return new ElevationView(placeId, null, 0, 0, 0, null, List.of());
        }
        List<Point> points = new ArrayList<>();
        Section steepest = null;
        double steepestGrade = Double.NEGATIVE_INFINITY;
        int climb = 0;
        for (int i = 0; i < rows.size(); i++) {
            ProfilePoint p = rows.get(i);
            points.add(new Point(p.getDistanceKm(), p.getElevationM(), p.getWaypoint()));
            if (i == 0) {
                continue;
            }
            ProfilePoint before = rows.get(i - 1);
            climb += Math.max(0, p.getElevationM() - before.getElevationM());
            double grade = grade(before, p);
            if (grade > steepestGrade) {
                steepestGrade = grade;
                steepest = new Section(before.getDistanceKm(), p.getDistanceKm(), (int) Math.round(grade));
            }
        }
        ProfilePoint first = rows.get(0);
        ProfilePoint last = rows.get(rows.size() - 1);
        return new ElevationView(placeId, first.getSource(), last.getDistanceKm() - first.getDistanceKm(), climb,
                (int) Math.round(grade(first, last)), steepest, points);
    }

    // 坡度（%）＝ 高度差 ÷ 水平距離 × 100 / Grade in percent = rise / distance × 100
    private static double grade(ProfilePoint from, ProfilePoint to) {
        return (to.getElevationM() - from.getElevationM()) / ((to.getDistanceKm() - from.getDistanceKm()) * 1000) * 100;
    }
}

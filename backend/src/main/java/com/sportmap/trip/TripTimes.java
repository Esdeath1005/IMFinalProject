package com.sportmap.trip;

import com.sportmap.place.SportType;

/**
 * 預估活動時間，與 App 的 TripPlanActivity.estimateMinutes 公式相同（改一邊就要改另一邊）。
 * Activity-time estimate, the same formulas as the app's TripPlanActivity.estimateMinutes (keep both in sync).
 *
 * 登山 HIKE：平地每小時 2 km，每爬升 300 m 多加 30 分鐘 / 2 km per hour plus 30 minutes per 300 m of climb
 * 路跑 RUN：每小時 8 km / 8 km per hour
 * 自行車 BIKE：每小時 15 km / 15 km per hour
 * 水上 WATER：沒有公式，使用者自己填活動時間 / No formula; the user enters the activity time
 */
public final class TripTimes {

    // 各運動的平均速度（公里／小時）/ Average speed of each sport in km per hour
    static final double HIKE_KMH = 2.0;
    static final double RUN_KMH = 8.0;
    static final double BIKE_KMH = 15.0;

    private TripTimes() {
    }

    public static int walkingMinutes(double km, int climbM) {
        return (int) Math.round(km / HIKE_KMH * 60 + climbM / 300.0 * 30);
    }

    /**
     * 依運動估算活動分鐘數（不含休息）。水上活動直接用 durationMinutes。
     * Estimated activity minutes for a sport, rest not included. Water sports use durationMinutes as given.
     */
    public static int estimateMinutes(SportType sport, double km, int climbM, Integer durationMinutes) {
        switch (sport) {
            case HIKE:
                return walkingMinutes(km, climbM);
            case RUN:
                return (int) Math.round(km / RUN_KMH * 60);
            case BIKE:
                return (int) Math.round(km / BIKE_KMH * 60);
            default:
                return durationMinutes == null ? 0 : durationMinutes;
        }
    }
}

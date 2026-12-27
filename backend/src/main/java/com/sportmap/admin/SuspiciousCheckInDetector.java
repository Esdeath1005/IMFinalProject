package com.sportmap.admin;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;

/**
 * 找出可疑的打卡（純計算，不讀寫資料庫，方便測試）。
 * 只看已驗證的打卡：補登本來就不列入排行榜，不用審核。一次打卡只標一條規則，依下面的順序取第一條。
 *
 * Finds suspicious check-ins (pure computation with no database access, so it is easy to test).
 * Only verified check-ins are flagged: backfills never rank, so there is nothing to review. Each check-in gets at
 * most one rule, the first that matches in the order below.
 */
final class SuspiciousCheckInDetector {

    static final double ACCURACY_FLAG_M = 50;       // 門檻 100 m 的一半 / Half of the 100 m limit
    static final int DISTANCE_FLAG_M = 150;         // 門檻 200 m 的 3/4 / Three quarters of the 200 m limit
    static final double SPEED_FLAG_KMH = 120;       // 門檻是 300 km/h；超過 120 km/h 已比開車還快 / Limit is 300 km/h; above 120 km/h beats driving
    static final long OLD_PHOTO_DAYS = 3;           // 照片拍攝到上傳超過幾天 / Days from photo to upload
    static final int MANY_PER_DAY = 5;              // 同一天第幾次已驗證打卡開始標 / Verified check-ins per day before flagging

    private static final double EARTH_RADIUS_M = 6_371_000;

    private SuspiciousCheckInDetector() {
    }

    /** 一筆標記結果 / One flag. */
    record Flag(long checkInId, SuspicionRule rule, String detail) {
    }

    /**
     * @param ordered 有定位的打卡，依使用者、時間排序 / Located check-ins ordered by user, then time
     */
    static List<Flag> scan(List<CheckIn> ordered) {
        List<Flag> flags = new ArrayList<>();
        CheckIn previous = null;
        Map<String, Integer> perDay = new HashMap<>();
        for (CheckIn c : ordered) {
            CheckIn prev = previous != null && Objects.equals(previous.getUserId(), c.getUserId()) ? previous : null;
            previous = c;
            if (!c.isVerified()) continue;
            LocalDate day = c.getCheckedInAt().toLocalDate();
            int nth = perDay.merge(c.getUserId() + "/" + day, 1, Integer::sum);
            Flag flag = check(c, prev, nth);
            if (flag != null) flags.add(flag);
        }
        return flags;
    }

    private static Flag check(CheckIn c, CheckIn prev, int nthToday) {
        long id = c.getId();
        Double speed = speedKmh(prev, c);
        if (speed != null && speed > SPEED_FLAG_KMH) {
            double km = metres(prev, c) / 1000;
            long minutes = Math.max(1, Duration.between(prev.getCheckedInAt(), c.getCheckedInAt()).toMinutes());
            return new Flag(id, SuspicionRule.TOO_FAST, String.format(Locale.ROOT,
                    "%d 分鐘內從「%s」移動約 %.0f km 到這裡，推算時速 %.0f km。",
                    minutes, prev.getPlace().getName(), km, speed));
        }
        if (c.getDistanceM() != null && c.getDistanceM() > DISTANCE_FLAG_M) {
            return new Flag(id, SuspicionRule.FAR_FROM_PLACE,
                    "打卡位置距離地點 " + c.getDistanceM() + " m，接近 200 m 的門檻。");
        }
        if (c.getMethod() == CheckInMethod.GPS && c.getAccuracyM() != null && c.getAccuracyM() > ACCURACY_FLAG_M) {
            return new Flag(id, SuspicionRule.LOW_ACCURACY, String.format(Locale.ROOT,
                    "GPS 精準度 ±%.0f m，門檻是 100 m。", c.getAccuracyM()));
        }
        if (c.getMethod() == CheckInMethod.PHOTO && c.getCreatedAt() != null) {
            long days = Duration.between(c.getCheckedInAt(), c.getCreatedAt()).toDays();
            if (days >= OLD_PHOTO_DAYS) {
                return new Flag(id, SuspicionRule.OLD_PHOTO, "照片拍攝時間比上傳早 " + days + " 天。");
            }
        }
        if (nthToday >= MANY_PER_DAY) {
            return new Flag(id, SuspicionRule.MANY_IN_DAY, "這是同一天第 " + nthToday + " 次已驗證的打卡。");
        }
        return null;
    }

    // 兩次打卡之間的時速；缺座標或時間沒前進就回 null / Speed between two check-ins; null without positions or time
    static Double speedKmh(CheckIn from, CheckIn to) {
        if (from == null) return null;
        Double m = metres(from, to);
        if (m == null) return null;
        long seconds = Duration.between(from.getCheckedInAt(), to.getCheckedInAt()).getSeconds();
        if (seconds <= 0) return m > 1000 ? Double.POSITIVE_INFINITY : null;
        return m / 1000 / (seconds / 3600.0);
    }

    // 兩個打卡位置的距離（公尺，Haversine）/ Distance between two check-in positions in metres (haversine)
    private static Double metres(CheckIn a, CheckIn b) {
        if (a.getLatitude() == null || a.getLongitude() == null || b.getLatitude() == null || b.getLongitude() == null) {
            return null;
        }
        double lat1 = Math.toRadians(a.getLatitude()), lat2 = Math.toRadians(b.getLatitude());
        double dLat = lat2 - lat1, dLon = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
    }
}

package com.sportmap.checkin;

import java.time.LocalDateTime;

import com.sportmap.place.SportType;

/**
 * 回傳給 App 的一筆打卡（含地點名稱與運動，足跡時間軸直接拿來顯示）。
 * One check-in as returned to the app, with the place name and sport so the timeline can show it directly.
 */
public record CheckInView(
        Long id,
        Long placeId,
        String placeName,       // 地點名稱 / Place name
        String county,          // 縣市 / County or city
        SportType sportType,    // HIKE、WATER、RUN、BIKE
        CheckInMethod method,   // GPS、PHOTO、MANUAL
        boolean verified,       // true = 已驗證、false = 補登 / true = verified, false = backfill
        Integer distanceM,      // 與地點距離（公尺），手動是 null / Distance in meters, null for manual
        int visitNumber,        // 第幾次造訪 / Visit number
        LocalDateTime checkedInAt,
        String journalTitle) {  // 日誌標題，還沒寫是 null / Journal title, null until written

    static CheckInView of(CheckIn c) {
        return of(c, null);
    }

    static CheckInView of(CheckIn c, String journalTitle) {
        return new CheckInView(c.getId(), c.getPlace().getId(), c.getPlace().getName(), c.getPlace().getCounty(),
                c.getPlace().getSportType(), c.getMethod(), c.isVerified(), c.getDistanceM(),
                c.getVisitNumber(), c.getCheckedInAt(), journalTitle);
    }
}

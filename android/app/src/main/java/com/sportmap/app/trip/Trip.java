package com.sportmap.app.trip;

/**
 * 一個行程，欄位名稱必須和後端 TripView 的 JSON 一樣。時間是 "2026-12-19T05:00:00" 這種字串。
 * A trip; field names must match the backend TripView JSON. Times are strings like "2026-12-19T05:00:00".
 */
public class Trip {

    public long id;
    public long placeId;
    public String placeName;   // 地點名稱 / Place name
    public String county;      // 縣市 / County
    public String sportType;   // HIKE、WATER、RUN、BIKE
    public String title;       // 行程名稱 / Trip title
    public String startAt;     // 出發時間 / Start time
    public String returnAt;    // 預計下山時間 / Planned return time
    public double distanceKm;
    public int climbM;
    public int restMinutes;
    public Integer durationMinutes;   // 水上活動的活動時間 / Activity minutes for water sports
    public String companions;  // 同行人，用「、」分隔，可能是 null / Companions separated by 、, may be null
    public int gearPacked;
    public int gearTotal;
    public String gearItems;   // 勾了哪幾項裝備，例如 "0,1,2,5"，可能是 null / Packed item indexes, e.g. "0,1,2,5"; may be null
    public String contactName;    // 緊急聯絡人 / Emergency contact
    public String contactPhone;
    public Long contactUserId;    // 聯絡人是 App 好友時的使用者 id / The contact's user id if they are an app friend
    public String status;      // PLANNED、ACTIVE、OVERDUE、NOTIFIED、DONE
    // 後端算好的倒數秒數，不受手機時區影響 / Countdowns computed by the backend, unaffected by the phone's time zone
    public long secondsUntilReturn;
    public Long secondsUntilNotify;

    public boolean isDone() {
        return "DONE".equals(status);
    }

    /** 已出發還沒結束（行進中、已逾時、已通知）/ Started and not finished yet */
    public boolean isUnderWay() {
        return "ACTIVE".equals(status) || "OVERDUE".equals(status) || "NOTIFIED".equals(status);
    }
}

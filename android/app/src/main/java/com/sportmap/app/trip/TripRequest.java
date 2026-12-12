package com.sportmap.app.trip;

/**
 * 新增行程時送給後端的資料，欄位對應後端 TripRequest。
 * The body sent to create a trip; matches the backend TripRequest.
 */
public class TripRequest {

    public long placeId;
    public String title;
    public String startAt;     // 例如 "2026-12-19T05:00:00" / e.g. "2026-12-19T05:00:00"
    public double distanceKm;
    public int climbM;
    public int restMinutes;
    public Integer durationMinutes;   // 只有水上活動要給 / Water sports only
    public String companions;
    public int gearPacked;
    public int gearTotal;
    public String contactName;    // 緊急聯絡人 / Emergency contact
    public String contactPhone;
    public Long contactUserId;    // App 好友才有 / Only for app friends
    public String gearItems;      // 勾了哪幾項裝備，例如 "0,1,2,5" / Packed item indexes, e.g. "0,1,2,5"
}

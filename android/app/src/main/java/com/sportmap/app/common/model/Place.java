package com.sportmap.app.common.model;

/**
 * 地點，欄位名稱必須和後端 JSON 一樣。
 * A place; field names must match the backend JSON exactly.
 */
public class Place {

    public long id;
    public String name;        // 地點名稱 / Place name
    public String county;      // 縣市 / County or city
    public String sportType;   // HIKE、WATER、RUN、BIKE
    public double latitude;    // 緯度 / Latitude
    public double longitude;   // 經度 / Longitude
    public String township;    // 鄉鎮市區 / Township or district
    public Integer elevationM; // 海拔（公尺），只有登山有 / Elevation in meters, hiking only (may be null)
    public Double distanceKm;  // 路線長度（公里）：登山是單程，其他是整條路線 / Route km: one way for hikes, whole course otherwise (may be null)
    public Integer climbM;     // 累積爬升（公尺）/ Total climb in meters (may be null)
    public String difficulty;  // 入門、中級、進階 / Difficulty
    public Integer baiyueRank; // 百岳編號，不是百岳是 null / 100-peaks rank, null if not one of them
}

package com.sportmap.app.checkin;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

/**
 * 打卡 API，對應後端 CheckInController。欄位名稱必須和後端 JSON 一樣。
 * Check-in API, matching the backend CheckInController. Field names must match the backend JSON.
 */
public interface CheckInApi {

    @POST("api/checkins")
    Call<Result> create(@Body Request request);

    // 我的全部打卡，新的在前（足跡時間軸用）/ All my check-ins, newest first (for the timeline)
    @GET("api/checkins")
    Call<List<Entry>> list();

    // 已點亮的地點 id（補登也算），地圖用（第 2 份）/ Ids of lit places (backfills included), for the map (share 2)
    @GET("api/checkins/lit-places")
    Call<List<Long>> litPlaces();

    /** 送給後端的打卡資料 / Check-in data sent to the backend */
    class Request {
        public long placeId;
        public String method;       // GPS、PHOTO、MANUAL
        public Double latitude;     // 手動時是 null / null for manual
        public Double longitude;
        public Double accuracyM;    // 只有 GPS 需要 / GPS only
        public String takenAt;      // 例如 2026-01-18T06:42:00 / e.g. 2026-01-18T06:42:00
    }

    /** 打卡成功的結果 / Result of a successful check-in */
    class Result {
        public long id;
        public String placeName;
        public boolean verified;
        public int visitNumber;     // 第幾次造訪 / Visit number
    }

    /** 防作弊沒通過（HTTP 422）/ Anti-cheat rejection (HTTP 422) */
    class Rejection {
        public String reason;
    }

    /** 打卡紀錄的一筆（GET /api/checkins）/ One check-in record from GET /api/checkins */
    class Entry {
        public long id;
        public long placeId;
        public String placeName;
        public String county;
        public String sportType;    // HIKE、WATER、RUN、BIKE
        public String method;       // GPS、PHOTO、MANUAL
        public boolean verified;    // true = 已驗證、false = 補登 / true = verified, false = backfill
        public Integer distanceM;   // 手動是 null / null for manual
        public int visitNumber;
        public String checkedInAt;  // 例如 2026-01-18T06:42:00 / e.g. 2026-01-18T06:42:00
        public String journalTitle; // 日誌標題，還沒寫是 null / Journal title, null until written
    }
}

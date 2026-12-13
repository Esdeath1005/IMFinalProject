package com.sportmap.app.footprint;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PUT;
import retrofit2.http.Path;

/**
 * 日誌 API，對應後端 JournalController。欄位名稱必須和後端 JSON 一樣。
 * Journal API, matching the backend JournalController. Field names must match the backend JSON.
 */
public interface JournalApi {

    @GET("api/checkins/{id}/journal")
    Call<Journal> get(@Path("id") long checkInId);

    @PUT("api/checkins/{id}/journal")
    Call<Journal> save(@Path("id") long checkInId, @Body Content content);

    /** 可以編輯的內容 / The editable contents */
    class Content {
        public String title;
        public String note;
        public String weather;      // 晴、多雲、雨、雪
        public String mood;         // 超開心、還不錯、好累
        public String difficulty;   // 輕鬆、剛好、吃力
    }

    /** 打卡資訊＋日誌內容（還沒寫時內容是 null）/ Check-in info plus the journal (null until written) */
    class Journal extends Content {
        public long checkInId;
        public String placeName;
        public String county;
        public String sportType;    // HIKE、WATER、RUN、BIKE
        public String method;       // GPS、PHOTO、MANUAL
        public boolean verified;
        public Integer distanceM;
        public String checkedInAt;  // 例如 2026-01-18T06:42:00 / e.g. 2026-01-18T06:42:00
    }
}

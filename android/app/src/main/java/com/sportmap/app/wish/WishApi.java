package com.sportmap.app.wish;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 願望清單 API，欄位名稱必須和後端 JSON 一樣。都要登入。
 * 地點詳情（第 2 份）的「加入願望」也可以用 create。
 *
 * Wish list API; field names must match the backend JSON. Sign-in required.
 * The place detail screen (share 2) can use create for its "add to wishes" button.
 */
public interface WishApi {

    @GET("api/wishes")
    Call<YearWishes> year(@Query("year") int year);

    // 同一年已有這個地點時回 409，message 可以直接顯示 / 409 when that year already has the place; show its message as is
    @POST("api/wishes")
    Call<Wish> create(@Body CreateRequest request);

    @PUT("api/wishes/{id}")
    Call<Wish> update(@Path("id") long id, @Body UpdateRequest request);

    @DELETE("api/wishes/{id}")
    Call<Void> delete(@Path("id") long id);

    /** 一整年的願望 / A year of wishes */
    class YearWishes {
        public int year;
        public int total;
        public int fulfilled;
        public int ratePercent;
        public Integer lastYearRatePercent;   // null = 前一年沒有願望 / null when last year had none
        public List<Wish> wishes;
    }

    class Wish {
        public long id;
        public long placeId;
        public String placeName;
        public String county;
        public String sport;              // HIKE、WATER、RUN、BIKE
        public int targetYear;
        public Integer targetMonth;       // null = 還沒排月份 / null = no month yet
        public String note;
        public String fulfilledAt;        // null = 還沒去 / null = not visited yet
        public Boolean verified;          // false = 用補登實現 / false = fulfilled by a backfill
        public String method;             // GPS、PHOTO、MANUAL
        public Long fulfilledCheckInId;   // 讓願望實現的那次打卡 / The check-in that fulfilled it
        public boolean overdue;           // 時間過了還沒去 / Past its time without a visit
    }

    class CreateRequest {
        public long placeId;
        public int targetYear;
        public Integer targetMonth;
        public String note;
    }

    /** 沒送的月份和備註會被清空，所以要把原本的值一起送 / A missing month or note is cleared, so send the current values too */
    class UpdateRequest {
        public int targetYear;
        public Integer targetMonth;
        public String note;
    }
}

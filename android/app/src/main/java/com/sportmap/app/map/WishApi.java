package com.sportmap.app.map;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 地點詳情的「加入願望」，對應第 3 份後端的 /api/wishes（docs/WORK_PACKAGES_2.md 第 3 份，要登入）。
 * 第 3 份還沒做好時會回 404，畫面會說明功能還沒開放，不會假裝已經存好。
 *
 * "Add to wish list" on the place detail screen, using share 3's /api/wishes (docs/WORK_PACKAGES_2.md, share 3; needs
 * sign-in). Until share 3 builds it the backend answers 404 and the screen says so instead of pretending it was saved.
 */
public interface WishApi {

    @GET("api/wishes")
    Call<Year> year(@Query("year") int year);

    @POST("api/wishes")
    Call<Wish> add(@Body Request request);

    @DELETE("api/wishes/{id}")
    Call<Void> remove(@Path("id") long id);

    /** 新增願望 / A new wish */
    class Request {
        public final long placeId;
        public final int targetYear;
        public final Integer targetMonth;   // null = 還沒排月份 / null = no month yet

        public Request(long placeId, int targetYear, Integer targetMonth) {
            this.placeId = placeId;
            this.targetYear = targetYear;
            this.targetMonth = targetMonth;
        }
    }

    /** 一個願望 / One wish */
    class Wish {
        public long id;
        public long placeId;
        public int targetYear;
        public Integer targetMonth;
        public String fulfilledAt;          // null = 還沒實現 / null = not fulfilled yet
    }

    /** 一年的願望 / One year's wishes */
    class Year {
        public List<Wish> wishes;
    }
}

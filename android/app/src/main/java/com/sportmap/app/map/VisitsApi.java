package com.sportmap.app.map;

import com.sportmap.app.checkin.CheckInApi;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;

/**
 * 地點詳情的造訪紀錄，來自第 3 份後端的 GET /api/checkins（要登入）。獨立成一個介面，不用改第 3 份的 CheckInApi。
 * Visits shown on the place detail screen, from share 3's GET /api/checkins (needs sign-in). Its own interface, so share
 * 3's CheckInApi stays unchanged.
 */
public interface VisitsApi {

    @GET("api/checkins")
    Call<List<CheckInApi.Entry>> checkIns();
}

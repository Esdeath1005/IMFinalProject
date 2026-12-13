package com.sportmap.app.map;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;

/**
 * 地圖要的「已點亮地點」，對應第 3 份後端的 GET /api/checkins/lit-places（補登也算，要登入）。
 * 獨立成一個介面，第 3 份的 CheckInApi 和它的測試替身都不用改。
 *
 * The map's lit places, from share 3's GET /api/checkins/lit-places (backfills included, sign-in required).
 * Kept as its own interface so share 3's CheckInApi and its test fakes stay unchanged.
 */
public interface LitPlacesApi {

    @GET("api/checkins/lit-places")
    Call<List<Long>> litPlaces();
}

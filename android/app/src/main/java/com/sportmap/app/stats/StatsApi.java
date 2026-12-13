package com.sportmap.app.stats;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/**
 * 統計 API，對應後端 stats/StatsController。用法：ApiClient.create(StatsApi.class)。
 * Statistics API, matching the backend stats/StatsController. Use ApiClient.create(StatsApi.class).
 */
public interface StatsApi {

    /** range：week、month、year；日期不給就是今天 / range is week, month or year; the date defaults to today */
    @GET("api/stats")
    Call<StatsResponse> stats(@Query("range") String range);
}

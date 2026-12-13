package com.sportmap.app.trip;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/**
 * 天氣 API，對應後端 WeatherController。date 是 null 就是接下來 24 小時。
 * Weather API, matching the backend WeatherController. A null date means the next 24 hours.
 */
public interface WeatherApi {

    @GET("api/weather")
    Call<Weather> forecast(@Query("placeId") long placeId, @Query("date") String date);
}

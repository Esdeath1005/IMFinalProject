package com.sportmap.app.trip;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

/**
 * 行程 API，對應後端 TripController。用法：ApiClient.create(TripApi.class)。
 * Trip API, matching the backend TripController. Use ApiClient.create(TripApi.class).
 */
public interface TripApi {

    @GET("api/trips")
    Call<List<Trip>> listTrips();

    @GET("api/trips/{id}")
    Call<Trip> getTrip(@Path("id") long id);

    @POST("api/trips")
    Call<Trip> createTrip(@Body TripRequest request);

    /** 修改還沒出發的行程 / Change a trip that has not started */
    @PUT("api/trips/{id}")
    Call<Trip> updateTrip(@Path("id") long id, @Body TripRequest request);

    @DELETE("api/trips/{id}")
    Call<Void> deleteTrip(@Path("id") long id);

    // ===== 行進中安全分享，規則見後端 TripSafetyService / On-trip safety; rules in the backend TripSafetyService =====

    @POST("api/trips/{id}/start")
    Call<Trip> start(@Path("id") long id);

    @POST("api/trips/{id}/extend")
    Call<Trip> extend(@Path("id") long id);

    @POST("api/trips/{id}/safe")
    Call<Trip> safe(@Path("id") long id);

    @POST("api/trips/{id}/sos")
    Call<Trip> sos(@Path("id") long id);

    /** 示範用：跳到逾時或通知聯絡人 / Demo only: jump to overdue or contact notified */
    @POST("api/trips/{id}/demo-skip")
    Call<Trip> demoSkip(@Path("id") long id);
}

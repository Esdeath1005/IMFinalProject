package com.sportmap.app.event.api;

import java.util.List;

import com.sportmap.app.event.api.EventModels.BookmarkRequest;
import com.sportmap.app.event.api.EventModels.EventDetail;
import com.sportmap.app.event.api.EventModels.EventSummary;
import com.sportmap.app.event.api.EventModels.FinishRequest;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 賽事 API（工作包 J），對應後端 event/EventController。
 * Event API (work package J), matching the backend event/EventController.
 */
public interface EventApi {

    // month：1～12；sport：HIKE、WATER、RUN、BIKE；都可以是 null / Both filters may be null
    @GET("api/events")
    Call<List<EventSummary>> events(@Query("month") Integer month, @Query("sport") String sport);

    @GET("api/events/{id}")
    Call<EventDetail> event(@Path("id") long id);

    @PUT("api/events/{id}/bookmark")
    Call<EventDetail> bookmark(@Path("id") long id, @Body BookmarkRequest body);

    @POST("api/events/{id}/finish")
    Call<EventDetail> finish(@Path("id") long id, @Body FinishRequest body);

    @DELETE("api/events/{id}/finish")
    Call<EventDetail> unfinish(@Path("id") long id);
}

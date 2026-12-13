package com.sportmap.app.common.network;

import java.util.List;

import com.sportmap.app.common.model.Place;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * 地點 API，對應後端 PlaceController。
 * Place API, matching the backend PlaceController.
 */
public interface PlaceApi {

    @GET("api/places")
    Call<List<Place>> listPlaces();

    // 單一地點詳情 / One place with its details
    @GET("api/places/{id}")
    Call<Place> getPlace(@Path("id") long id);
}

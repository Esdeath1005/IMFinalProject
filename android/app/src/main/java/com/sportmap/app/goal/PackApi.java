package com.sportmap.app.goal;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

/** 主題包 API，都要登入 / Theme pack API; every call needs a login */
public interface PackApi {

    @GET("api/packs")
    Call<List<PackModels.Summary>> list();

    @GET("api/packs/{code}")
    Call<PackModels.Detail> detail(@Path("code") String code);

    @POST("api/packs/{code}/start")
    Call<PackModels.Detail> start(@Path("code") String code);
}

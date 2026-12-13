package com.sportmap.app.gamification;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PUT;

/**
 * 遊戲化 API，對應後端 gamification/GamificationController。用法：ApiClient.create(GamificationApi.class)。
 * Gamification API, matching the backend gamification/GamificationController.
 */
public interface GamificationApi {

    @GET("api/achievements")
    Call<GamificationModels.Achievements> achievements();

    @GET("api/stamps")
    Call<GamificationModels.Stamps> stamps();

    @GET("api/titles")
    Call<GamificationModels.Titles> titles();

    /** 換稱號，只能換成已擁有的（否則 409）/ Equip a title; it must be owned (409 otherwise) */
    @PUT("api/me/title")
    Call<GamificationModels.Titles> equip(@Body GamificationModels.EquipRequest request);
}

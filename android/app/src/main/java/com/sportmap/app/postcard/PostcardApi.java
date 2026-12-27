package com.sportmap.app.postcard;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 明信片 API，對應後端 PostcardController，都要登入。好友和打卡是別份的 API，這裡只讀需要的欄位。
 * Postcard API, matching the backend PostcardController; sign-in required. Friends and check-ins belong to other
 * shares; only the fields needed here are read.
 */
public interface PostcardApi {

    /** data 是 JSON（Content-Type 要是 application/json），photo 是 JPG / data is JSON, photo a JPG */
    @Multipart
    @POST("api/postcards")
    Call<Postcard> send(@Part("data") RequestBody data, @Part MultipartBody.Part photo);

    @GET("api/postcards/inbox")
    Call<List<Postcard>> inbox();

    @GET("api/postcards/sent")
    Call<List<Postcard>> sent();

    // 收件人第一次打開時，後端會記成已讀 / The recipient's first call marks it as read
    @GET("api/postcards/{id}")
    Call<Postcard> open(@Path("id") long id);

    // 展示用：只快轉自己的明信片 / For presentations: only moves the caller's own postcards
    @POST("api/demo/postcards/fast-forward")
    Call<FastForward> fastForward(@Query("days") int days);

    @GET("api/friends")
    Call<List<Friend>> friends();

    @GET("api/checkins")
    Call<List<CheckIn>> checkIns();

    /** 寄出時的 data / The data part when sending */
    class Request {
        public long checkInId;
        public String deliveryType;
        public String recipientUsername;    // FRIEND 必填 / FRIEND only
        public Long replyToId;
        public String message;
        public boolean handwriting;
        public String photoTakenAt;
        public Double photoLatitude;
        public Double photoLongitude;
        public String deliverAfter;         // SELF 必填 / SELF only
    }

    class FastForward {
        public int days;
        public int delivered;
    }

    class Friend {
        public String name;
        public String avatarColor;
        public String username;
        public boolean hasAccount;          // 沒有帳號的示範好友收不到 / Demo friends without an account cannot receive
    }

    class CheckIn {
        public long id;
        public long placeId;
        public String placeName;
        public String method;
        public boolean verified;
        public String checkedInAt;
    }
}

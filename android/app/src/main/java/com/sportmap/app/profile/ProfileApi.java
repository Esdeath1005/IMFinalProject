package com.sportmap.app.profile;

import com.sportmap.app.profile.ProfileModels.AccountStatus;
import com.sportmap.app.profile.ProfileModels.Blocked;
import com.sportmap.app.profile.ProfileModels.DeviceSession;
import com.sportmap.app.profile.ProfileModels.LinkedAccount;
import com.sportmap.app.profile.ProfileModels.LoginRecord;
import com.sportmap.app.profile.ProfileModels.NotificationPage;
import com.sportmap.app.profile.ProfileModels.NotificationSettings;
import com.sportmap.app.profile.ProfileModels.Payment;
import com.sportmap.app.profile.ProfileModels.PendingCode;
import com.sportmap.app.profile.ProfileModels.Plan;
import com.sportmap.app.profile.ProfileModels.Preferences;
import com.sportmap.app.profile.ProfileModels.Privacy;
import com.sportmap.app.profile.ProfileModels.Profile;
import com.sportmap.app.profile.ProfileModels.PublicProfile;
import com.sportmap.app.profile.ProfileModels.RecoveryCodes;
import com.sportmap.app.profile.ProfileModels.SecurityOverview;
import com.sportmap.app.profile.ProfileModels.Subscription;
import com.sportmap.app.profile.ProfileModels.TotpSetup;
import com.sportmap.app.profile.ProfileModels.UsernameCheck;
import com.sportmap.app.profile.ProfileModels.ZoneList;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Streaming;

/**
 * 個人資料與設定 API（工作包 A＋B 的 /api/me/**），說明見 docs/AUTH_SETTINGS_API.md。
 * 標「reauth」的要先用 Reauth 取得 X-Reauth-Token。更新類請求只放有改的欄位。
 *
 * Profile and settings API. Calls marked "reauth" need an X-Reauth-Token from Reauth.
 * Update requests hold only the changed fields.
 */
public interface ProfileApi {

    String REAUTH = "X-Reauth-Token";

    // ===== 個人資料 / Profile =====

    @GET("api/me")
    Call<Profile> me();

    @PUT("api/me")
    Call<Profile> updateMe(@Body Map<String, Object> changes);

    @PUT("api/me/username")
    Call<Profile> changeUsername(@Body Map<String, Object> body);

    @GET("api/users/username-available")
    Call<UsernameCheck> usernameAvailable(@Query("username") String username);

    @Multipart
    @POST("api/me/avatar")
    Call<Profile> uploadAvatar(@Part MultipartBody.Part file);

    @DELETE("api/me/avatar")
    Call<Profile> removeAvatar();

    @GET("api/me/preview")
    Call<PublicProfile> preview(@Query("as") String as);

    // ===== 帳號與安全 / Account and security =====

    @GET("api/me/security")
    Call<SecurityOverview> security();

    @PUT("api/me/password")   // reauth
    Call<Map<String, Object>> changePassword(@Header(REAUTH) String reauth, @Body Map<String, Object> body);

    @POST("api/me/email")     // reauth
    Call<PendingCode> changeEmail(@Header(REAUTH) String reauth, @Body Map<String, Object> body);

    @POST("api/me/email/confirm")
    Call<Map<String, Object>> confirmEmail(@Body Map<String, Object> body);

    @POST("api/me/phone")     // reauth
    Call<PendingCode> changePhone(@Header(REAUTH) String reauth, @Body Map<String, Object> body);

    @POST("api/me/phone/confirm")
    Call<Map<String, Object>> confirmPhone(@Body Map<String, Object> body);

    @DELETE("api/me/phone")   // reauth
    Call<Map<String, Object>> removePhone(@Header(REAUTH) String reauth);

    @GET("api/me/linked-accounts")
    Call<List<LinkedAccount>> linkedAccounts();

    @POST("api/me/linked-accounts/google")
    Call<List<LinkedAccount>> linkGoogle(@Body Map<String, Object> body);

    @POST("api/me/linked-accounts/{provider}")
    Call<List<LinkedAccount>> linkSimulated(@Path("provider") String provider, @Body Map<String, Object> body);

    @DELETE("api/me/linked-accounts/{provider}")   // reauth
    Call<List<LinkedAccount>> unlink(@Header(REAUTH) String reauth, @Path("provider") String provider);

    @POST("api/me/2fa/totp/setup")   // reauth
    Call<TotpSetup> totpSetup(@Header(REAUTH) String reauth);

    @POST("api/me/2fa/totp/enable")
    Call<RecoveryCodes> totpEnable(@Body Map<String, Object> body);

    @POST("api/me/2fa/sms/setup")    // reauth
    Call<PendingCode> smsSetup(@Header(REAUTH) String reauth);

    @POST("api/me/2fa/sms/enable")
    Call<RecoveryCodes> smsEnable(@Body Map<String, Object> body);

    @DELETE("api/me/2fa")            // reauth
    Call<Map<String, Object>> disableTwoFactor(@Header(REAUTH) String reauth);

    @POST("api/me/2fa/recovery-codes")   // reauth
    Call<RecoveryCodes> newRecoveryCodes(@Header(REAUTH) String reauth);

    @GET("api/me/sessions")
    Call<List<DeviceSession>> sessions();

    @DELETE("api/me/sessions/{id}")
    Call<Map<String, Object>> revokeSession(@Path("id") long id);

    @POST("api/me/sessions/logout-all")
    Call<Map<String, Object>> logoutAll(@Query("includeCurrent") boolean includeCurrent);

    @GET("api/me/login-history")
    Call<List<LoginRecord>> loginHistory(@Query("limit") int limit);

    // ===== 隱私 / Privacy =====

    @GET("api/me/privacy")
    Call<Privacy> privacy();

    @PUT("api/me/privacy")
    Call<Privacy> updatePrivacy(@Body Map<String, Object> changes);

    @GET("api/me/privacy-zones")
    Call<ZoneList> zones();

    @POST("api/me/privacy-zones")
    Call<ZoneList> addZone(@Body Map<String, Object> body);

    @DELETE("api/me/privacy-zones/{id}")
    Call<ZoneList> deleteZone(@Path("id") long id);

    @GET("api/me/blocks")
    Call<List<Blocked>> blocks();

    @POST("api/me/blocks")
    Call<List<Blocked>> block(@Body Map<String, Object> body);

    @DELETE("api/me/blocks/{userId}")
    Call<List<Blocked>> unblock(@Path("userId") long userId);

    // ===== 通知 / Notifications =====

    @GET("api/notifications")
    Call<NotificationPage> notifications(@Query("unreadOnly") boolean unreadOnly, @Query("page") int page,
                                         @Query("size") int size);

    @POST("api/notifications/{id}/read")
    Call<Map<String, Object>> markRead(@Path("id") long id);

    @POST("api/notifications/read-all")
    Call<Map<String, Object>> markAllRead();

    @GET("api/me/notification-settings")
    Call<NotificationSettings> notificationSettings();

    @PUT("api/me/notification-settings")
    Call<NotificationSettings> updateNotificationSettings(@Body Map<String, Object> changes);

    // ===== 偏好 / Preferences =====

    @GET("api/me/preferences")
    Call<Preferences> preferences();

    @PUT("api/me/preferences")
    Call<Preferences> updatePreferences(@Body Map<String, Object> changes);

    // ===== 資料、訂閱、帳號管理 / Data, subscription, account =====

    @Streaming
    @GET("api/me/export")    // reauth
    Call<ResponseBody> export(@Header(REAUTH) String reauth);

    @GET("api/plans")
    Call<List<Plan>> plans();

    @GET("api/me/subscription")
    Call<Subscription> subscription();

    @POST("api/me/subscription/checkout")
    Call<Subscription> checkout(@Body Map<String, Object> body);

    @POST("api/me/subscription/cancel")
    Call<Subscription> cancelSubscription();

    @POST("api/me/subscription/resume")
    Call<Subscription> resumeSubscription();

    @GET("api/me/payments")
    Call<List<Payment>> payments();

    @POST("api/me/deactivate")   // reauth
    Call<AccountStatus> deactivate(@Header(REAUTH) String reauth);

    @POST("api/me/delete")       // reauth
    Call<AccountStatus> deleteAccount(@Header(REAUTH) String reauth, @Body Map<String, Object> body);

    @GET("api/app/info")
    Call<Map<String, Object>> appInfo();

    @POST("api/feedback")
    Call<Map<String, Object>> feedback(@Body Map<String, Object> body);
}

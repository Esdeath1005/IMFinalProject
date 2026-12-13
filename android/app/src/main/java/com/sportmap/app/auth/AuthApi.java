package com.sportmap.app.auth;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

/**
 * 後端登入註冊 API（/api/auth/**），說明見 docs/AUTH_SETTINGS_API.md。
 * Backend sign-in API; see docs/AUTH_SETTINGS_API.md.
 *
 * 請求用 Map，只放要送的欄位 / Requests are Maps holding only the fields to send.
 */
public interface AuthApi {

    // {email, password, displayName, username?}
    @POST("api/auth/register")
    Call<AuthModels.RegisterResponse> register(@Body Map<String, Object> body);

    // {email, code, deviceName, platform}
    @POST("api/auth/verify")
    Call<AuthModels.LoginResponse> verify(@Body Map<String, Object> body);

    // {email, purpose: REGISTER | RESET_PASSWORD}
    @POST("api/auth/resend-code")
    Call<AuthModels.Message> resendCode(@Body Map<String, Object> body);

    // {account, password, deviceName, platform}
    @POST("api/auth/login")
    Call<AuthModels.LoginResponse> login(@Body Map<String, Object> body);

    // {challengeToken, code, deviceName, platform}
    @POST("api/auth/login/2fa")
    Call<AuthModels.LoginResponse> loginTwoFactor(@Body Map<String, Object> body);

    // {idToken, deviceName, platform}
    @POST("api/auth/google")
    Call<AuthModels.LoginResponse> google(@Body Map<String, Object> body);

    // {email}
    @POST("api/auth/forgot-password")
    Call<AuthModels.Message> forgotPassword(@Body Map<String, Object> body);

    // {email, code, newPassword}
    @POST("api/auth/reset-password")
    Call<AuthModels.Message> resetPassword(@Body Map<String, Object> body);

    @POST("api/auth/logout")
    Call<AuthModels.Message> logout();

    // {password} 或 {code}（驗證器）或 {googleIdToken}
    @POST("api/auth/reauth")
    Call<AuthModels.ReauthResponse> reauth(@Body Map<String, Object> body);
}

package com.sportmap.app.auth;

/**
 * 登入註冊 API 回傳的資料（欄位名稱要和後端 JSON 一樣）。
 * Response shapes of the sign-in API; field names must match the backend JSON.
 */
public final class AuthModels {

    private AuthModels() {
    }

    /** 登入後的基本資料 / Basic user data after sign-in */
    public static class UserSummary {
        public long id;
        public String email;
        public String username;
        public String displayName;
        public String avatarUrl;
        public boolean emailVerified;
        public boolean onboardingCompleted;
    }

    /**
     * 登入結果：twoFactorRequired=true 時要再輸入驗證碼；否則 token 有值。
     * Login result: when twoFactorRequired is true a code is needed next; otherwise token is set.
     */
    public static class LoginResponse {
        public Boolean twoFactorRequired;
        public String challengeToken;
        public String twoFactorMethod;
        public String maskedPhone;
        public String token;
        public Long expiresInSeconds;
        public Long sessionId;
        public UserSummary user;
        public Boolean newUser;
        public Boolean accountRestored;

        public boolean needsTwoFactor() {
            return Boolean.TRUE.equals(twoFactorRequired);
        }
    }

    public static class RegisterResponse {
        public String email;
        public String username;
        public long codeExpiresInSeconds;
        public long resendAfterSeconds;
    }

    public static class Message {
        public String message;
    }

    public static class ReauthResponse {
        public String reauthToken;
        public long expiresInSeconds;
    }
}

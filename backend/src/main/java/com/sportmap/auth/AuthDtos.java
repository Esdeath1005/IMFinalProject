package com.sportmap.auth;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 工作包 A 的請求與回應格式（JSON 欄位名稱＝下面的欄位名稱）。
 * Request and response shapes for work package A; JSON field names match the record components.
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    // ===== 註冊、驗證、登入 / Sign-up, verification, login =====

    public record RegisterRequest(
            @NotBlank(message = "請輸入 Email") @Email(message = "Email 格式不正確") @Size(max = 254) String email,
            @NotBlank(message = "請輸入密碼") String password,
            @NotBlank(message = "請輸入暱稱") @Size(max = 30, message = "暱稱最多 30 字") String displayName,
            String username) {
    }

    public record RegisterResponse(String email, String username, long codeExpiresInSeconds, long resendAfterSeconds) {
    }

    public record VerifyEmailRequest(
            @NotBlank @Email String email,
            @NotBlank(message = "請輸入驗證碼") String code,
            String deviceName,
            String platform) {
    }

    /** purpose：REGISTER 或 RESET_PASSWORD / purpose: REGISTER or RESET_PASSWORD */
    public record ResendCodeRequest(@NotBlank @Email String email, @NotBlank String purpose) {
    }

    /** account 可以填 Email 或 @使用者名稱 / account accepts an email or an @username */
    public record LoginRequest(
            @NotBlank(message = "請輸入 Email 或使用者名稱") String account,
            @NotBlank(message = "請輸入密碼") String password,
            String deviceName,
            String platform) {
    }

    /** code：驗證器 6 位數、簡訊 6 位數，或備用碼 xxxx-xxxx / An authenticator code, SMS code or recovery code */
    public record TwoFactorLoginRequest(
            @NotBlank String challengeToken,
            @NotBlank(message = "請輸入驗證碼") String code,
            String deviceName,
            String platform) {
    }

    public record GoogleLoginRequest(@NotBlank String idToken, String deviceName, String platform) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank(message = "請輸入驗證碼") String code,
            @NotBlank(message = "請輸入新密碼") String newPassword) {
    }

    /** 三選一：密碼、驗證器碼、Google ID Token / One of: password, authenticator code or Google ID token */
    public record ReauthRequest(String password, String code, String googleIdToken) {
    }

    public record ReauthResponse(String reauthToken, long expiresInSeconds) {
    }

    /** 登入後 App 需要的基本資料 / Basic user data the app needs after sign-in */
    public record UserSummary(long id, String email, String username, String displayName, String avatarUrl,
                              boolean emailVerified, boolean onboardingCompleted) {
        public static UserSummary of(User u) {
            return new UserSummary(u.getId(), u.getEmail(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl(),
                    u.isEmailVerified(), u.isOnboardingCompleted());
        }
    }

    /**
     * 登入結果。twoFactorRequired=true 時只有 challengeToken 等欄位，要再呼叫 /api/auth/login/2fa。
     * Login result. When twoFactorRequired is true only the challenge fields are set; call /api/auth/login/2fa next.
     * newUser=true（Google 第一次登入）→ App 進新手設定 / newUser=true after a first Google sign-in → onboarding.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LoginResponse(Boolean twoFactorRequired, String challengeToken, String twoFactorMethod,
                                String maskedPhone, String token, Long expiresInSeconds, Long sessionId,
                                UserSummary user, Boolean newUser, Boolean accountRestored) {

        public static LoginResponse challenge(String challengeToken, User.TwoFactorMethod method, String maskedPhone) {
            return new LoginResponse(true, challengeToken, method.name(), maskedPhone, null,
                    TokenService.CHALLENGE_TTL.toSeconds(), null, null, null, null);
        }

        public static LoginResponse success(String token, long expiresInSeconds, long sessionId, User user,
                                            boolean newUser, boolean restored) {
            return new LoginResponse(false, null, null, null, token, expiresInSeconds, sessionId,
                    UserSummary.of(user), newUser, restored);
        }
    }

    public record MessageResponse(String message) {
    }

    // ===== 帳號與安全（/api/me/...）/ Account and security =====

    public record ChangePasswordRequest(@NotBlank(message = "請輸入新密碼") String newPassword, Boolean logoutOtherDevices) {
    }

    public record ChangeEmailRequest(
            @NotBlank(message = "請輸入新 Email") @Email(message = "Email 格式不正確") @Size(max = 254) String newEmail) {
    }

    public record ChangePhoneRequest(@NotBlank(message = "請輸入手機號碼") String phone) {
    }

    public record CodeRequest(@NotBlank(message = "請輸入驗證碼") String code) {
    }

    public record PendingCodeResponse(String sentTo, long codeExpiresInSeconds, long resendAfterSeconds,
                                      boolean simulated) {
    }

    public record LinkedAccountView(String provider, boolean linked, String email, Instant linkedAt,
                                    boolean simulated) {
    }

    public record LinkGoogleRequest(@NotBlank String idToken) {
    }

    /** 模擬連結 Apple／Facebook 時可以填一個 Email 顯示用 / Optional email shown for a simulated link */
    public record LinkMockRequest(@Email String email) {
    }

    public record SecurityOverview(boolean hasPassword, String email, boolean emailVerified, String phone,
                                   boolean phoneVerified, String twoFactorMethod, int recoveryCodesLeft,
                                   long activeSessions) {
    }

    public record TotpSetupResponse(String secret, String otpauthUri) {
    }

    public record RecoveryCodesResponse(String twoFactorMethod, List<String> recoveryCodes) {
    }

    public record SessionView(long id, String deviceName, String platform, String ip, Instant createdAt,
                              Instant lastActiveAt, boolean current) {
    }

    public record LoginHistoryView(Instant at, String deviceName, String platform, String ip, String method,
                                   boolean success, String failureReason, boolean newDevice) {
    }

    /** 裝置資訊（從請求整理出來）/ Device info gathered from the request */
    public record DeviceInfo(String deviceName, String platform, String ip) {
    }
}

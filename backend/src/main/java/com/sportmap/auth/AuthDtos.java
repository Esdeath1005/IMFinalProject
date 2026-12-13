package com.sportmap.auth;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.NotBlank;

/**
 * 登入 API 收送的資料格式。App 端的欄位名稱要和這裡一樣。
 * Request and response shapes of the auth API. Field names in the app must match these.
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    // ===== 收到的 / Requests =====

    /** 註冊與登入都用 Email＋密碼 / Sign-up and sign-in both take email + password */
    public record Credentials(@NotBlank String email, @NotBlank String password) {
    }

    public record VerifyRequest(@NotBlank String email, @NotBlank String code) {
    }

    public record EmailRequest(@NotBlank String email) {
    }

    // ===== 回傳的 / Responses =====

    /** 會員的公開資料（不含密碼）/ A member's public data (never the password) */
    public record UserView(Long id, String email, String displayName, boolean emailVerified) {
        public static UserView of(User user) {
            return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.isEmailVerified());
        }
    }

    /**
     * 註冊或重寄驗證碼的結果。demoCode 只在示範模式（sportmap.auth.show-code=true）才有，
     * 因為還沒接寄信服務；正式上線要關掉。
     * Result of sign-up or resend. demoCode is only present in demo mode (sportmap.auth.show-code=true)
     * because no mail service is connected yet; turn it off for real use.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CodeSent(String email, int validMinutes, int resendAfterSeconds, String demoCode) {
    }

    /** 登入成功：之後每個請求都帶 Authorization: Bearer {token} / Signed in: send Authorization: Bearer {token} afterwards */
    public record SignedIn(String token, LocalDateTime expiresAt, UserView user) {
    }

    /**
     * 錯誤回應。error 是給程式判斷的代碼，message 是可以直接顯示給使用者的中文。
     * Error response. error is a code for the app to branch on; message is Chinese text to show the user.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AuthError(String error, String message, Integer attemptsLeft, LocalDateTime lockedUntil,
                            Long retryAfterSeconds) {
    }
}

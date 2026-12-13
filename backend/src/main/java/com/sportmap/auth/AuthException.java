package com.sportmap.auth;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;

/**
 * 登入流程的錯誤，由 AuthController 轉成 AuthError JSON。
 * An error in the auth flow; AuthController turns it into AuthError JSON.
 */
public class AuthException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Integer attemptsLeft;
    private final LocalDateTime lockedUntil;
    private final Long retryAfterSeconds;

    AuthException(HttpStatus status, String code, String message) {
        this(status, code, message, null, null, null);
    }

    AuthException(HttpStatus status, String code, String message, Integer attemptsLeft, LocalDateTime lockedUntil,
                  Long retryAfterSeconds) {
        super(message);
        this.status = status;
        this.code = code;
        this.attemptsLeft = attemptsLeft;
        this.lockedUntil = lockedUntil;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public HttpStatus getStatus() { return status; }

    AuthDtos.AuthError toBody() {
        return new AuthDtos.AuthError(code, getMessage(), attemptsLeft, lockedUntil, retryAfterSeconds);
    }
}

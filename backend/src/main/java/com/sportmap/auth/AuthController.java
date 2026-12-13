package com.sportmap.auth;

import java.time.LocalDateTime;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthDtos.CodeSent;
import com.sportmap.auth.AuthDtos.Credentials;
import com.sportmap.auth.AuthDtos.EmailRequest;
import com.sportmap.auth.AuthDtos.SignedIn;
import com.sportmap.auth.AuthDtos.VerifyRequest;

/**
 * 會員登入 API（工作包 A，功能 #1）。規則見 AuthService。
 * Sign-in API (work package A, feature #1). Rules: AuthService.
 *
 * POST /api/auth/register  {email, password}  → 201 寄出驗證碼 / code sent
 * POST /api/auth/resend    {email}            → 重寄驗證碼 / resend the code
 * POST /api/auth/verify    {email, code}      → 驗證成功並登入 {token, expiresAt, user} / verified and signed in
 * POST /api/auth/login     {email, password}  → {token, expiresAt, user}
 * POST /api/auth/logout    （帶 token）       → 204 這個 token 失效 / this token stops working
 *
 * 失敗時回 {error, message, attemptsLeft?, lockedUntil?, retryAfterSeconds?}，message 可以直接顯示。
 * Failures return {error, message, ...}; message can be shown to the user as is.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public CodeSent register(@Valid @RequestBody Credentials body) {
        return auth.register(body.email(), body.password(), LocalDateTime.now());
    }

    @PostMapping("/resend")
    public CodeSent resend(@Valid @RequestBody EmailRequest body) {
        return auth.resend(body.email(), LocalDateTime.now());
    }

    @PostMapping("/verify")
    public SignedIn verify(@Valid @RequestBody VerifyRequest body) {
        return auth.verify(body.email(), body.code(), LocalDateTime.now());
    }

    @PostMapping("/login")
    public SignedIn login(@Valid @RequestBody Credentials body) {
        return auth.login(body.email(), body.password(), LocalDateTime.now());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(TokenFilter.bearerToken(authorization));
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<AuthDtos.AuthError> handle(AuthException e) {
        return ResponseEntity.status(e.getStatus()).body(e.toBody());
    }
}

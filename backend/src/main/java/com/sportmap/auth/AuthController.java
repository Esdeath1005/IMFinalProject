package com.sportmap.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthDtos.DeviceInfo;
import com.sportmap.auth.AuthDtos.ForgotPasswordRequest;
import com.sportmap.auth.AuthDtos.GoogleLoginRequest;
import com.sportmap.auth.AuthDtos.LoginRequest;
import com.sportmap.auth.AuthDtos.LoginResponse;
import com.sportmap.auth.AuthDtos.MessageResponse;
import com.sportmap.auth.AuthDtos.ReauthRequest;
import com.sportmap.auth.AuthDtos.ReauthResponse;
import com.sportmap.auth.AuthDtos.RegisterRequest;
import com.sportmap.auth.AuthDtos.RegisterResponse;
import com.sportmap.auth.AuthDtos.ResendCodeRequest;
import com.sportmap.auth.AuthDtos.ResetPasswordRequest;
import com.sportmap.auth.AuthDtos.TwoFactorLoginRequest;
import com.sportmap.auth.AuthDtos.VerifyEmailRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * 登入註冊 API（工作包 A，功能 #1）。完整說明見 docs/AUTH_SETTINGS_API.md。
 * Sign-up and login API (work package A, feature #1). Full reference: docs/AUTH_SETTINGS_API.md.
 *
 * POST /api/auth/register         註冊並寄 Email 驗證碼 / Register and email a code
 * POST /api/auth/verify           輸入驗證碼完成註冊（回傳 token）/ Verify the code; returns a token
 * POST /api/auth/resend-code      重寄驗證碼 / Resend a code
 * POST /api/auth/login            Email 或 @ID＋密碼登入 / Log in with email or @username and password
 * POST /api/auth/login/2fa        兩步驟驗證第二步 / Second step of 2FA
 * POST /api/auth/google           Google 登入 / Google sign-in
 * POST /api/auth/forgot-password  寄重設密碼驗證碼 / Email a reset code
 * POST /api/auth/reset-password   用驗證碼設新密碼 / Set a new password with the code
 * POST /api/auth/logout           登出這台裝置（要登入）/ Sign out this device (signed in)
 * POST /api/auth/reauth           敏感操作前確認身分（要登入）/ Confirm identity before a sensitive action (signed in)
 * POST /api/auth/cancel-deletion  取消刪除帳號並登入（等同 login）/ Cancel a pending deletion and sign in (same as login)
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req.email(), req.password(), req.displayName(), req.username());
    }

    @PostMapping("/verify")
    public LoginResponse verify(@Valid @RequestBody VerifyEmailRequest req, HttpServletRequest http) {
        return auth.verifyEmail(req.email(), req.code(), device(http, req.deviceName(), req.platform()));
    }

    @PostMapping("/resend-code")
    public MessageResponse resend(@Valid @RequestBody ResendCodeRequest req) {
        auth.resendCode(req.email(), req.purpose());
        return new MessageResponse("如果這個 Email 有註冊，驗證碼已寄出");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return auth.login(req.account(), req.password(), device(http, req.deviceName(), req.platform()));
    }

    /**
     * 取消刪除帳號：冷靜期內用原帳密登入本來就會自動取消，這支只是讓 App 的意圖更清楚（規格第 4 節）。
     * Cancels a pending deletion. Logging in during the grace period already cancels it; this endpoint just makes
     * the app's intent explicit (spec section 4).
     */
    @PostMapping("/cancel-deletion")
    public LoginResponse cancelDeletion(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return auth.login(req.account(), req.password(), device(http, req.deviceName(), req.platform()));
    }

    @PostMapping("/login/2fa")
    public LoginResponse loginTwoFactor(@Valid @RequestBody TwoFactorLoginRequest req, HttpServletRequest http) {
        return auth.verifyTwoFactor(req.challengeToken(), req.code(), device(http, req.deviceName(), req.platform()));
    }

    @PostMapping("/google")
    public LoginResponse google(@Valid @RequestBody GoogleLoginRequest req, HttpServletRequest http) {
        return auth.loginWithGoogle(req.idToken(), device(http, req.deviceName(), req.platform()));
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgot(@Valid @RequestBody ForgotPasswordRequest req) {
        auth.forgotPassword(req.email());
        return new MessageResponse("如果這個 Email 有註冊，重設密碼的驗證碼已寄出");
    }

    @PostMapping("/reset-password")
    public MessageResponse reset(@Valid @RequestBody ResetPasswordRequest req) {
        auth.resetPassword(req.email(), req.code(), req.newPassword());
        return new MessageResponse("密碼已更新，請用新密碼登入");
    }

    @PostMapping("/logout")
    public MessageResponse logout(@AuthenticationPrincipal AuthPrincipal me) {
        auth.logout(me);
        return new MessageResponse("已登出");
    }

    @PostMapping("/reauth")
    public ReauthResponse reauth(@AuthenticationPrincipal AuthPrincipal me, @RequestBody ReauthRequest req) {
        return auth.reauthenticate(me, req.password(), req.code(), req.googleIdToken());
    }

    /**
     * 整理裝置資訊：App 沒傳裝置名稱就用 User-Agent。
     * Builds device info; falls back to the User-Agent when the app sends no device name.
     */
    static DeviceInfo device(HttpServletRequest http, String deviceName, String platform) {
        String name = deviceName;
        if (name == null || name.isBlank()) {
            String agent = http.getHeader("User-Agent");
            name = agent == null || agent.isBlank() ? "未知裝置" : agent;
        }
        name = name.trim();
        if (name.length() > 60) {
            name = name.substring(0, 60);
        }
        String plat = platform == null || platform.isBlank() ? "unknown" : platform.trim();
        if (plat.length() > 20) {
            plat = plat.substring(0, 20);
        }
        return new DeviceInfo(name, plat, http.getRemoteAddr());
    }
}

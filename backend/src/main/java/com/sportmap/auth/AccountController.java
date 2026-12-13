package com.sportmap.auth;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthDtos.ChangeEmailRequest;
import com.sportmap.auth.AuthDtos.ChangePasswordRequest;
import com.sportmap.auth.AuthDtos.ChangePhoneRequest;
import com.sportmap.auth.AuthDtos.CodeRequest;
import com.sportmap.auth.AuthDtos.LinkGoogleRequest;
import com.sportmap.auth.AuthDtos.LinkMockRequest;
import com.sportmap.auth.AuthDtos.LinkedAccountView;
import com.sportmap.auth.AuthDtos.LoginHistoryView;
import com.sportmap.auth.AuthDtos.MessageResponse;
import com.sportmap.auth.AuthDtos.PendingCodeResponse;
import com.sportmap.auth.AuthDtos.RecoveryCodesResponse;
import com.sportmap.auth.AuthDtos.SecurityOverview;
import com.sportmap.auth.AuthDtos.SessionView;
import com.sportmap.auth.AuthDtos.TotpSetupResponse;
import com.sportmap.common.ApiException;

import jakarta.validation.Valid;

/**
 * 設定 → 帳號與登入、安全性（全部要登入）。標「🔒」的要先 POST /api/auth/reauth，再帶 X-Reauth-Token 標頭。
 * Settings → account and security (all signed in). Endpoints marked 🔒 need the X-Reauth-Token header.
 *
 * GET    /api/me/security                         安全性總覽 / Security overview
 * PUT    /api/me/password                      🔒 修改（或第一次設定）密碼 / Change or set the password
 * POST   /api/me/email                         🔒 改 Email：寄驗證碼到新信箱 / Change email: send code
 * POST   /api/me/email/confirm                    改 Email：輸入驗證碼 / Change email: confirm code
 * POST   /api/me/phone                         🔒 改手機：寄模擬簡訊 / Change phone: simulated SMS
 * POST   /api/me/phone/confirm                    改手機：輸入驗證碼 / Change phone: confirm code
 * DELETE /api/me/phone                         🔒 移除手機 / Remove phone
 * GET    /api/me/linked-accounts                  已連結的登入方式 / Linked sign-ins
 * POST   /api/me/linked-accounts/google           連結 Google / Link Google
 * POST   /api/me/linked-accounts/{apple|facebook} 模擬連結 / Simulated link
 * DELETE /api/me/linked-accounts/{provider}    🔒 解除連結 / Unlink
 * POST   /api/me/2fa/totp/setup                🔒 驗證器 App：產生 QR Code / Authenticator: create QR
 * POST   /api/me/2fa/totp/enable                  驗證器 App：輸入碼開啟 / Authenticator: confirm and enable
 * POST   /api/me/2fa/sms/setup                 🔒 簡訊：寄驗證碼 / SMS: send code
 * POST   /api/me/2fa/sms/enable                   簡訊：輸入碼開啟 / SMS: confirm and enable
 * DELETE /api/me/2fa                           🔒 關閉兩步驟驗證 / Turn off 2FA
 * POST   /api/me/2fa/recovery-codes            🔒 重新產生備用碼 / New recovery codes
 * GET    /api/me/sessions                         登入中的裝置 / Signed-in devices
 * DELETE /api/me/sessions/{id}                    遠端登出一台 / Sign out one device
 * POST   /api/me/sessions/logout-all              登出所有裝置 / Sign out every device
 * GET    /api/me/login-history?limit=20           登入紀錄 / Login history
 */
@RestController
@RequestMapping("/api/me")
public class AccountController {

    private final AccountSecurityService security;
    private final TokenService tokens;

    public AccountController(AccountSecurityService security, TokenService tokens) {
        this.security = security;
        this.tokens = tokens;
    }

    @GetMapping("/security")
    public SecurityOverview overview(@AuthenticationPrincipal AuthPrincipal me) {
        return security.overview(me);
    }

    @PutMapping("/password")
    public Map<String, Object> changePassword(@AuthenticationPrincipal AuthPrincipal me,
                                              @RequestHeader(value = "X-Reauth-Token", required = false) String reauth,
                                              @Valid @RequestBody ChangePasswordRequest req) {
        tokens.requireReauth(me, reauth);
        int loggedOut = security.changePassword(me, req.newPassword(), req.logoutOtherDevices());
        return Map.of("message", "密碼已更新", "loggedOutDevices", loggedOut);
    }

    // ===== Email／手機 / Email and phone =====

    @PostMapping("/email")
    public PendingCodeResponse changeEmail(@AuthenticationPrincipal AuthPrincipal me,
                                           @RequestHeader(value = "X-Reauth-Token", required = false) String reauth,
                                           @Valid @RequestBody ChangeEmailRequest req) {
        tokens.requireReauth(me, reauth);
        return security.requestEmailChange(me, req.newEmail());
    }

    @PostMapping("/email/confirm")
    public AuthDtos.UserSummary confirmEmail(@AuthenticationPrincipal AuthPrincipal me,
                                             @Valid @RequestBody CodeRequest req) {
        return AuthDtos.UserSummary.of(security.confirmEmailChange(me, req.code()));
    }

    @PostMapping("/phone")
    public PendingCodeResponse changePhone(@AuthenticationPrincipal AuthPrincipal me,
                                           @RequestHeader(value = "X-Reauth-Token", required = false) String reauth,
                                           @Valid @RequestBody ChangePhoneRequest req) {
        tokens.requireReauth(me, reauth);
        return security.requestPhoneChange(me, req.phone());
    }

    @PostMapping("/phone/confirm")
    public Map<String, Object> confirmPhone(@AuthenticationPrincipal AuthPrincipal me,
                                            @Valid @RequestBody CodeRequest req) {
        User u = security.confirmPhoneChange(me, req.code());
        return Map.of("phone", u.getPhone(), "phoneVerified", true);
    }

    @DeleteMapping("/phone")
    public MessageResponse removePhone(@AuthenticationPrincipal AuthPrincipal me,
                                       @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        security.removePhone(me);
        return new MessageResponse("已移除手機號碼");
    }

    // ===== 第三方登入 / Linked sign-ins =====

    @GetMapping("/linked-accounts")
    public List<LinkedAccountView> linked(@AuthenticationPrincipal AuthPrincipal me) {
        return security.linkedAccounts(me);
    }

    @PostMapping("/linked-accounts/google")
    public List<LinkedAccountView> linkGoogle(@AuthenticationPrincipal AuthPrincipal me,
                                              @Valid @RequestBody LinkGoogleRequest req) {
        security.linkGoogle(me, req.idToken());
        return security.linkedAccounts(me);
    }

    @PostMapping("/linked-accounts/{provider}")
    public List<LinkedAccountView> linkMock(@AuthenticationPrincipal AuthPrincipal me, @PathVariable String provider,
                                            @Valid @RequestBody(required = false) LinkMockRequest req) {
        security.linkSimulated(me, provider(provider), req == null ? null : req.email());
        return security.linkedAccounts(me);
    }

    @DeleteMapping("/linked-accounts/{provider}")
    public List<LinkedAccountView> unlink(@AuthenticationPrincipal AuthPrincipal me, @PathVariable String provider,
                                          @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        security.unlink(me, provider(provider));
        return security.linkedAccounts(me);
    }

    private static LinkedAccount.Provider provider(String value) {
        try {
            return LinkedAccount.Provider.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound("PROVIDER_UNKNOWN", "只支援 google、apple、facebook");
        }
    }

    // ===== 兩步驟驗證 / Two-step verification =====

    @PostMapping("/2fa/totp/setup")
    public TotpSetupResponse totpSetup(@AuthenticationPrincipal AuthPrincipal me,
                                       @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        return security.startTotpSetup(me);
    }

    @PostMapping("/2fa/totp/enable")
    public RecoveryCodesResponse totpEnable(@AuthenticationPrincipal AuthPrincipal me,
                                            @Valid @RequestBody CodeRequest req) {
        return security.enableTotp(me, req.code());
    }

    @PostMapping("/2fa/sms/setup")
    public PendingCodeResponse smsSetup(@AuthenticationPrincipal AuthPrincipal me,
                                        @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        return security.startSmsSetup(me);
    }

    @PostMapping("/2fa/sms/enable")
    public RecoveryCodesResponse smsEnable(@AuthenticationPrincipal AuthPrincipal me,
                                           @Valid @RequestBody CodeRequest req) {
        return security.enableSms(me, req.code());
    }

    @DeleteMapping("/2fa")
    public MessageResponse disable2fa(@AuthenticationPrincipal AuthPrincipal me,
                                      @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        security.disableTwoFactor(me);
        return new MessageResponse("已關閉兩步驟驗證");
    }

    @PostMapping("/2fa/recovery-codes")
    public RecoveryCodesResponse recoveryCodes(@AuthenticationPrincipal AuthPrincipal me,
                                               @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        return security.regenerateRecoveryCodes(me);
    }

    // ===== 登入裝置、紀錄 / Devices and history =====

    @GetMapping("/sessions")
    public List<SessionView> sessions(@AuthenticationPrincipal AuthPrincipal me) {
        return security.sessions(me);
    }

    @DeleteMapping("/sessions/{id}")
    public MessageResponse revoke(@AuthenticationPrincipal AuthPrincipal me, @PathVariable long id) {
        security.revokeSession(me, id);
        return new MessageResponse("已登出該裝置");
    }

    /** includeCurrent=true（預設）連這台也登出，App 收到後回歡迎頁 / Default also signs out this device */
    /** 規格第 4 節的路徑：登出所有裝置（含自己），204 / The spec's path: sign out every device including this one */
    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutEverywhere(@AuthenticationPrincipal AuthPrincipal me) {
        security.logoutAll(me, true);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sessions/logout-all")
    public Map<String, Object> logoutAll(@AuthenticationPrincipal AuthPrincipal me,
                                         @RequestParam(defaultValue = "true") boolean includeCurrent) {
        int count = security.logoutAll(me, includeCurrent);
        return Map.of("message", "已登出 " + count + " 台裝置", "loggedOutDevices", count);
    }

    @GetMapping("/login-history")
    public List<LoginHistoryView> history(@AuthenticationPrincipal AuthPrincipal me,
                                          @RequestParam(defaultValue = "20") int limit) {
        return security.loginHistory(me, limit);
    }
}

package com.sportmap.auth;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.AuthDtos.LinkedAccountView;
import com.sportmap.auth.AuthDtos.LoginHistoryView;
import com.sportmap.auth.AuthDtos.PendingCodeResponse;
import com.sportmap.auth.AuthDtos.RecoveryCodesResponse;
import com.sportmap.auth.AuthDtos.SecurityOverview;
import com.sportmap.auth.AuthDtos.SessionView;
import com.sportmap.auth.AuthDtos.TotpSetupResponse;
import com.sportmap.common.ApiException;
import com.sportmap.profile.NotificationService;
import com.sportmap.profile.NotificationType;

/**
 * 設定 → 帳號與登入、安全性：改密碼、改 Email／手機（要重新驗證）、第三方連結、兩步驟驗證、登入裝置、登入紀錄。
 * Settings → account and security: password, email and phone changes (re-verified), linked sign-ins,
 * two-step verification, signed-in devices and login history.
 *
 * 呼叫這裡的敏感方法前，Controller 會先用 TokenService.requireReauth 檢查 X-Reauth-Token。
 * Controllers check X-Reauth-Token with TokenService.requireReauth before calling the sensitive methods here.
 */
@Service
public class AccountSecurityService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(ZoneId.of("Asia/Taipei"));

    private final AuthService auth;
    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final LoginHistoryRepository history;
    private final LinkedAccountRepository linkedAccounts;
    private final VerificationCodeService codes;
    private final MailService mail;
    private final TotpService totp;
    private final GoogleTokenVerifier google;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notifications;

    public AccountSecurityService(AuthService auth, UserRepository users, UserSessionRepository sessions,
                                  LoginHistoryRepository history, LinkedAccountRepository linkedAccounts,
                                  VerificationCodeService codes, MailService mail, TotpService totp,
                                  GoogleTokenVerifier google, PasswordEncoder passwordEncoder,
                                  NotificationService notifications) {
        this.auth = auth;
        this.users = users;
        this.sessions = sessions;
        this.history = history;
        this.linkedAccounts = linkedAccounts;
        this.codes = codes;
        this.mail = mail;
        this.totp = totp;
        this.google = google;
        this.passwordEncoder = passwordEncoder;
        this.notifications = notifications;
    }

    // ===== 總覽 / Overview =====

    @Transactional(readOnly = true)
    public SecurityOverview overview(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        return new SecurityOverview(u.hasPassword(), u.getEmail(), u.isEmailVerified(), u.getPhone(),
                u.isPhoneVerified(), u.getTwoFactorMethod().name(), AuthService.countRecoveryCodes(u),
                sessions.countByUserIdAndRevokedAtIsNull(u.getId()));
    }

    // ===== 密碼 / Password =====

    /**
     * 修改密碼（用 Google 註冊、還沒有密碼的人也用這個設定密碼）。預設登出其他裝置。
     * Change the password (Google-only users set their first password here). Signs out other devices by default.
     */
    @Transactional
    public int changePassword(AuthPrincipal me, String newPassword, Boolean logoutOtherDevices) {
        AuthService.checkPasswordPolicy(newPassword);
        User u = auth.requireUser(me.userId());
        if (u.hasPassword() && passwordEncoder.matches(newPassword, u.getPasswordHash())) {
            throw ApiException.badRequest("PASSWORD_SAME", "新密碼不能和目前的密碼一樣");
        }
        boolean hadPassword = u.hasPassword();
        u.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(u);
        int loggedOut = 0;
        if (logoutOtherDevices == null || logoutOtherDevices) {
            loggedOut = auth.revokeAllSessions(u.getId(), me.sessionId(), "PASSWORD_CHANGED");
        }
        notifications.notify(u.getId(), NotificationType.SECURITY, hadPassword ? "密碼已修改" : "已設定密碼",
                "你的密碼已在 " + TIME.format(Instant.now()) + " 變更。如果不是你本人，請立刻用「忘記密碼」重設。", null);
        return loggedOut;
    }

    // ===== Email =====

    /** 第一步：寄驗證碼到新 Email / Step 1: send a code to the new address */
    @Transactional
    public PendingCodeResponse requestEmailChange(AuthPrincipal me, String rawEmail) {
        String email = AuthService.normalizeEmail(rawEmail);
        User u = auth.requireUser(me.userId());
        if (email.equals(u.getEmail())) {
            throw ApiException.badRequest("EMAIL_SAME", "這就是你目前的 Email");
        }
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "這個 Email 已經被其他帳號使用");
        }
        u.setPendingEmail(email);
        users.save(u);
        String code = codes.issue(VerificationCode.Purpose.CHANGE_EMAIL, email, u.getId());
        mail.sendEmail(email, "運動地圖 Email 變更驗證碼：" + code,
                "你正在把運動地圖帳號 @" + u.getUsername() + " 的 Email 改成這個信箱。驗證碼 " + code + "，10 分鐘內有效。");
        return new PendingCodeResponse(email, VerificationCodeService.VALID_FOR.toSeconds(),
                VerificationCodeService.RESEND_AFTER.toSeconds(), false);
    }

    /** 第二步：輸入驗證碼，換成新 Email，並通知舊信箱 / Step 2: confirm the code, switch, and tell the old address */
    @Transactional
    public User confirmEmailChange(AuthPrincipal me, String code) {
        User u = auth.requireUser(me.userId());
        String pending = u.getPendingEmail();
        if (pending == null) {
            throw ApiException.badRequest("NO_PENDING_CHANGE", "沒有進行中的 Email 變更");
        }
        if (users.findByEmail(pending).filter(o -> !o.getId().equals(u.getId())).isPresent()) {
            throw ApiException.conflict("EMAIL_TAKEN", "這個 Email 已經被其他帳號使用");
        }
        codes.verify(VerificationCode.Purpose.CHANGE_EMAIL, pending, code);
        String old = u.getEmail();
        u.setEmail(pending);
        u.setEmailVerified(true);
        u.setPendingEmail(null);
        users.save(u);
        try {
            mail.sendEmail(old, "你的運動地圖 Email 已變更",
                    "帳號 @" + u.getUsername() + " 的 Email 已在 " + TIME.format(Instant.now()) + " 改成 " + maskEmail(pending)
                            + "。如果不是你本人操作，請立刻回覆客服。");
        } catch (ApiException ignored) {
            // 通知舊信箱失敗不影響變更 / Failing to notify the old address does not undo the change
        }
        notifications.notify(u.getId(), NotificationType.SECURITY, "Email 已變更", "登入 Email 已改成 " + pending + "。", null);
        return u;
    }

    // ===== 手機（簡訊為模擬）/ Phone (SMS simulated) =====

    @Transactional
    public PendingCodeResponse requestPhoneChange(AuthPrincipal me, String rawPhone) {
        String phone = normalizePhone(rawPhone);
        User u = auth.requireUser(me.userId());
        if (phone.equals(u.getPhone()) && u.isPhoneVerified()) {
            throw ApiException.badRequest("PHONE_SAME", "這就是你目前的手機號碼");
        }
        u.setPendingPhone(phone);
        users.save(u);
        String code = codes.issue(VerificationCode.Purpose.CHANGE_PHONE, phone, u.getId());
        mail.sendSms(phone, "【運動地圖】手機驗證碼 " + code + "，10 分鐘內有效，請勿告訴他人。");
        return new PendingCodeResponse(AuthService.maskPhone(phone), VerificationCodeService.VALID_FOR.toSeconds(),
                VerificationCodeService.RESEND_AFTER.toSeconds(), true);
    }

    @Transactional
    public User confirmPhoneChange(AuthPrincipal me, String code) {
        User u = auth.requireUser(me.userId());
        String pending = u.getPendingPhone();
        if (pending == null) {
            throw ApiException.badRequest("NO_PENDING_CHANGE", "沒有進行中的手機變更");
        }
        codes.verify(VerificationCode.Purpose.CHANGE_PHONE, pending, code);
        u.setPhone(pending);
        u.setPhoneVerified(true);
        u.setPendingPhone(null);
        users.save(u);
        notifications.notify(u.getId(), NotificationType.SECURITY, "手機號碼已變更",
                "手機號碼已改成 " + AuthService.maskPhone(pending) + "。", null);
        return u;
    }

    @Transactional
    public void removePhone(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        if (u.getTwoFactorMethod() == User.TwoFactorMethod.SMS) {
            throw ApiException.conflict("PHONE_USED_BY_2FA", "手機正在用於簡訊兩步驟驗證，請先關閉兩步驟驗證");
        }
        u.setPhone(null);
        u.setPhoneVerified(false);
        u.setPendingPhone(null);
        users.save(u);
    }

    /** 台灣手機：0912345678、0912-345-678、+886912345678 都接受，統一存 09xxxxxxxx */
    public static String normalizePhone(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[\\s\\-()]", "");
        if (digits.startsWith("+886")) {
            digits = "0" + digits.substring(4);
        } else if (digits.startsWith("886")) {
            digits = "0" + digits.substring(3);
        }
        if (!digits.matches("09\\d{8}")) {
            throw ApiException.badRequest("PHONE_INVALID", "請輸入台灣手機號碼，例如 0912345678");
        }
        return digits;
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    // ===== 第三方登入連結 / Linked sign-ins =====

    @Transactional(readOnly = true)
    public List<LinkedAccountView> linkedAccounts(AuthPrincipal me) {
        List<LinkedAccount> mine = linkedAccounts.findByUserId(me.userId());
        List<LinkedAccountView> result = new ArrayList<>();
        for (LinkedAccount.Provider p : LinkedAccount.Provider.values()) {
            Optional<LinkedAccount> link = mine.stream().filter(l -> l.getProvider() == p).findFirst();
            result.add(link.map(l -> new LinkedAccountView(p.name(), true, l.getEmail(), l.getLinkedAt(), l.isSimulated()))
                    .orElseGet(() -> new LinkedAccountView(p.name(), false, null, null, p != LinkedAccount.Provider.GOOGLE)));
        }
        return result;
    }

    @Transactional
    public void linkGoogle(AuthPrincipal me, String idToken) {
        GoogleTokenVerifier.GoogleIdentity identity = google.verify(idToken);
        if (linkedAccounts.findByUserIdAndProvider(me.userId(), LinkedAccount.Provider.GOOGLE).isPresent()) {
            throw ApiException.conflict("ALREADY_LINKED", "已經連結過 Google 帳號，請先解除連結");
        }
        Optional<LinkedAccount> other = linkedAccounts.findByProviderAndProviderUserId(
                LinkedAccount.Provider.GOOGLE, identity.subject());
        if (other.isPresent()) {
            throw ApiException.conflict("PROVIDER_IN_USE", "這個 Google 帳號已經連結到別的運動地圖帳號");
        }
        linkedAccounts.save(new LinkedAccount(me.userId(), LinkedAccount.Provider.GOOGLE, identity.subject(),
                identity.email(), false));
        notifications.notify(me.userId(), NotificationType.SECURITY, "已連結 Google 帳號",
                "之後可以用 Google 帳號 " + identity.email() + " 登入。", null);
    }

    /** Apple、Facebook 模擬連結（不呼叫對方平台）/ Simulated Apple or Facebook link; nothing is called */
    @Transactional
    public void linkSimulated(AuthPrincipal me, LinkedAccount.Provider provider, String email) {
        if (provider == LinkedAccount.Provider.GOOGLE) {
            throw ApiException.badRequest("USE_GOOGLE_ENDPOINT", "Google 請用 POST /api/me/linked-accounts/google");
        }
        if (linkedAccounts.findByUserIdAndProvider(me.userId(), provider).isPresent()) {
            throw ApiException.conflict("ALREADY_LINKED", "已經連結過了");
        }
        User u = auth.requireUser(me.userId());
        String shown = email == null || email.isBlank() ? u.getEmail() : AuthService.normalizeEmail(email);
        linkedAccounts.save(new LinkedAccount(u.getId(), provider,
                "mock-" + provider.name().toLowerCase() + "-" + u.getId(), shown, true));
    }

    @Transactional
    public void unlink(AuthPrincipal me, LinkedAccount.Provider provider) {
        User u = auth.requireUser(me.userId());
        LinkedAccount link = linkedAccounts.findByUserIdAndProvider(u.getId(), provider)
                .orElseThrow(() -> ApiException.notFound("NOT_LINKED", "沒有連結這個帳號"));
        if (provider == LinkedAccount.Provider.GOOGLE && !u.hasPassword()) {
            throw ApiException.conflict("LAST_LOGIN_METHOD", "解除後就沒辦法登入了，請先在「修改密碼」設定一組密碼");
        }
        linkedAccounts.delete(link);
        notifications.notify(u.getId(), NotificationType.SECURITY, "已解除連結",
                "已解除 " + provider.name() + " 帳號連結。", null);
    }

    // ===== 兩步驟驗證 / Two-step verification =====

    /** 驗證器 App 第一步：產生密鑰與 QR Code 網址 / Authenticator step 1: create a secret and its QR URI */
    @Transactional
    public TotpSetupResponse startTotpSetup(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        String secret = totp.newSecret();
        u.setPendingTotpSecret(secret);
        users.save(u);
        return new TotpSetupResponse(secret, totp.otpauthUri(u.getEmail(), secret));
    }

    /** 驗證器 App 第二步：輸入 App 顯示的 6 位數，開啟並回傳備用碼 / Step 2: confirm a code, enable, return recovery codes */
    @Transactional
    public RecoveryCodesResponse enableTotp(AuthPrincipal me, String code) {
        User u = auth.requireUser(me.userId());
        if (u.getPendingTotpSecret() == null) {
            throw ApiException.badRequest("NO_PENDING_SETUP", "請先產生 QR Code");
        }
        if (!totp.verify(u.getPendingTotpSecret(), code)) {
            throw ApiException.badRequest("CODE_INVALID", "驗證碼不正確，請確認手機時間是否正確");
        }
        u.setTotpSecret(u.getPendingTotpSecret());
        u.setPendingTotpSecret(null);
        u.setTwoFactorMethod(User.TwoFactorMethod.TOTP);
        List<String> recovery = auth.newRecoveryCodes(u);
        users.save(u);
        notifications.notify(u.getId(), NotificationType.SECURITY, "已開啟兩步驟驗證",
                "之後登入要輸入驗證器 App 的 6 位數驗證碼。請把備用碼存在安全的地方。", null);
        return new RecoveryCodesResponse(u.getTwoFactorMethod().name(), recovery);
    }

    /** 簡訊第一步：寄驗證碼到已驗證的手機（模擬）/ SMS step 1: text a code to the verified phone (simulated) */
    @Transactional
    public PendingCodeResponse startSmsSetup(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        if (u.getPhone() == null || !u.isPhoneVerified()) {
            throw ApiException.badRequest("PHONE_REQUIRED", "請先在「帳號與登入」驗證手機號碼");
        }
        String code = codes.issue(VerificationCode.Purpose.ENABLE_SMS_2FA, u.getPhone(), u.getId());
        mail.sendSms(u.getPhone(), "【運動地圖】開啟兩步驟驗證的驗證碼 " + code + "，10 分鐘內有效。");
        return new PendingCodeResponse(AuthService.maskPhone(u.getPhone()), VerificationCodeService.VALID_FOR.toSeconds(),
                VerificationCodeService.RESEND_AFTER.toSeconds(), true);
    }

    @Transactional
    public RecoveryCodesResponse enableSms(AuthPrincipal me, String code) {
        User u = auth.requireUser(me.userId());
        if (u.getPhone() == null || !u.isPhoneVerified()) {
            throw ApiException.badRequest("PHONE_REQUIRED", "請先在「帳號與登入」驗證手機號碼");
        }
        codes.verify(VerificationCode.Purpose.ENABLE_SMS_2FA, u.getPhone(), code);
        u.setTwoFactorMethod(User.TwoFactorMethod.SMS);
        u.setTotpSecret(null);
        List<String> recovery = auth.newRecoveryCodes(u);
        users.save(u);
        notifications.notify(u.getId(), NotificationType.SECURITY, "已開啟兩步驟驗證",
                "之後登入要輸入寄到手機 " + AuthService.maskPhone(u.getPhone()) + " 的驗證碼。", null);
        return new RecoveryCodesResponse(u.getTwoFactorMethod().name(), recovery);
    }

    @Transactional
    public void disableTwoFactor(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        if (u.getTwoFactorMethod() == User.TwoFactorMethod.NONE) {
            return;
        }
        u.setTwoFactorMethod(User.TwoFactorMethod.NONE);
        u.setTotpSecret(null);
        u.setPendingTotpSecret(null);
        u.setRecoveryCodeHashes(null);
        users.save(u);
        notifications.notify(u.getId(), NotificationType.SECURITY, "已關閉兩步驟驗證",
                "你的帳號現在只需要密碼就能登入。建議保持開啟以保護帳號。", null);
    }

    @Transactional
    public RecoveryCodesResponse regenerateRecoveryCodes(AuthPrincipal me) {
        User u = auth.requireUser(me.userId());
        if (u.getTwoFactorMethod() == User.TwoFactorMethod.NONE) {
            throw ApiException.badRequest("TWO_FACTOR_OFF", "請先開啟兩步驟驗證");
        }
        List<String> recovery = auth.newRecoveryCodes(u);
        users.save(u);
        return new RecoveryCodesResponse(u.getTwoFactorMethod().name(), recovery);
    }

    // ===== 登入裝置與紀錄 / Devices and history =====

    @Transactional(readOnly = true)
    public List<SessionView> sessions(AuthPrincipal me) {
        return sessions.findByUserIdAndRevokedAtIsNullOrderByLastActiveAtDesc(me.userId()).stream()
                .map(s -> new SessionView(s.getId(), s.getDeviceName(), s.getPlatform(), s.getIp(), s.getCreatedAt(),
                        s.getLastActiveAt(), s.getId() == me.sessionId()))
                .toList();
    }

    /** 遠端登出一台裝置 / Remotely sign out one device */
    @Transactional
    public void revokeSession(AuthPrincipal me, long sessionId) {
        UserSession s = sessions.findById(sessionId)
                .filter(x -> x.getUserId() == me.userId() && x.isActive())
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "找不到這台裝置，可能已經登出"));
        s.revoke(sessionId == me.sessionId() ? "LOGOUT" : "REMOTE_LOGOUT");
        sessions.save(s);
    }

    /** 登出所有裝置（includeCurrent=false 時保留這台）/ Sign out all devices, optionally keeping this one */
    @Transactional
    public int logoutAll(AuthPrincipal me, boolean includeCurrent) {
        return auth.revokeAllSessions(me.userId(), includeCurrent ? null : me.sessionId(), "LOGOUT_ALL");
    }

    @Transactional(readOnly = true)
    public List<LoginHistoryView> loginHistory(AuthPrincipal me, int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        return history.findByUserIdOrderByCreatedAtDescIdDesc(me.userId(), PageRequest.of(0, size)).stream()
                .map(h -> new LoginHistoryView(h.getCreatedAt(), h.getDeviceName(), h.getPlatform(), h.getIp(),
                        h.getMethod(), h.isSuccess(), h.getFailureReason(), h.isNewDevice()))
                .toList();
    }
}

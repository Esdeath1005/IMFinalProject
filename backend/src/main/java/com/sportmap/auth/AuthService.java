package com.sportmap.auth;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.AuthDtos.DeviceInfo;
import com.sportmap.auth.AuthDtos.LoginResponse;
import com.sportmap.auth.AuthDtos.ReauthResponse;
import com.sportmap.auth.AuthDtos.RegisterResponse;
import com.sportmap.common.ApiException;
import com.sportmap.profile.NotificationService;
import com.sportmap.profile.NotificationType;

/**
 * 註冊、Email 驗證、登入（含兩步驟、Google）、忘記密碼、登出、敏感操作前的重新驗證。
 * Sign-up, email verification, login (with 2FA and Google), password reset, logout and re-authentication.
 */
@Service
public class AuthService {

    // 連續輸錯 5 次鎖 15 分鐘 / Lock for 15 minutes after 5 wrong passwords in a row
    public static final int MAX_FAILED_LOGINS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(ZoneId.of("Asia/Taipei"));

    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final LoginHistoryRepository history;
    private final LinkedAccountRepository linkedAccounts;
    private final VerificationCodeService codes;
    private final MailService mail;
    private final TokenService tokens;
    private final TotpService totp;
    private final GoogleTokenVerifier google;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notifications;
    private final AuthEvents events;

    public AuthService(UserRepository users, UserSessionRepository sessions, LoginHistoryRepository history,
                       LinkedAccountRepository linkedAccounts, VerificationCodeService codes, MailService mail,
                       TokenService tokens, TotpService totp, GoogleTokenVerifier google,
                       PasswordEncoder passwordEncoder, NotificationService notifications, AuthEvents events) {
        this.users = users;
        this.sessions = sessions;
        this.history = history;
        this.linkedAccounts = linkedAccounts;
        this.codes = codes;
        this.mail = mail;
        this.tokens = tokens;
        this.totp = totp;
        this.google = google;
        this.passwordEncoder = passwordEncoder;
        this.notifications = notifications;
        this.events = events;
    }

    // ===== 註冊 / Sign-up =====

    /**
     * 建立帳號並寄 Email 驗證碼。同一個 Email 註冊了但還沒驗證，可以重新註冊（覆蓋密碼與暱稱）。
     * Creates the account and emails a code. An unverified email may register again, replacing password and name.
     */
    @Transactional
    public RegisterResponse register(String rawEmail, String password, String displayName, String rawUsername) {
        String email = normalizeEmail(rawEmail);
        checkPasswordPolicy(password);

        User user = users.findByEmail(email).orElse(null);
        if (user != null && (user.isEmailVerified() || user.getStatus() != User.Status.ACTIVE)) {
            throw ApiException.conflict("EMAIL_TAKEN", "這個 Email 已經註冊過，請直接登入");
        }
        if (user == null) {
            user = new User();
            user.setEmail(email);
        }
        String username = chooseUsername(rawUsername, email, user);
        user.setUsername(username);
        user.setDisplayName(displayName.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user = users.save(user);
        events.record(AuthEvent.Type.REGISTER, user);

        String code = codes.issue(VerificationCode.Purpose.REGISTER, email, user.getId());
        mail.sendEmail(email, "運動地圖註冊驗證碼：" + code,
                "歡迎加入運動地圖！你的驗證碼是 " + code + "，10 分鐘內有效。\n如果不是你本人申請，請忽略這封信。");
        return new RegisterResponse(email, username, VerificationCodeService.VALID_FOR.toSeconds(),
                VerificationCodeService.RESEND_AFTER.toSeconds());
    }

    private String chooseUsername(String rawUsername, String email, User current) {
        if (rawUsername != null && !rawUsername.isBlank()) {
            String username = UsernameRules.normalize(rawUsername);
            String problem = UsernameRules.problem(username);
            if (problem != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "USERNAME_INVALID", problem, Map.of("field", "username"));
            }
            Optional<User> owner = users.findByUsername(username);
            if (owner.isPresent() && !owner.get().getId().equals(current.getId())) {
                throw ApiException.conflict("USERNAME_TAKEN", "@" + username + " 已經有人用了");
            }
            return username;
        }
        if (current.getUsername() != null) {
            return current.getUsername();
        }
        return generateUsername(email);
    }

    /** 從 Email 產生一個沒人用的名稱 / Generate an unused username from an email */
    public String generateUsername(String email) {
        String base = UsernameRules.baseFromEmail(email);
        String candidate = base;
        int tries = 0;
        while (UsernameRules.problem(candidate) != null || users.existsByUsername(candidate)) {
            candidate = UsernameRules.withSuffix(base);
            if (++tries > 20) {
                throw new IllegalStateException("無法產生使用者名稱 / Could not generate a username");
            }
        }
        return candidate;
    }

    /** 輸入驗證碼完成註冊，直接登入 / Verify the email code; the user is signed in right away */
    @Transactional
    public LoginResponse verifyEmail(String rawEmail, String code, DeviceInfo device) {
        String email = normalizeEmail(rawEmail);
        User user = users.findByEmail(email)
                .orElseThrow(() -> ApiException.badRequest("CODE_INVALID", "驗證碼不正確，請重新取得"));
        if (user.isEmailVerified()) {
            throw ApiException.conflict("ALREADY_VERIFIED", "這個 Email 已經驗證過，請直接登入");
        }
        codes.verify(VerificationCode.Purpose.REGISTER, email, code);
        user.setEmailVerified(true);
        users.save(user);
        events.record(AuthEvent.Type.VERIFY, user);
        notifications.notify(user.getId(), NotificationType.SYSTEM, "歡迎加入運動地圖",
                "完成新手設定，開始點亮你的第一個地點吧！", "sportmap://onboarding");
        return startSession(user, device, "EMAIL_CODE", true);
    }

    /** 重寄驗證碼。為了不洩漏帳號是否存在，找不到也回成功 / Resend a code; succeeds silently for unknown emails */
    @Transactional
    public void resendCode(String rawEmail, String purpose) {
        String email = normalizeEmail(rawEmail);
        Optional<User> user = users.findByEmail(email);
        if ("REGISTER".equals(purpose)) {
            if (user.isEmpty() || user.get().isEmailVerified()) {
                return;
            }
            String code = codes.issue(VerificationCode.Purpose.REGISTER, email, user.get().getId());
            mail.sendEmail(email, "運動地圖註冊驗證碼：" + code, "你的驗證碼是 " + code + "，10 分鐘內有效。");
        } else if ("RESET_PASSWORD".equals(purpose)) {
            forgotPassword(email);
        } else {
            throw ApiException.badRequest("PURPOSE_INVALID", "purpose 只能是 REGISTER 或 RESET_PASSWORD");
        }
    }

    // ===== 登入 / Login =====

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse login(String account, String password, DeviceInfo device) {
        Optional<User> found = findByAccount(account).filter(u -> u.getStatus() != User.Status.DELETED);
        if (found.isEmpty()) {
            // 帳號不存在：一樣回 INVALID_CREDENTIALS 但不帶剩餘次數 / Unknown account: same code, no attempts left
            events.record(AuthEvent.Type.LOGIN_FAIL, null, account == null ? null : account.trim().toLowerCase(Locale.ROOT));
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "帳號或密碼不正確");
        }
        User user = found.get();

        checkNotLocked(user);
        if (!user.hasPassword()) {
            throw ApiException.unauthorized("PASSWORD_NOT_SET", "這個帳號是用 Google 註冊的，請按「使用 Google 登入」");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            recordFailure(user, device, "PASSWORD", "WRONG_PASSWORD");
            int left = Math.max(0, MAX_FAILED_LOGINS - user.getFailedLoginCount());
            if (user.isLocked()) {
                throw lockedError(user);
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "帳號或密碼不正確，再錯 " + left + " 次會暫時鎖定", Map.of("attemptsLeft", left));
        }
        if (!user.isEmailVerified()) {
            try {
                resendCode(user.getEmail(), "REGISTER");
            } catch (ApiException ignored) {
                // 剛寄過就不再寄 / A code was just sent
            }
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "請先完成 Email 驗證，我們已重新寄出驗證碼",
                    Map.of("email", user.getEmail()));
        }
        return afterFirstFactor(user, device, "PASSWORD");
    }

    /** 兩步驟驗證的第二步 / Second step of two-step verification */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse verifyTwoFactor(String challengeToken, String code, DeviceInfo device) {
        Jwt jwt;
        try {
            jwt = tokens.parse(challengeToken, TokenService.CHALLENGE);
        } catch (ApiException e) {
            throw ApiException.unauthorized("CHALLENGE_EXPIRED", "驗證逾時，請重新登入");
        }
        User user = users.findById(TokenService.userId(jwt))
                .orElseThrow(() -> ApiException.unauthorized("CHALLENGE_EXPIRED", "驗證逾時，請重新登入"));
        checkNotLocked(user);

        String cleaned = code.trim();
        if (cleaned.contains("-") || cleaned.length() == 9) {
            if (useRecoveryCode(user, cleaned)) {
                notifications.notify(user.getId(), NotificationType.SECURITY, "已使用備用碼登入",
                        "你剛剛用備用碼登入，剩下 " + countRecoveryCodes(user) + " 組。如果不是你本人，請立刻修改密碼。", null);
                return startSession(user, device, "RECOVERY_CODE", false);
            }
        } else if (user.getTwoFactorMethod() == User.TwoFactorMethod.TOTP) {
            if (totp.verify(user.getTotpSecret(), cleaned)) {
                return startSession(user, device, "TOTP", false);
            }
        } else if (user.getTwoFactorMethod() == User.TwoFactorMethod.SMS) {
            try {
                codes.verify(VerificationCode.Purpose.LOGIN_SMS, user.getPhone(), cleaned);
                return startSession(user, device, "SMS", false);
            } catch (ApiException e) {
                recordFailure(user, device, "SMS", "WRONG_2FA_CODE");
                throw e;
            }
        }
        recordFailure(user, device, user.getTwoFactorMethod().name(), "WRONG_2FA_CODE");
        if (user.isLocked()) {
            throw lockedError(user);
        }
        throw ApiException.badRequest("CODE_INVALID", "驗證碼不正確");
    }

    /**
     * 用 Google 登入：已連結→直接登入；Email 已註冊→自動連結；都沒有→建立新帳號（newUser=true）。
     * Google sign-in: linked → sign in; email already registered → link it; otherwise create an account.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse loginWithGoogle(String idToken, DeviceInfo device) {
        GoogleTokenVerifier.GoogleIdentity identity = google.verify(idToken);
        Optional<LinkedAccount> link = linkedAccounts.findByProviderAndProviderUserId(
                LinkedAccount.Provider.GOOGLE, identity.subject());
        boolean newUser = false;
        User user;
        if (link.isPresent()) {
            user = users.findById(link.get().getUserId())
                    .filter(u -> u.getStatus() != User.Status.DELETED)
                    .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "找不到這個帳號"));
        } else {
            if (identity.email() == null || !identity.emailVerified()) {
                throw ApiException.badRequest("GOOGLE_EMAIL_UNVERIFIED", "這個 Google 帳號的 Email 尚未驗證");
            }
            String email = normalizeEmail(identity.email());
            Optional<User> existing = users.findByEmail(email).filter(u -> u.getStatus() != User.Status.DELETED);
            if (existing.isPresent()) {
                user = existing.get();
                // Google 已證明信箱是本人的 / Google has proven the mailbox belongs to this person
                user.setEmailVerified(true);
            } else {
                user = new User();
                user.setEmail(email);
                user.setEmailVerified(true);
                user.setUsername(generateUsername(email));
                String name = identity.name() == null || identity.name().isBlank()
                        ? email.substring(0, email.indexOf('@')) : identity.name();
                user.setDisplayName(name.length() > 30 ? name.substring(0, 30) : name);
                user.setAvatarUrl(identity.pictureUrl());
                newUser = true;
            }
            user = users.save(user);
            linkedAccounts.save(new LinkedAccount(user.getId(), LinkedAccount.Provider.GOOGLE, identity.subject(),
                    email, false));
        }
        checkNotLocked(user);
        if (newUser) {
            notifications.notify(user.getId(), NotificationType.SYSTEM, "歡迎加入運動地圖",
                    "完成新手設定，開始點亮你的第一個地點吧！", "sportmap://onboarding");
            return startSession(user, device, "GOOGLE", true);
        }
        return afterFirstFactor(user, device, "GOOGLE");
    }

    // 第一關過了：有開兩步驟就發 challenge，否則直接登入 / First factor passed: issue a 2FA challenge or sign in
    private LoginResponse afterFirstFactor(User user, DeviceInfo device, String method) {
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        users.save(user);
        switch (user.getTwoFactorMethod()) {
            case TOTP:
                return LoginResponse.challenge(tokens.challengeToken(user.getId()), User.TwoFactorMethod.TOTP, null);
            case SMS:
                try {
                    String code = codes.issue(VerificationCode.Purpose.LOGIN_SMS, user.getPhone(), user.getId());
                    mail.sendSms(user.getPhone(), "【運動地圖】登入驗證碼 " + code + "，10 分鐘內有效，請勿告訴他人。");
                } catch (ApiException e) {
                    // 60 秒內已寄過，沿用上一封 / Sent within the last minute; the previous code still works
                }
                return LoginResponse.challenge(tokens.challengeToken(user.getId()), User.TwoFactorMethod.SMS,
                        maskPhone(user.getPhone()));
            default:
                return startSession(user, device, method, false);
        }
    }

    /**
     * 建立登入裝置、記錄、必要時寄異常登入通知，並把停用中／申請刪除中的帳號恢復。
     * Creates the device session, records history, alerts on a new device, and restores deactivated accounts.
     */
    private LoginResponse startSession(User user, DeviceInfo device, String method, boolean newUser) {
        boolean restored = false;
        if (user.getStatus() == User.Status.DEACTIVATED || user.getStatus() == User.Status.PENDING_DELETION) {
            boolean wasDeleting = user.getStatus() == User.Status.PENDING_DELETION;
            if (wasDeleting) {
                events.record(AuthEvent.Type.DELETE_CANCEL, user);
            }
            user.setStatus(User.Status.ACTIVE);
            user.setDeactivatedAt(null);
            user.setDeletionScheduledAt(null);
            restored = true;
            notifications.notify(user.getId(), NotificationType.SECURITY,
                    wasDeleting ? "已取消刪除帳號" : "帳號已重新啟用",
                    wasDeleting ? "你在冷靜期內重新登入，帳號刪除申請已取消。" : "歡迎回來！你的帳號已恢復正常。", null);
        }
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        users.save(user);

        boolean hadLogins = history.existsByUserIdAndSuccessTrue(user.getId());
        boolean knownDevice = history.existsByUserIdAndSuccessTrueAndDeviceNameAndPlatform(
                user.getId(), device.deviceName(), device.platform());
        boolean newDevice = hadLogins && !knownDevice;

        UserSession session = sessions.save(new UserSession(user.getId(), device.deviceName(), device.platform(),
                device.ip()));
        history.save(new LoginHistory(user.getId(), device.deviceName(), device.platform(), device.ip(), method,
                true, null, newDevice));
        events.record(AuthEvent.Type.LOGIN_SUCCESS, user);
        if (newDevice) {
            notifications.notify(user.getId(), NotificationType.SECURITY, "新裝置登入通知",
                    "你的帳號在 " + TIME.format(Instant.now()) + " 從新裝置「" + device.deviceName() + "」登入（IP "
                            + device.ip() + "）。\n如果不是你本人，請到「設定 → 安全性 → 登入裝置」登出該裝置並修改密碼。",
                    "sportmap://settings/security/devices");
        }
        String token = tokens.accessToken(user.getId(), session.getId());
        return LoginResponse.success(token, tokens.accessTtl().toSeconds(), session.getId(), user, newUser, restored);
    }

    // ===== 忘記密碼 / Password reset =====

    /** 寄重設密碼驗證碼。不論 Email 是否存在都回成功 / Emails a reset code; always reports success */
    @Transactional
    public void forgotPassword(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        Optional<User> user = users.findByEmail(email).filter(u -> u.getStatus() != User.Status.DELETED);
        if (user.isEmpty()) {
            return;
        }
        try {
            String code = codes.issue(VerificationCode.Purpose.RESET_PASSWORD, email, user.get().getId());
            mail.sendEmail(email, "運動地圖重設密碼驗證碼：" + code,
                    "你的重設密碼驗證碼是 " + code + "，10 分鐘內有效。\n如果不是你本人申請，請忽略這封信，你的密碼不會改變。");
        } catch (ApiException e) {
            if (!"CODE_COOLDOWN".equals(e.getCode())) {
                throw e;
            }
        }
    }

    /** 用驗證碼設定新密碼，所有裝置都會被登出 / Set a new password with the code; every device is signed out */
    @Transactional
    public void resetPassword(String rawEmail, String code, String newPassword) {
        String email = normalizeEmail(rawEmail);
        checkPasswordPolicy(newPassword);
        User user = users.findByEmail(email).filter(u -> u.getStatus() != User.Status.DELETED)
                .orElseThrow(() -> ApiException.badRequest("CODE_INVALID", "驗證碼不正確"));
        codes.verify(VerificationCode.Purpose.RESET_PASSWORD, email, code);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        // 能收信就代表擁有信箱 / Receiving the code proves the mailbox
        user.setEmailVerified(true);
        users.save(user);
        revokeAllSessions(user.getId(), null, "PASSWORD_RESET");
        notifications.notify(user.getId(), NotificationType.SECURITY, "密碼已重設",
                "你的密碼已在 " + TIME.format(Instant.now()) + " 重設，所有裝置都已登出。如果不是你本人，請立刻聯絡我們。", null);
    }

    // ===== 登出、重新驗證 / Logout and re-authentication =====

    @Transactional
    public void logout(AuthPrincipal me) {
        sessions.findById(me.sessionId()).ifPresent(s -> {
            s.revoke("LOGOUT");
            sessions.save(s);
        });
        events.record(AuthEvent.Type.LOGOUT, me.userId());
    }

    /**
     * 敏感操作前確認身分，回傳 5 分鐘有效的 reauthToken（放在 X-Reauth-Token 標頭）。
     * Confirms identity before a sensitive action; returns a 5-minute reauthToken for the X-Reauth-Token header.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public ReauthResponse reauthenticate(AuthPrincipal me, String password, String code, String googleIdToken) {
        User user = requireUser(me.userId());
        checkNotLocked(user);
        boolean ok = false;
        if (password != null && !password.isBlank()) {
            ok = user.hasPassword() && passwordEncoder.matches(password, user.getPasswordHash());
        } else if (code != null && !code.isBlank()) {
            ok = user.getTwoFactorMethod() == User.TwoFactorMethod.TOTP && totp.verify(user.getTotpSecret(), code);
        } else if (googleIdToken != null && !googleIdToken.isBlank()) {
            GoogleTokenVerifier.GoogleIdentity identity = google.verify(googleIdToken);
            ok = linkedAccounts.findByUserIdAndProvider(user.getId(), LinkedAccount.Provider.GOOGLE)
                    .map(l -> l.getProviderUserId().equals(identity.subject()))
                    .orElse(false);
        }
        if (!ok) {
            user.setFailedLoginCount(user.getFailedLoginCount() + 1);
            if (user.getFailedLoginCount() >= MAX_FAILED_LOGINS) {
                user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                user.setFailedLoginCount(0);
            }
            users.save(user);
            throw ApiException.unauthorized("REAUTH_FAILED", user.hasPassword() ? "密碼不正確" : "驗證失敗，請改用 Google 確認");
        }
        user.setFailedLoginCount(0);
        users.save(user);
        return new ReauthResponse(tokens.reauthToken(user.getId(), me.sessionId()), TokenService.REAUTH_TTL.toSeconds());
    }

    // ===== 共用工具 / Shared helpers =====

    public User requireUser(long userId) {
        return users.findById(userId)
                .filter(u -> u.getStatus() != User.Status.DELETED)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "請先登入"));
    }

    /** 把某使用者的登入裝置全部登出（keepSessionId 不登出）/ Sign out every device except keepSessionId */
    @Transactional
    public int revokeAllSessions(long userId, Long keepSessionId, String reason) {
        int count = 0;
        for (UserSession s : sessions.findByUserIdAndRevokedAtIsNullOrderByLastActiveAtDesc(userId)) {
            if (keepSessionId != null && keepSessionId.equals(s.getId())) {
                continue;
            }
            s.revoke(reason);
            sessions.save(s);
            count++;
        }
        AuthEvent.Type type = AuthEvents.forRevokeReason(reason);
        if (type != null) {
            events.record(type, userId);
        }
        return count;
    }

    /** 密碼規則：8～64 字，至少一個英文字母和一個數字 / 8–64 characters with at least one letter and one digit */
    public static void checkPasswordPolicy(String password) {
        if (password == null || password.length() < 8 || password.length() > 64
                || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_WEAK", "密碼要 8～64 字，並包含英文字母和數字",
                    Map.of("field", "password"));
        }
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** 0912345678 → 0912***678 */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 4) + "***" + phone.substring(phone.length() - 3);
    }

    private Optional<User> findByAccount(String account) {
        String value = account == null ? "" : account.trim();
        if (value.contains("@") && !value.startsWith("@")) {
            return users.findByEmail(normalizeEmail(value));
        }
        return users.findByUsername(UsernameRules.normalize(value));
    }

    private void checkNotLocked(User user) {
        if (user.isLocked()) {
            throw lockedError(user);
        }
    }

    private ApiException lockedError(User user) {
        long minutes = Math.max(1, Duration.between(Instant.now(), user.getLockedUntil()).toMinutes() + 1);
        return new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "輸錯太多次，帳號暫時鎖定，請 " + minutes + " 分鐘後再試，或用「忘記密碼」重設",
                Map.of("retryAfterSeconds", Duration.between(Instant.now(), user.getLockedUntil()).toSeconds()));
    }

    private void recordFailure(User user, DeviceInfo device, String method, String reason) {
        user.setFailedLoginCount(user.getFailedLoginCount() + 1);
        boolean nowLocked = false;
        if (user.getFailedLoginCount() >= MAX_FAILED_LOGINS) {
            user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
            user.setFailedLoginCount(0);
            nowLocked = true;
        }
        users.save(user);
        history.save(new LoginHistory(user.getId(), device.deviceName(), device.platform(), device.ip(), method,
                false, reason, false));
        events.record(AuthEvent.Type.LOGIN_FAIL, user);
        if (nowLocked) {
            events.record(AuthEvent.Type.LOCKED, user);
            notifications.notify(user.getId(), NotificationType.SECURITY, "多次登入失敗，帳號暫時鎖定",
                    "有人連續輸錯 " + MAX_FAILED_LOGINS + " 次，帳號已鎖定 15 分鐘（最後一次來自 IP " + device.ip()
                            + "）。如果不是你本人，建議修改密碼並開啟兩步驟驗證。", null);
        }
    }

    // ===== 備用碼 / Recovery codes =====

    /** 產生 10 組新備用碼，回傳明碼（只顯示這一次）/ Create 10 recovery codes; plain text is shown only once */
    public List<String> newRecoveryCodes(User user) {
        List<String> plain = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        java.security.SecureRandom random = new java.security.SecureRandom();
        String alphabet = "abcdefghjkmnpqrstuvwxyz23456789";
        for (int i = 0; i < 10; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 8; j++) {
                if (j == 4) {
                    sb.append('-');
                }
                sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            plain.add(sb.toString());
            hashes.add(passwordEncoder.encode(sb.toString()));
        }
        user.setRecoveryCodeHashes(String.join("\n", hashes));
        return plain;
    }

    public static int countRecoveryCodes(User user) {
        String hashes = user.getRecoveryCodeHashes();
        return hashes == null || hashes.isBlank() ? 0 : hashes.split("\n").length;
    }

    private boolean useRecoveryCode(User user, String code) {
        String hashes = user.getRecoveryCodeHashes();
        if (hashes == null || hashes.isBlank()) {
            return false;
        }
        String cleaned = code.trim().toLowerCase(Locale.ROOT);
        List<String> remaining = new ArrayList<>(List.of(hashes.split("\n")));
        for (int i = 0; i < remaining.size(); i++) {
            if (passwordEncoder.matches(cleaned, remaining.get(i))) {
                remaining.remove(i);
                user.setRecoveryCodeHashes(remaining.isEmpty() ? null : String.join("\n", remaining));
                users.save(user);
                return true;
            }
        }
        return false;
    }
}

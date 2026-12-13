package com.sportmap.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.sportmap.auth.AuthDtos.CodeSent;
import com.sportmap.auth.AuthDtos.SignedIn;
import com.sportmap.auth.AuthDtos.UserView;

/**
 * 註冊、Email 驗證、登入、登出的規則（工作包 A）。
 * 規則和 App 畫面一致：密碼至少 8 字且有英文和數字；驗證碼 6 位數、10 分鐘有效、60 秒後才能重寄；
 * 密碼連續錯 5 次鎖定 15 分鐘；token 30 天有效。
 *
 * Rules for sign-up, email verification, sign-in and sign-out (work package A), matching the app screens:
 * passwords have 8+ characters with letters and digits; codes are 6 digits, valid 10 minutes, resendable after
 * 60 seconds; five wrong passwords in a row lock the account for 15 minutes; tokens last 30 days.
 *
 * 錯誤次數要在丟出例外前存好，所以這裡刻意不用 @Transactional（例外會把交易整個退回）。
 * Failure counts must be saved before throwing, so this class deliberately avoids @Transactional
 * (an exception would roll the whole transaction back).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    static final int CODE_VALID_MINUTES = 10;
    static final int RESEND_AFTER_SECONDS = 60;
    static final int MAX_CODE_TRIES = 5;
    static final int MAX_LOGIN_FAILS = 5;
    static final int LOCK_MINUTES = 15;
    static final int TOKEN_VALID_DAYS = 30;

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern CODE = Pattern.compile("^\\d{6}$");

    private final UserRepository users;
    private final EmailCodeRepository codes;
    private final AuthTokenRepository tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final boolean showCode;

    public AuthService(UserRepository users, EmailCodeRepository codes, AuthTokenRepository tokens,
                       @Value("${sportmap.auth.show-code:true}") boolean showCode) {
        this.users = users;
        this.codes = codes;
        this.tokens = tokens;
        this.showCode = showCode;
    }

    // ===== 註冊 / Sign-up =====

    /**
     * 建立還沒驗證的帳號並寄出驗證碼。同一個 Email 如果還沒驗證，就更新密碼再寄一次。
     * Creates an unverified account and sends a code. An unverified email can register again (new password, new code).
     */
    public CodeSent register(String rawEmail, String password, LocalDateTime now) {
        String email = normalizeEmail(rawEmail);
        checkPassword(password);
        Optional<User> existing = users.findByEmail(email);
        if (existing.isPresent() && existing.get().isEmailVerified()) {
            throw new AuthException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "這個 Email 已經註冊過了，請直接登入。");
        }
        User user = existing.orElseGet(() -> new User(email, ""));
        user.setPasswordHash(encoder.encode(password));
        user = users.save(user);
        return sendCode(user, now);
    }

    /** 重寄驗證碼；距離上次寄出不到 60 秒會被擋 / Resend the code; blocked within 60 seconds of the last one */
    public CodeSent resend(String rawEmail, LocalDateTime now) {
        User user = users.findByEmail(normalizeEmail(rawEmail))
                .filter(u -> !u.isEmailVerified())
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "NOT_PENDING", "這個 Email 沒有待驗證的帳號。"));
        Optional<EmailCode> last = codes.findByUserId(user.getId());
        if (last.isPresent()) {
            long waited = Duration.between(last.get().getSentAt(), now).getSeconds();
            if (waited < RESEND_AFTER_SECONDS) {
                long wait = RESEND_AFTER_SECONDS - waited;
                throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "TOO_SOON",
                        "請 " + wait + " 秒後再重新寄送。", null, null, wait);
            }
        }
        return sendCode(user, now);
    }

    /** 驗證成功就直接登入，App 可以接著進新手設定 / A correct code signs the user in, so the app can go on to onboarding */
    public SignedIn verify(String rawEmail, String code, LocalDateTime now) {
        User user = users.findByEmail(normalizeEmail(rawEmail))
                .orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "BAD_CODE", "驗證碼不正確。"));
        if (user.isEmailVerified()) {
            throw new AuthException(HttpStatus.CONFLICT, "ALREADY_VERIFIED", "這個 Email 已經驗證過了，請直接登入。");
        }
        EmailCode saved = codes.findByUserId(user.getId())
                .orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "CODE_EXPIRED", "驗證碼已失效，請重新寄送。"));
        if (!now.isBefore(saved.getExpiresAt())) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CODE_EXPIRED", "驗證碼已超過 10 分鐘，請重新寄送。");
        }
        if (saved.getWrongTries() >= MAX_CODE_TRIES) {
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_TRIES", "驗證碼錯太多次了，請重新寄送。");
        }
        String trimmed = code == null ? "" : code.trim();
        if (!CODE.matcher(trimmed).matches() || !sha256(trimmed).equals(saved.getCodeHash())) {
            saved.recordWrongTry();
            codes.save(saved);
            int left = MAX_CODE_TRIES - saved.getWrongTries();
            throw new AuthException(HttpStatus.BAD_REQUEST, "BAD_CODE",
                    left > 0 ? "驗證碼不正確（還可以再試 " + left + " 次）。" : "驗證碼錯太多次了，請重新寄送。",
                    left, null, null);
        }
        user.markEmailVerified();
        users.save(user);
        codes.delete(saved);
        return issueToken(user, now);
    }

    // ===== 登入、登出 / Sign-in and sign-out =====

    public SignedIn login(String rawEmail, String password, LocalDateTime now) {
        String email = normalizeEmail(rawEmail);
        User user = users.findByEmail(email).orElse(null);
        if (user == null) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "WRONG_PASSWORD", "Email 或密碼不正確。");
        }
        if (user.isLocked(now)) {
            throw locked(user);
        }
        if (!encoder.matches(password, user.getPasswordHash())) {
            user.recordFailedLogin(now, MAX_LOGIN_FAILS, LOCK_MINUTES);
            users.save(user);
            if (user.isLocked(now)) {
                throw locked(user);
            }
            int left = MAX_LOGIN_FAILS - user.getFailedLogins();
            throw new AuthException(HttpStatus.UNAUTHORIZED, "WRONG_PASSWORD",
                    "Email 或密碼不正確（還可以再試 " + left + " 次）。", left, null, null);
        }
        user.recordSuccessfulLogin();
        users.save(user);
        if (!user.isEmailVerified()) {
            throw new AuthException(HttpStatus.FORBIDDEN, "NOT_VERIFIED", "這個 Email 還沒驗證，請先輸入驗證碼。");
        }
        return issueToken(user, now);
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            tokens.deleteByTokenHash(sha256(token));
        }
    }

    /** token 對應的會員 id；不存在或過期就是空的 / The member id for a token; empty when unknown or expired */
    public Optional<Long> userIdForToken(String token, LocalDateTime now) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(sha256(token))
                .filter(t -> !t.isExpired(now))
                .map(AuthToken::getUserId);
    }

    // ===== 共用 / Helpers =====

    private CodeSent sendCode(User user, LocalDateTime now) {
        String code = String.format("%06d", random.nextInt(1_000_000));
        EmailCode saved = codes.findByUserId(user.getId()).orElseGet(() -> new EmailCode(user.getId()));
        saved.renew(sha256(code), now, CODE_VALID_MINUTES);
        codes.save(saved);
        // 還沒接寄信服務，先印在後端主控台 / No mail service yet, so the code goes to the backend console
        if (showCode) {
            log.info("Email 驗證碼（示範）/ Email code (demo) for {}: {}", user.getEmail(), code);
        }
        return new CodeSent(user.getEmail(), CODE_VALID_MINUTES, RESEND_AFTER_SECONDS, showCode ? code : null);
    }

    private SignedIn issueToken(User user, LocalDateTime now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthToken saved = tokens.save(new AuthToken(sha256(token), user.getId(), now, TOKEN_VALID_DAYS));
        return new SignedIn(token, saved.getExpiresAt(), UserView.of(user));
    }

    private static AuthException locked(User user) {
        return new AuthException(HttpStatus.LOCKED, "LOCKED",
                "密碼錯誤 5 次，帳號已暫時鎖定 15 分鐘，以保護你的帳號安全。", 0, user.getLockedUntil(), null);
    }

    static String normalizeEmail(String raw) {
        String email = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 120 || !EMAIL.matcher(email).matches()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "BAD_EMAIL", "Email 格式不正確。");
        }
        return email;
    }

    /** 和 App 註冊畫面同樣的密碼規則 / Same password rules as the app's sign-up screen */
    static void checkPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密碼至少要 8 個字元。");
        }
        if (password.length() > 72) {
            // BCrypt 只看前 72 bytes / BCrypt only uses the first 72 bytes
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密碼最多 72 個字元。");
        }
        if (!password.matches(".*[A-Za-z].*") || !password.matches(".*[0-9].*")) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密碼要同時包含英文字母和數字。");
        }
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不存在 / SHA-256 is missing", e);
        }
    }

    /** 給 UserSeeder 用：建立已驗證的示範帳號 / For UserSeeder: create the verified demo account */
    User createVerified(String email, String password, String displayName) {
        User user = new User(normalizeEmail(email), encoder.encode(password));
        user.setDisplayName(displayName);
        user.markEmailVerified();
        return users.save(user);
    }
}

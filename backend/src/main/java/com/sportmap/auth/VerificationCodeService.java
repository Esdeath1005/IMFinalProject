package com.sportmap.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.ApiException;

/**
 * 產生與檢查 6 位數驗證碼。規則：10 分鐘有效、60 秒內不能重寄、輸錯 5 次作廢。
 * Creates and checks 6-digit codes: valid 10 minutes, one resend per 60 seconds, void after 5 wrong tries.
 */
@Service
public class VerificationCodeService {

    public static final Duration VALID_FOR = Duration.ofMinutes(10);
    public static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    public static final int MAX_ATTEMPTS = 5;
    // 同一 Email／手機同一用途每小時最多寄 5 次（規格第 2 節）/ At most 5 sends per hour per purpose and target
    public static final int MAX_PER_HOUR = 5;

    private final VerificationCodeRepository repository;
    private final SecureRandom random = new SecureRandom();

    public VerificationCodeService(VerificationCodeRepository repository) {
        this.repository = repository;
    }

    /**
     * 產生新驗證碼並回傳明碼（由呼叫者寄出）。60 秒內重寄會丟 429 CODE_COOLDOWN。
     * Creates a code and returns it in plain text for the caller to send. Throws 429 CODE_COOLDOWN within 60 s.
     */
    @Transactional
    public String issue(VerificationCode.Purpose purpose, String target, Long userId) {
        Optional<VerificationCode> latest = repository.findTopByPurposeAndTargetOrderByCreatedAtDescIdDesc(purpose, target);
        if (latest.isPresent() && latest.get().getConsumedAt() == null) {
            Instant canResendAt = latest.get().getCreatedAt().plus(RESEND_AFTER);
            if (canResendAt.isAfter(Instant.now())) {
                long seconds = Math.max(1, Duration.between(Instant.now(), canResendAt).toSeconds());
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "CODE_COOLDOWN",
                        "驗證碼剛寄出，請 " + seconds + " 秒後再試", Map.of("retryAfterSeconds", seconds));
            }
        }
        Instant hourAgo = Instant.now().minus(Duration.ofHours(1));
        if (repository.countByPurposeAndTargetAndCreatedAtAfter(purpose, target, hourAgo) >= MAX_PER_HOUR) {
            // 最早那封滿一小時後才能再寄 / The next send opens when the oldest send of the hour ages out
            Instant oldest = repository.findFirstByPurposeAndTargetAndCreatedAtAfterOrderByCreatedAtAsc(
                    purpose, target, hourAgo).map(VerificationCode::getCreatedAt).orElse(Instant.now());
            long seconds = Math.max(1, Duration.between(Instant.now(), oldest.plus(Duration.ofHours(1))).toSeconds());
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "CODE_COOLDOWN",
                    "這個小時已經寄太多次驗證碼，請 " + (seconds + 59) / 60 + " 分鐘後再試",
                    Map.of("retryAfterSeconds", seconds));
        }
        // 新碼寄出後舊碼自動作廢：verify 只看最新的一筆 / Older codes stop working: verify only checks the newest
        String code = String.format("%06d", random.nextInt(1_000_000));
        repository.save(new VerificationCode(purpose, target, userId, hash(purpose, target, code),
                Instant.now().plus(VALID_FOR)));
        return code;
    }

    /**
     * 檢查驗證碼，正確就作廢（只能用一次），錯誤丟 400／429。
     * Checks a code and consumes it on success; throws 400 or 429 on failure.
     *
     * 輸錯次數要在外層交易失敗時也保留，所以用新交易 / Wrong-attempt counts must survive the caller's rollback.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public void verify(VerificationCode.Purpose purpose, String target, String code) {
        VerificationCode latest = repository.findTopByPurposeAndTargetOrderByCreatedAtDescIdDesc(purpose, target)
                .filter(c -> c.getConsumedAt() == null)
                .orElseThrow(() -> ApiException.badRequest("CODE_INVALID", "驗證碼不正確，請重新取得"));
        if (latest.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("CODE_EXPIRED", "驗證碼已過期，請重新寄送");
        }
        if (latest.getAttempts() >= MAX_ATTEMPTS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "CODE_TOO_MANY_ATTEMPTS", "輸錯太多次，請重新寄送驗證碼");
        }
        String cleaned = code == null ? "" : code.replaceAll("\\s", "");
        if (!MessageDigest.isEqual(hash(purpose, target, cleaned).getBytes(StandardCharsets.UTF_8),
                latest.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            latest.setAttempts(latest.getAttempts() + 1);
            repository.save(latest);
            int left = MAX_ATTEMPTS - latest.getAttempts();
            throw new ApiException(HttpStatus.BAD_REQUEST, "CODE_INVALID", "驗證碼不正確，還可以再試 " + left + " 次",
                    Map.of("attemptsLeft", left));
        }
        latest.setConsumedAt(Instant.now());
        repository.save(latest);
    }

    private static String hash(VerificationCode.Purpose purpose, String target, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((purpose + "|" + target + "|" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

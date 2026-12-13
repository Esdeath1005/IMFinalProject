package com.sportmap.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 驗證碼 / Verification codes.
 */
public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {

    // 同一用途、同一收件者最新的一筆 / Latest code for one purpose and recipient
    Optional<VerificationCode> findTopByPurposeAndTargetOrderByCreatedAtDescIdDesc(VerificationCode.Purpose purpose,
                                                                                   String target);

    // 一小時內寄了幾次 / How many were sent in the last hour
    long countByPurposeAndTargetAndCreatedAtAfter(VerificationCode.Purpose purpose, String target, Instant after);

    Optional<VerificationCode> findFirstByPurposeAndTargetAndCreatedAtAfterOrderByCreatedAtAsc(
            VerificationCode.Purpose purpose, String target, Instant after);

    void deleteByUserId(Long userId);
}

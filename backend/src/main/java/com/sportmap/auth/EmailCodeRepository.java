package com.sportmap.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Email 驗證碼資料存取 / Email code data access.
 */
public interface EmailCodeRepository extends JpaRepository<EmailCode, Long> {

    Optional<EmailCode> findByUserId(Long userId);
}

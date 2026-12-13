package com.sportmap.auth;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 登入裝置 / Signed-in devices.
 */
public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    // 目前登入中的裝置，最近使用的在前 / Active devices, most recently used first
    List<UserSession> findByUserIdAndRevokedAtIsNullOrderByLastActiveAtDesc(Long userId);

    long countByUserIdAndRevokedAtIsNull(Long userId);

    void deleteByUserId(Long userId);
}

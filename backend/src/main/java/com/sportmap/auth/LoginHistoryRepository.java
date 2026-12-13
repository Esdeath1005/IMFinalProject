package com.sportmap.auth;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 登入紀錄 / Login history.
 */
public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {

    List<LoginHistory> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable page);

    List<LoginHistory> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    // 這台裝置以前有沒有成功登入過 / Has this device signed in successfully before
    boolean existsByUserIdAndSuccessTrueAndDeviceNameAndPlatform(Long userId, String deviceName, String platform);

    boolean existsByUserIdAndSuccessTrue(Long userId);

    void deleteByUserId(Long userId);
}

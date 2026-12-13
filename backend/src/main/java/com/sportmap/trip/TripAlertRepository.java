package com.sportmap.trip;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 安全事件紀錄的存取介面 / Data access for safety events.
 */
public interface TripAlertRepository extends JpaRepository<TripAlert, Long> {

    // 後台：最新的在前面 / Admin: newest first
    List<TripAlert> findAllByOrderByCreatedAtDescIdDesc();

    // 某人的 App 通知 / A user's in-app alerts
    List<TripAlert> findByRecipientUserIdOrderByCreatedAtDescIdDesc(Long recipientUserId);

    List<TripAlert> findByTripIdOrderByIdAsc(Long tripId);
}

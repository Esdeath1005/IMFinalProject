package com.sportmap.trip;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 行程資料表的存取介面 / Data access for trips.
 */
public interface TripRepository extends JpaRepository<Trip, Long> {

    // 某人的所有行程，依出發時間排序 / A user's trips ordered by start time
    List<Trip> findByUserIdOrderByStartAtAsc(Long userId);

    long countByUserId(Long userId);

    // 排程檢查用：進行中或已逾時的行程 / For the scheduled check: active or overdue trips
    List<Trip> findByStatusIn(List<TripStatus> statuses);
}

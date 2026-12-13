package com.sportmap.admin;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 管理員操作紀錄的存取介面 / Data access for admin actions.
 */
public interface AdminActionRepository extends JpaRepository<AdminAction, Long> {

    // 最新的 10 筆 / The 10 most recent
    List<AdminAction> findTop10ByOrderByCreatedAtDescIdDesc();
}

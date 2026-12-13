package com.sportmap.auth;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 稽核紀錄 / Audit log */
public interface AuthEventRepository extends JpaRepository<AuthEvent, Long> {

    List<AuthEvent> findByUserIdOrderByIdAsc(Long userId);

    // 給後台：最新的 N 筆 / For the back office: the newest N rows
    List<AuthEvent> findAllByOrderByIdDesc(Pageable page);

    // 刪除帳號時把 Email 匿名化，紀錄本身保留 / On deletion the email is anonymized; the rows stay
    @Modifying
    @Query("update AuthEvent e set e.email = :email where e.userId = :userId")
    int anonymizeEmail(@Param("userId") Long userId, @Param("email") String email);
}

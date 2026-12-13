package com.sportmap.social;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 會員資料表存取 / Data access for members.
 */
public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByName(String name);

    // 登入帳號對應的社群會員 / The social member linked to an account
    Optional<Member> findByUserId(Long userId);
}

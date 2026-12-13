package com.sportmap.gamification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** 使用者稱號的存取介面 / Data access for owned titles */
public interface UserTitleRepository extends JpaRepository<UserTitle, Long> {

    List<UserTitle> findByUserId(Long userId);
}

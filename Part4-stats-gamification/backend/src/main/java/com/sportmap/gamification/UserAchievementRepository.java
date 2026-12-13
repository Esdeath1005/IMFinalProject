package com.sportmap.gamification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** 使用者徽章的存取介面 / Data access for earned badges */
public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {

    List<UserAchievement> findByUserId(Long userId);
}

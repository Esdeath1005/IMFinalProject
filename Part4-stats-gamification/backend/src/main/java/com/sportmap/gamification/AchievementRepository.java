package com.sportmap.gamification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 徽章定義的存取介面 / Data access for badge definitions */
public interface AchievementRepository extends JpaRepository<Achievement, Long> {

    List<Achievement> findAllByOrderBySortOrderAsc();

    Optional<Achievement> findByCode(String code);
}

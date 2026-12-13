package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 團體挑戰存取 / Data access for challenges.
 */
public interface ChallengeRepository extends JpaRepository<Challenge, Long> {

    // 主挑戰排最前面 / Featured challenge first
    List<Challenge> findAllByOrderByFeaturedDescIdAsc();
}

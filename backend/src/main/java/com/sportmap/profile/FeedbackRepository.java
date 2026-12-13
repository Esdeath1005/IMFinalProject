package com.sportmap.profile;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 回報問題與意見回饋 / Bug reports and suggestions.
 */
public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    List<Feedback> findAllByOrderByCreatedAtDesc();
}

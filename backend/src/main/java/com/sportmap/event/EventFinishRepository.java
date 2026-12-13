package com.sportmap.event;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sportmap.social.Member;

/**
 * 完賽點亮存取 / Data access for finisher records.
 */
public interface EventFinishRepository extends JpaRepository<EventFinish, Long> {

    Optional<EventFinish> findByEventAndMember(SportEvent event, Member member);
}

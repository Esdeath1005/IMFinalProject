package com.sportmap.event;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sportmap.social.Member;

/**
 * 賽事收藏存取 / Data access for event bookmarks.
 */
public interface EventBookmarkRepository extends JpaRepository<EventBookmark, Long> {

    Optional<EventBookmark> findByEventAndMember(SportEvent event, Member member);

    long countByEvent(SportEvent event);
}

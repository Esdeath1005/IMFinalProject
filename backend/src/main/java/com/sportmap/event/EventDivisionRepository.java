package com.sportmap.event;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 賽事組別存取 / Data access for event divisions.
 */
public interface EventDivisionRepository extends JpaRepository<EventDivision, Long> {

    List<EventDivision> findByEventOrderBySortOrder(SportEvent event);
}

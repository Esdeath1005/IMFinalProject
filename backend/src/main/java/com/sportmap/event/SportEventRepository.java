package com.sportmap.event;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sportmap.place.SportType;

/**
 * 賽事存取 / Data access for events.
 */
public interface SportEventRepository extends JpaRepository<SportEvent, Long> {

    // 依月份（1～12，null 代表全部）與運動篩選，依日期排序 / Filter by month (1-12, null = all) and sport, by date
    @Query("""
            select e from SportEvent e
            where (:month is null or month(e.eventDate) = :month)
              and (:sport is null or e.sportType = :sport)
            order by e.eventDate, e.id
            """)
    List<SportEvent> search(@Param("month") Integer month, @Param("sport") SportType sport);
}

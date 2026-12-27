package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sportmap.place.SportType;

/**
 * 揪團存取 / Data access for group-ups.
 */
public interface GroupUpRepository extends JpaRepository<GroupUp, Long> {

    // 依運動、主題包篩選（null 代表全部），依集合時間排序 / Filter by sport and pack (null = all), soonest first
    @Query("""
            select g from GroupUp g
            where (:sport is null or g.sportType = :sport) and (:pack is null or g.packCode = :pack)
            order by g.startAt, g.id
            """)
    List<GroupUp> search(@Param("sport") SportType sport, @Param("pack") String pack);

    long countByHost(Member host);
}

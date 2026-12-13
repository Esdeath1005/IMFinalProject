package com.sportmap.stats;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 【暫時】示範打卡的存取介面 / [Temporary] Data access for sample check-ins.
 */
public interface SampleCheckinRepository extends JpaRepository<SampleCheckin, Long> {

    // 某人的示範打卡，由舊到新 / A user's sample check-ins, oldest first
    List<SampleCheckin> findByUserIdOrderByCheckedInAtAscIdAsc(Long userId);

    long countByUserId(Long userId);
}

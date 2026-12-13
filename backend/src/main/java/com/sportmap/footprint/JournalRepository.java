package com.sportmap.footprint;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 日誌資料表的存取介面 / Data access for journals.
 */
public interface JournalRepository extends JpaRepository<Journal, Long> {

    // 某次打卡的日誌 / The journal of one check-in
    Optional<Journal> findByCheckIn_Id(Long checkInId);

    // 多次打卡的日誌（時間軸一次查完）/ Journals of many check-ins (one query for the timeline)
    List<Journal> findByCheckIn_IdIn(Collection<Long> checkInIds);
}

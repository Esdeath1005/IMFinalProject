package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 運動紀錄存取（排行榜與挑戰透過 SocialActivities 讀取，只算 verified = true）。
 * Data access for activity records (read through SocialActivities for the leaderboard and challenges; verified only).
 */
public interface ActivityRecordRepository extends JpaRepository<ActivityRecord, Long> {

    // 一段時間內某些會員的已驗證紀錄，依時間排序（團體挑戰用）/ Verified records in a range, oldest first (challenges)
    @Query("""
            select r from ActivityRecord r
            where r.verified = true and r.member in :members
              and r.occurredAt >= :from and r.occurredAt < :to
            order by r.occurredAt, r.id
            """)
    List<ActivityRecord> verifiedBetween(@Param("members") Collection<Member> members,
                                         @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // 清掉示範資料（啟動時重新產生）/ Remove seeded rows before regenerating them
    @Modifying
    @Query("delete from ActivityRecord r where r.seed = true")
    int deleteSeeded();

    // 清掉某人在示範時新增的紀錄（重新排練用）/ Remove a member's demo-added rows (for rehearsals)
    @Modifying
    @Query("delete from ActivityRecord r where r.seed = false and r.member = :member")
    int deleteAdded(@Param("member") Member member);
}

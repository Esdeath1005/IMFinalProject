package com.sportmap.admin;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * 可疑打卡審核紀錄的存取 / Data access for check-in reviews.
 */
public interface CheckInReviewRepository extends JpaRepository<CheckInReview, Long> {

    // 已經標記過的打卡 id，避免重複標記 / Check-in ids already flagged, so none is flagged twice
    @Query("select r.checkInId from CheckInReview r")
    List<Long> findFlaggedCheckInIds();

    // 待審核在前，再依標記時間新到舊 / Pending first, then newest flagged first
    @Query("select r from CheckInReview r order by case when r.status = com.sportmap.admin.ReviewStatus.PENDING "
            + "then 0 else 1 end, r.flaggedAt desc, r.id desc")
    List<CheckInReview> findForPage();

    long countByStatus(ReviewStatus status);
}

package com.sportmap.admin;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 一筆可疑打卡的審核紀錄（打卡審核頁的一張卡片）。一次打卡最多一筆。
 * One review of a flagged check-in (one card on the review page). At most one per check-in.
 * 對應資料表 checkin_reviews / Maps to the checkin_reviews table.
 */
@Entity
@Table(name = "checkin_reviews")
public class CheckInReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 被標記的打卡 / The flagged check-in
    @Column(name = "checkin_id", nullable = false, unique = true)
    private long checkInId;

    // 觸發的規則 / The rule that flagged it
    @Enumerated(EnumType.STRING)
    @Column(name = "rule_code", nullable = false, length = 20)
    private SuspicionRule rule;

    // 給管理員看的說明，例如「GPS 精準度 ±80 m」/ Explanation for the admin, e.g. "GPS accuracy ±80 m"
    @Column(nullable = false, length = 200)
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "flagged_at", nullable = false)
    private LocalDateTime flaggedAt;

    // 審核時間與管理員（待審核時是空的）/ When and by whom it was decided (empty while pending)
    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decided_by")
    private Long decidedBy;

    protected CheckInReview() {
    }

    public CheckInReview(long checkInId, SuspicionRule rule, String detail, LocalDateTime flaggedAt) {
        this.checkInId = checkInId;
        this.rule = rule;
        this.detail = detail;
        this.flaggedAt = flaggedAt;
    }

    // 做出決定；PENDING 代表復原 / Record a decision; PENDING means undo
    void decide(ReviewStatus to, Long adminId, LocalDateTime at) {
        this.status = to;
        this.decidedBy = to == ReviewStatus.PENDING ? null : adminId;
        this.decidedAt = to == ReviewStatus.PENDING ? null : at;
    }

    public Long getId() { return id; }
    public long getCheckInId() { return checkInId; }
    public SuspicionRule getRule() { return rule; }
    public String getDetail() { return detail; }
    public ReviewStatus getStatus() { return status; }
    public LocalDateTime getFlaggedAt() { return flaggedAt; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public Long getDecidedBy() { return decidedBy; }
}

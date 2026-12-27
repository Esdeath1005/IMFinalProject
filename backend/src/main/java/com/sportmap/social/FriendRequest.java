package com.sportmap.social;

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
 * 好友邀請（第二輪，畫面 36）。對應資料表 friend_requests。接受後寫進 friendships。
 * A friend request (round 2, screen 36). Maps to friend_requests; accepting writes into friendships.
 */
@Entity
@Table(name = "friend_requests")
public class FriendRequest {

    /** 邀請狀態 / Request status */
    public enum Status {
        PENDING, ACCEPTED, DECLINED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    // 送出邀請的帳號（users.id）/ The account that sent it
    @Column(name = "requester_user_id", nullable = false)
    public Long requesterUserId;

    // 收到邀請的帳號（users.id）/ The account that received it
    @Column(name = "target_user_id", nullable = false)
    public Long targetUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Status status;

    @Column(nullable = false)
    public LocalDateTime createdAt;

    // 接受或拒絕的時間 / When it was accepted or declined
    public LocalDateTime respondedAt;

    protected FriendRequest() {
    }

    public FriendRequest(Long requesterUserId, Long targetUserId) {
        this.requesterUserId = requesterUserId;
        this.targetUserId = targetUserId;
        this.status = Status.PENDING;
        this.createdAt = LocalDateTime.now();
    }
}

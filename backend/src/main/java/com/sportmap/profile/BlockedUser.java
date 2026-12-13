package com.sportmap.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 封鎖名單：userId 封鎖了 blockedUserId。雙方互相看不到個人頁、動態、排行榜。對應資料表 blocked_users。
 * Block list: userId has blocked blockedUserId. Neither sees the other's profile, feed or leaderboard entry.
 */
@Entity
@Table(name = "blocked_users",
        uniqueConstraints = @UniqueConstraint(name = "uk_block_pair", columnNames = {"userId", "blockedUserId"}))
public class BlockedUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long blockedUserId;

    @Column(nullable = false)
    private Instant createdAt;

    protected BlockedUser() {
    }

    public BlockedUser(Long userId, Long blockedUserId) {
        this.userId = userId;
        this.blockedUserId = blockedUserId;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getBlockedUserId() {
        return blockedUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

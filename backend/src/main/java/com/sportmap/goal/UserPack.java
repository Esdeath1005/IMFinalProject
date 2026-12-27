package com.sportmap.goal;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 某人開始的一個主題包，每人每包一筆。只算 startedAt 之後的打卡。對應資料表 user_packs。
 * A pack someone started, one row per person and pack. Only check-ins after startedAt count.
 * Maps to the user_packs table.
 */
@Entity
@Table(name = "user_packs", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "pack_id"}))
public class UserPack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pack_id", nullable = false)
    private ThemePack pack;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    // 全部任務完成的時間，還沒完成是 null / When every task was done; null until then
    private LocalDateTime completedAt;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected UserPack() {
    }

    UserPack(Long userId, ThemePack pack, LocalDateTime startedAt) {
        this.userId = userId;
        this.pack = pack;
        this.startedAt = startedAt;
    }

    /** 記下完成時間 / Record when it was completed */
    void complete(LocalDateTime at) {
        this.completedAt = at;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public ThemePack getPack() { return pack; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}

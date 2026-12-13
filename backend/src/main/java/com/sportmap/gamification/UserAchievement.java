package com.sportmap.gamification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 某人拿到的一枚徽章。拿到就不會被收回（之後刪掉打卡也一樣）。對應資料表 user_achievements。
 * A badge someone earned. Once earned it stays, even if a check-in is deleted later.
 * Maps to the user_achievements table.
 */
@Entity
@Table(name = "user_achievements")
public class UserAchievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // achievements.code
    @Column(nullable = false, length = 40)
    private String achievementCode;

    // 完成條件的那次打卡的時間 / Time of the check-in that completed the condition
    @Column(nullable = false)
    private LocalDateTime unlockedAt;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected UserAchievement() {
    }

    public UserAchievement(Long userId, String achievementCode, LocalDateTime unlockedAt) {
        this.userId = userId;
        this.achievementCode = achievementCode;
        this.unlockedAt = unlockedAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getAchievementCode() { return achievementCode; }
    public LocalDateTime getUnlockedAt() { return unlockedAt; }
}

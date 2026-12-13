package com.sportmap.gamification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 某人擁有的稱號；equipped＝目前使用中（每人最多一個）。對應資料表 user_titles。
 * A title someone owns; equipped = currently shown (at most one per user). Maps to the user_titles table.
 */
@Entity
@Table(name = "user_titles")
public class UserTitle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // titles.code
    @Column(nullable = false, length = 40)
    private String titleCode;

    @Column(nullable = false)
    private LocalDateTime unlockedAt;

    // 使用中 / Currently equipped
    @Column(nullable = false)
    private boolean equipped;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected UserTitle() {
    }

    public UserTitle(Long userId, String titleCode, LocalDateTime unlockedAt) {
        this.userId = userId;
        this.titleCode = titleCode;
        this.unlockedAt = unlockedAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTitleCode() { return titleCode; }
    public LocalDateTime getUnlockedAt() { return unlockedAt; }
    public boolean isEquipped() { return equipped; }

    public void setEquipped(boolean equipped) {
        this.equipped = equipped;
    }
}

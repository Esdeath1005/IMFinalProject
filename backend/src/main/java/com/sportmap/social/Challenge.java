package com.sportmap.social;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 團體挑戰：成員合力達成一個目標。對應資料表 challenges。
 * 進度不存在資料表裡，每次都從 activity_records 即時算出來。
 *
 * A group challenge: members reach one goal together. Maps to the challenges table.
 * Progress is not stored; it is computed from activity_records on every request.
 */
@Entity
@Table(name = "challenges")
public class Challenge {

    /** 目標類型 / Goal type */
    public enum Type {
        PLACES,    // 合力點亮幾個地點（同一地點只算第一次）/ Distinct places lit, first visit only
        DISTANCE,  // 合計距離（公里）/ Total distance in km
        COUNTIES   // 合力點亮幾個縣市 / Distinct counties lit
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 60)
    public String title;

    // 範圍，例如「週末登山社」「好友圈」「全站活動」/ Scope label
    @Column(nullable = false, length = 30)
    public String scopeLabel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Type type;

    @Column(nullable = false)
    public int target;

    @Column(nullable = false)
    public LocalDate startDate;

    @Column(nullable = false)
    public LocalDate endDate;

    // 主挑戰（社群動態最上面那張卡）/ The featured challenge shown at the top of the feed
    @Column(nullable = false)
    public boolean featured;

    // 達標獎勵，例如「同心協力徽章」與稀有度 / Reward badge and its rarity
    @Column(length = 30)
    public String rewardName;

    @Column(length = 10)
    public String rewardRarity;

    // 說明（還沒加入時顯示）/ Pitch shown before joining
    @Column(length = 60)
    public String pitch;

    protected Challenge() {
    }

    public Challenge(String title, String scopeLabel, Type type, int target, LocalDate startDate, LocalDate endDate) {
        this.title = title;
        this.scopeLabel = scopeLabel;
        this.type = type;
        this.target = target;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}

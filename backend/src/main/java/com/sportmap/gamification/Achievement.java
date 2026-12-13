package com.sportmap.gamification;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 徽章的定義（功能 #15、#16），不是某人拿到的徽章（那是 UserAchievement）。內容由 GamificationSeeder 寫入。
 * 對應資料表 achievements。
 *
 * A badge definition (features #15, #16), not a badge someone earned (that is UserAchievement).
 * Written by GamificationSeeder. Maps to the achievements table.
 */
@Entity
@Table(name = "achievements")
public class Achievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 不會變的代碼，例如 BAIYUE_FIRST；user_achievements 用它對應 / Stable code; user_achievements refers to it
    @Column(nullable = false, unique = true, length = 40)
    private String code;

    // 名稱，例如「百岳初登」/ Name
    @Column(nullable = false, length = 20)
    private String name;

    // 怎麼拿到，例如「登上第一座百岳」/ How to earn it
    @Column(nullable = false, length = 100)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Rarity rarity;

    // App 圖示代碼（pin、mountain、snow…），App 對應到 drawable / Icon key the app maps to a drawable
    @Column(nullable = false, length = 20)
    private String icon;

    // 顯示順序 / Display order
    private int sortOrder;

    @Embedded
    private Rule rule;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Achievement() {
    }

    public Achievement(String code) {
        this.code = code;
    }

    /** 寫入定義（新增或更新都用這個）/ Set the definition (used for both insert and update) */
    public Achievement define(String name, String description, Rarity rarity, String icon, int sortOrder, Rule rule) {
        this.name = name;
        this.description = description;
        this.rarity = rarity;
        this.icon = icon;
        this.sortOrder = sortOrder;
        this.rule = rule;
        return this;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Rarity getRarity() { return rarity; }
    public String getIcon() { return icon; }
    public int getSortOrder() { return sortOrder; }
    public Rule getRule() { return rule; }
}

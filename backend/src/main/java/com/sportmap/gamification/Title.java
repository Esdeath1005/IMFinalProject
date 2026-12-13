package com.sportmap.gamification;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 稱號的定義（功能 #18）。內容由 GamificationSeeder 寫入。對應資料表 titles。
 * A title definition (feature #18). Written by GamificationSeeder. Maps to the titles table.
 */
@Entity
@Table(name = "titles")
public class Title {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 不會變的代碼；user_titles 用它對應 / Stable code; user_titles refers to it
    @Column(nullable = false, unique = true, length = 40)
    private String code;

    // 稱號，例如「北台灣山友」/ Title text
    @Column(nullable = false, length = 20)
    private String name;

    // 解鎖條件的說明（condition 是 MySQL 保留字，所以叫 condition_text）
    // Unlock condition text (condition is a MySQL reserved word, hence condition_text)
    @Column(name = "condition_text", nullable = false, length = 100)
    private String conditionText;

    private int sortOrder;

    @Embedded
    private Rule rule;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Title() {
    }

    public Title(String code) {
        this.code = code;
    }

    public Title define(String name, String conditionText, int sortOrder, Rule rule) {
        this.name = name;
        this.conditionText = conditionText;
        this.sortOrder = sortOrder;
        this.rule = rule;
        return this;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getConditionText() { return conditionText; }
    public int getSortOrder() { return sortOrder; }
    public Rule getRule() { return rule; }
}

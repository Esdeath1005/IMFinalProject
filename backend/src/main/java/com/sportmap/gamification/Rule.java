package com.sportmap.gamification;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import com.sportmap.place.SportType;

/**
 * 解鎖條件，徽章和稱號共用。篩選欄位是 null 就代表不限。
 * An unlock condition shared by badges and titles. A null filter means "any".
 *
 * 例 / Examples:
 * - 百岳初登：BAIYUE, target 1
 * - 雪季限定（季節限定 #20）：CHECKINS, months "12,1,2", minElevation 3000, target 1
 * - 晨跑達人：CHECKINS, sport RUN, hourFrom 4, hourTo 7, target 20
 */
@Embeddable
public class Rule {

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", length = 20)
    private RuleType ruleType;

    // 目標數字 / Target number
    private int target;

    // 只算這種運動 / Only this sport
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private SportType sport;

    // 只算這個地區（Counties.NORTH 等）/ Only this region (Counties.NORTH etc.)
    @Column(length = 10)
    private String region;

    // 只算這些月份，逗號分隔，例如 "12,1,2" / Only these months, comma separated
    @Column(length = 40)
    private String months;

    // 地點海拔至少幾公尺 / Place elevation at least this many meters
    private Integer minElevation;

    // 開始時間在 hourFrom 點（含）到 hourTo 點（不含）之間；hourFrom 比較大代表跨過半夜，例如 18 到 4
    // Start hour from hourFrom (inclusive) to hourTo (exclusive); hourFrom > hourTo wraps past midnight, e.g. 18 to 4
    private Integer hourFrom;
    private Integer hourTo;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Rule() {
    }

    public Rule(RuleType ruleType, int target) {
        this.ruleType = ruleType;
        this.target = target;
    }

    public Rule sport(SportType sport) {
        this.sport = sport;
        return this;
    }

    public Rule region(String region) {
        this.region = region;
        return this;
    }

    public Rule months(String months) {
        this.months = months;
        return this;
    }

    public Rule minElevation(int meters) {
        this.minElevation = meters;
        return this;
    }

    public Rule hours(int from, int to) {
        this.hourFrom = from;
        this.hourTo = to;
        return this;
    }

    public RuleType getRuleType() { return ruleType; }
    public int getTarget() { return target; }
    public SportType getSport() { return sport; }
    public String getRegion() { return region; }
    public String getMonths() { return months; }
    public Integer getMinElevation() { return minElevation; }
    public Integer getHourFrom() { return hourFrom; }
    public Integer getHourTo() { return hourTo; }
}

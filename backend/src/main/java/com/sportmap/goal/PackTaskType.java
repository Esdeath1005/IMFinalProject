package com.sportmap.goal;

import com.sportmap.gamification.RuleType;

/**
 * 主題包任務要數什麼。除了 GROUP_JOIN，其他都交給第 4 份的 RuleEvaluator 計算。
 * What a pack task counts. Everything except GROUP_JOIN is worked out by share 4's RuleEvaluator.
 */
public enum PackTaskType {
    CHECKINS(RuleType.CHECKINS, "次"),        // 打卡次數 / check-ins
    PLACES(RuleType.PLACES, "個地點"),            // 不同地點數 / distinct places
    BAIYUE(RuleType.BAIYUE, "座"),            // 不同百岳數 / distinct 100-peaks summits
    COUNTIES(RuleType.COUNTIES, "個縣市"),        // 不同縣市數 / distinct counties
    SPORTS(RuleType.SPORTS, "種"),            // 不同運動數 / distinct sports
    DISTANCE_KM(RuleType.DISTANCE_KM, "km"),  // 累積公里 / total km
    CLIMB_M(RuleType.CLIMB_M, "m"),          // 累積爬升公尺 / total climb in meters
    GROUP_JOIN(null, "次");                   // 參加揪團次數（第 5 份提供）/ group outings joined (from share 5)

    private final RuleType ruleType;
    private final String unit;

    PackTaskType(RuleType ruleType, String unit) {
        this.ruleType = ruleType;
        this.unit = unit;
    }

    /** 數字後面的單位，App 直接顯示 / Unit shown after the number in the app */
    public String unit() {
        return unit;
    }

    /** 對應的 RuleType；GROUP_JOIN 是 null / Matching RuleType; null for GROUP_JOIN */
    public RuleType ruleType() {
        return ruleType;
    }
}

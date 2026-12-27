package com.sportmap.goal;

import java.util.List;

import com.sportmap.gamification.Rarity;
import com.sportmap.gamification.Rule;
import com.sportmap.gamification.RuleType;
import com.sportmap.place.SportType;

/**
 * 一個主題包檔案（resources/data/packs/代碼.json）的內容，欄位名稱和 JSON 相同。
 * The contents of one pack file (resources/data/packs/code.json); field names match the JSON.
 */
public record PackFile(String code, int version, String name, String audience, String story, String designer,
                       String icon, List<Task> tasks, Badge badge, List<ExtraBadge> extraBadges) {

    public PackFile {
        // 沒寫就當成空清單 / Missing lists become empty
        tasks = tasks == null ? List.of() : tasks;
        extraBadges = extraBadges == null ? List.of() : extraBadges;
    }

    /** 一個任務；篩選欄位是 null 代表不限 / One task; a null filter means "any" */
    public record Task(String title, String hint, PackTaskType type, int target, SportType sport, String region,
                       String months, Integer minElevation, Integer hourFrom, Integer hourTo, List<String> places,
                       List<Integer> weekdays, String difficulty, boolean perWeek) {

        public Task {
            places = places == null ? List.of() : places;
            weekdays = weekdays == null ? List.of() : weekdays;
        }
    }

    /** 完成全部任務拿到的專屬徽章 / The badge for finishing every task */
    public record Badge(String code, String name, String description, Rarity rarity, String icon) {
    }

    /** 設計者自創的一般徽章 / An ordinary badge made up by the designer */
    public record ExtraBadge(String code, String name, String description, Rarity rarity, String icon,
                             Condition rule) {
    }

    /** 一般徽章的條件，只能用 gamification.Rule 有的欄位 / An ordinary badge's condition: only gamification.Rule fields */
    public record Condition(RuleType type, int target, SportType sport, String region, String months,
                            Integer minElevation, Integer hourFrom, Integer hourTo) {

        /** 轉成第 4 份用的 Rule / Convert to share 4's Rule */
        public Rule toRule() {
            Rule rule = new Rule(type, target).sport(sport).region(region).months(months);
            if (minElevation != null) {
                rule.minElevation(minElevation);
            }
            if (hourFrom != null && hourTo != null) {
                rule.hours(hourFrom, hourTo);
            }
            return rule;
        }
    }
}

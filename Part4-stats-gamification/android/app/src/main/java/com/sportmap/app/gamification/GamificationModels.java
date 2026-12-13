package com.sportmap.app.gamification;

import java.util.List;

/**
 * 遊戲化 API 的資料格式，欄位名稱必須和後端 GamificationViews 一樣。
 * Data formats of the gamification API; field names must match the backend GamificationViews exactly.
 */
public final class GamificationModels {

    private GamificationModels() {
    }

    /** 一枚徽章與進度 / One badge with progress */
    public static class Badge {
        public String code;
        public String name;          // 百岳初登
        public String description;   // 登上第一座百岳
        public String rarity;        // COMMON、RARE、EPIC、LEGENDARY
        public String rarityLabel;   // 普通、稀有、史詩、傳說
        public String icon;          // pin、mountain、snow…
        public int current;
        public int target;
        public boolean earned;
        public String unlockedAt;    // 2026-01-13T07:45:00，沒拿到是 null / null if not earned

        public Badge() {
        }

        Badge(String name, String rarityLabel, String icon, int current, int target) {
            this.name = name;
            this.rarityLabel = rarityLabel;
            this.icon = icon;
            this.current = current;
            this.target = target;
            this.earned = current >= target;
        }
    }

    /** GET /api/achievements */
    public static class Achievements {
        public int earned;
        public int total;
        public List<Badge> badges;
    }

    /** 集章冊的一格 / One stamp-book cell */
    public static class Stamp {
        public String county;      // 台北市
        public String label;       // 台北
        public String region;      // NORTH…
        public boolean stamped;
        public String stampedAt;   // 2025-03-02T06:15:00
        public String placeName;   // 在哪裡蓋到的 / where it was earned

        public Stamp() {
        }

        Stamp(String label, String stampedAt) {
            this.label = label;
            this.stamped = stampedAt != null;
            this.stampedAt = stampedAt;
        }
    }

    /** GET /api/stamps */
    public static class Stamps {
        public int stamped;
        public int total;
        public List<Stamp> stamps;
    }

    /** 一個稱號 / One title */
    public static class Title {
        public String code;
        public String name;
        public String condition;
        public boolean owned;
        public boolean equipped;
        public int current;
        public int target;
        public String unlockedAt;

        public Title() {
        }

        Title(String code, String name, String condition, boolean owned, boolean equipped) {
            this.code = code;
            this.name = name;
            this.condition = condition;
            this.owned = owned;
            this.equipped = equipped;
        }
    }

    /** GET /api/titles */
    public static class Titles {
        public int owned;
        public int total;
        public String equipped;    // 使用中的稱號名稱 / name of the equipped title
        public List<Title> titles;
    }

    /** PUT /api/me/title 的 body / Body of PUT /api/me/title */
    public static class EquipRequest {
        public String code;

        public EquipRequest(String code) {
            this.code = code;
        }
    }
}

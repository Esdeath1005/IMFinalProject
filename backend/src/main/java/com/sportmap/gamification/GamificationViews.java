package com.sportmap.gamification;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 遊戲化 API 回傳的格式。App 的 gamification/GamificationModels 欄位名稱要一樣。
 * Response formats of the gamification API; the app's gamification/GamificationModels use the same field names.
 */
public final class GamificationViews {

    private GamificationViews() {
    }

    /**
     * 一枚徽章與我的進度 / One badge and my progress.
     *
     * @param rarity      COMMON、RARE、EPIC、LEGENDARY
     * @param rarityLabel 普通、稀有、史詩、傳說
     * @param icon        圖示代碼 / icon key
     * @param earned      已獲得 / earned
     * @param unlockedAt  獲得時間，沒獲得是 null / when earned, null if not
     */
    public record BadgeView(String code, String name, String description, String rarity, String rarityLabel,
                            String icon, int current, int target, boolean earned, LocalDateTime unlockedAt) {
    }

    /** GET /api/achievements */
    public record AchievementsView(int earned, int total, List<BadgeView> badges) {
    }

    /**
     * 集章冊上的一格 / One stamp-book cell.
     *
     * @param county    縣市全名 / full county name
     * @param label     短名稱，例如「台北」/ short label, e.g. 台北
     * @param region    NORTH、CENTRAL、SOUTH、EAST、ISLANDS
     * @param stamped   已蓋章 / stamped
     * @param stampedAt 蓋章時間 / when stamped
     * @param placeName 在哪裡蓋到的 / where it was earned
     */
    public record StampView(String county, String label, String region, boolean stamped, LocalDateTime stampedAt,
                            String placeName) {
    }

    /** GET /api/stamps */
    public record StampsView(int stamped, int total, List<StampView> stamps) {
    }

    /**
     * 一個稱號 / One title.
     *
     * @param condition 解鎖條件說明 / unlock condition text
     * @param owned     已擁有 / owned
     * @param equipped  使用中 / equipped
     */
    public record TitleView(String code, String name, String condition, boolean owned, boolean equipped,
                            int current, int target, LocalDateTime unlockedAt) {
    }

    /** GET /api/titles；equipped 是使用中的稱號名稱，沒有是 null / equipped is the current title's name or null */
    public record TitlesView(int owned, int total, String equipped, List<TitleView> titles) {
    }

    /**
     * 這次檢查新解鎖的東西，給打卡結果畫面顯示「獲得新徽章」。
     * What this check newly unlocked, for the check-in result screen's "new badge" message.
     */
    public record UnlockedView(List<BadgeView> badges, List<StampView> stamps, List<TitleView> titles) {
    }
}

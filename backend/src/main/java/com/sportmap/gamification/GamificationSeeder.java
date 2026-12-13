package com.sportmap.gamification;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.place.SportType;

/**
 * 寫入徽章與稱號的定義。每次啟動都依代碼新增或更新，所以改這裡的文字或條件，重開後端就生效。
 * 已經拿到的徽章不會因為改條件而消失。
 *
 * Writes the badge and title definitions. Every start inserts or updates them by code, so changing text or
 * conditions here takes effect after a backend restart. Badges already earned are kept.
 */
@Component
@Order(3)
public class GamificationSeeder implements CommandLineRunner {

    private final AchievementRepository achievementRepository;
    private final TitleRepository titleRepository;

    public GamificationSeeder(AchievementRepository achievementRepository, TitleRepository titleRepository) {
        this.achievementRepository = achievementRepository;
        this.titleRepository = titleRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (Achievement a : badges()) {
            Achievement row = achievementRepository.findByCode(a.getCode()).orElseGet(() -> new Achievement(a.getCode()));
            achievementRepository.save(row.define(a.getName(), a.getDescription(), a.getRarity(), a.getIcon(),
                    a.getSortOrder(), a.getRule()));
        }
        for (Title t : titles()) {
            Title row = titleRepository.findByCode(t.getCode()).orElseGet(() -> new Title(t.getCode()));
            titleRepository.save(row.define(t.getName(), t.getConditionText(), t.getSortOrder(), t.getRule()));
        }
    }

    /**
     * 徽章：代碼、名稱、說明、稀有度、圖示、條件。稀有以上只算已驗證打卡（見 Rarity）。
     * 季節限定（#20）是有 months 的條件：雪季限定、夏日浪人。
     *
     * Badges: code, name, description, rarity, icon, condition. Rare and above count verified check-ins only
     * (see Rarity). Seasonal badges (#20) are the ones with months: 雪季限定 and 夏日浪人.
     */
    static List<Achievement> badges() {
        return List.of(
                badge(1, "FIRST_LIGHT", "初次點亮", "完成第一次打卡", Rarity.COMMON, "pin",
                        new Rule(RuleType.CHECKINS, 1)),
                badge(2, "BAIYUE_FIRST", "百岳初登", "登上第一座百岳", Rarity.RARE, "mountain",
                        new Rule(RuleType.BAIYUE, 1)),
                badge(3, "SNOW_SEASON", "雪季限定", "12～2 月在海拔 3000 m 以上打卡", Rarity.EPIC, "snow",
                        new Rule(RuleType.CHECKINS, 1).months("12,1,2").minElevation(3000)),
                badge(4, "NIGHT_OWL", "夜行者", "晚上 6 點後出發的運動打卡 3 次", Rarity.COMMON, "moon",
                        new Rule(RuleType.CHECKINS, 3).hours(18, 4)),
                badge(5, "NORTH_MASTER", "北部制霸", "在北部點亮 10 個地點", Rarity.RARE, "star",
                        new Rule(RuleType.PLACES, 10).region(Counties.NORTH)),
                badge(6, "ROUND_ISLAND", "環島騎士", "自行車點亮 12 個地點", Rarity.LEGENDARY, "bike",
                        new Rule(RuleType.PLACES, 12).sport(SportType.BIKE)),
                badge(7, "OCEAN_CHILD", "海洋之子", "水上運動點亮 5 個地點", Rarity.RARE, "wave",
                        new Rule(RuleType.PLACES, 5).sport(SportType.WATER)),
                badge(8, "MORNING_RUNNER", "晨跑達人", "早上 7 點前路跑打卡 20 次", Rarity.COMMON, "sun",
                        new Rule(RuleType.CHECKINS, 20).sport(SportType.RUN).hours(4, 7)),
                badge(9, "COUNTY_TRAVELER", "縣市旅人", "在全部 22 個縣市打卡", Rarity.EPIC, "pin",
                        new Rule(RuleType.COUNTIES, 22)),
                badge(10, "TEN_TRIPS", "十次出發", "打卡 10 次", Rarity.COMMON, "flag",
                        new Rule(RuleType.CHECKINS, 10)),
                badge(11, "ALL_FOUR", "四項全能", "四種運動都打過卡", Rarity.RARE, "target",
                        new Rule(RuleType.SPORTS, 4)),
                badge(12, "SUMMER_WAVES", "夏日浪人", "6～8 月水上運動打卡 5 次", Rarity.COMMON, "wave",
                        new Rule(RuleType.CHECKINS, 5).sport(SportType.WATER).months("6,7,8")),
                badge(13, "RUN_300", "三百公里跑者", "路跑累積 300 km", Rarity.RARE, "run",
                        new Rule(RuleType.DISTANCE_KM, 300).sport(SportType.RUN)),
                badge(14, "EAST_COAST", "後山旅人", "在花蓮、台東點亮 5 個地點", Rarity.RARE, "route",
                        new Rule(RuleType.PLACES, 5).region(Counties.EAST)),
                badge(15, "BAIYUE_THREE", "百岳收藏家", "登上 3 座百岳", Rarity.EPIC, "mountain",
                        new Rule(RuleType.BAIYUE, 3)),
                badge(16, "BIKE_2000", "兩千里騎士", "自行車累積 2,000 km", Rarity.EPIC, "bike",
                        new Rule(RuleType.DISTANCE_KM, 2000).sport(SportType.BIKE)),
                badge(17, "EVEREST", "聖母峰高度", "登山累積爬升 8,848 m", Rarity.LEGENDARY, "mountain",
                        new Rule(RuleType.CLIMB_M, 8848).sport(SportType.HIKE)),
                badge(18, "HUNDRED", "百次足跡", "打卡 100 次", Rarity.EPIC, "flag",
                        new Rule(RuleType.CHECKINS, 100)));
    }

    /**
     * 稱號：代碼、稱號、條件說明、條件。前 5 個的名稱、說明和順序照 UI 原型（畫面 4）。
     * Titles: code, title, condition text, condition. The first five follow the UI prototype (screen 4).
     */
    static List<Title> titles() {
        return List.of(
                title(1, "NORTH_HIKER", "北台灣山友", "在北部登山點亮 5 個地點",
                        new Rule(RuleType.PLACES, 5).sport(SportType.HIKE).region(Counties.NORTH)),
                title(2, "SNOW_WALKER", "雪地行者", "雪季在 3000 m 以上打卡",
                        new Rule(RuleType.CHECKINS, 1).months("12,1,2").minElevation(3000)),
                title(3, "DAWN_RUNNER", "破曉跑者", "清晨 6 點前路跑打卡 10 次",
                        new Rule(RuleType.CHECKINS, 10).sport(SportType.RUN).hours(4, 6)),
                title(4, "ISLAND_RIDER", "環島騎士", "自行車點亮東西部各 6 個地點",
                        new Rule(RuleType.EAST_WEST, 6).sport(SportType.BIKE)),
                title(5, "SOUTH_SEA", "南方海人", "在南部水上運動打卡 5 次",
                        new Rule(RuleType.CHECKINS, 5).sport(SportType.WATER).region(Counties.SOUTH)),
                title(6, "CITY_RUNNER", "城市跑者", "路跑打卡 30 次",
                        new Rule(RuleType.CHECKINS, 30).sport(SportType.RUN)),
                title(7, "ALL_ROUNDER", "全能運動家", "四種運動各打卡 5 次",
                        new Rule(RuleType.SPORTS_EACH, 5)),
                title(8, "PEAK_HUNTER", "百岳獵人", "登上 3 座百岳",
                        new Rule(RuleType.BAIYUE, 3)));
    }

    private static Achievement badge(int order, String code, String name, String description, Rarity rarity,
                                     String icon, Rule rule) {
        return new Achievement(code).define(name, description, rarity, icon, order, rule);
    }

    private static Title title(int order, String code, String name, String condition, Rule rule) {
        return new Title(code).define(name, condition, order, rule);
    }
}

package com.sportmap.app.map;

import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.gamification.GamificationModels.Badge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 徽章地圖的示範資料（與 UI 原型相同的六枚徽章），連不到後端、沒登入或第 4 份的 API 還沒好時用，畫面會標「示範資料」。
 * 真正的規則在後端，這裡只是固定內容，不要拿來計算使用者的進度。
 *
 * Demo data for the badge map (the prototype's six badges), used offline, signed out, or until share 4's API exists;
 * the screen labels it 示範資料. The real rules live in the backend; never use this to compute a user's progress.
 */
final class BadgeMapDemo {

    private static final Set<String> LIT = new HashSet<>(Arrays.asList("合歡山主峰", "七星山", "大佳河濱路跑", "日月潭環湖",
            "太魯閣峽谷", "和平島海水浴池", "基隆山", "淡水金色水岸自行車道", "十七公里海岸線", "抹茶山聖母步道", "砂卡礑步道"));
    private static final Set<String> NORTH = new HashSet<>(Arrays.asList("基隆市", "台北市", "新北市", "桃園市", "新竹市", "新竹縣", "宜蘭縣"));
    private static final Set<String> EAST = new HashSet<>(Arrays.asList("花蓮縣", "台東縣"));

    /** 一枚示範徽章 / One demo badge */
    private static final class Demo {
        final Badge badge = new Badge();
        final BadgePlacesApi.BadgePlaces places = new BadgePlacesApi.BadgePlaces();
    }

    private BadgeMapDemo() {
    }

    static List<Badge> badges() {
        List<Badge> list = new ArrayList<>();
        for (Demo d : all()) {
            list.add(d.badge);
        }
        return list;
    }

    /** 某枚徽章的地點；不是示範的六枚就回第一枚 / A badge's places; the first badge for a code that is not among the six */
    static BadgePlacesApi.BadgePlaces places(String code) {
        List<Demo> all = all();
        for (Demo d : all) {
            if (d.places.code.equals(code)) {
                return d.places;
            }
        }
        return all.get(0).places;
    }

    /** 和某個地點有關的示範徽章，最多 2 枚；都沒有就回「任何地點都算」的 / Up to 2 demo badges for a place, else the any-place one */
    static List<Badge> forPlace(long placeId) {
        List<Badge> list = new ArrayList<>();
        Badge anyPlace = null;
        for (Demo d : all()) {
            if (d.places.anyPlace) {
                anyPlace = d.badge;
                continue;
            }
            for (BadgePlacesApi.Item item : d.places.places) {
                if (item.placeId == placeId && list.size() < 2) {
                    list.add(d.badge);
                }
            }
        }
        if (list.isEmpty()) {
            list.add(anyPlace);
        }
        return list;
    }

    private static List<Demo> all() {
        List<Demo> list = new ArrayList<>();
        list.add(demo("NORTH_MASTER", "北部制霸", "稀有", "star", "在北部點亮 10 個地點", 10, p -> NORTH.contains(p.county)));
        list.add(demo("OCEAN_CHILD", "海洋之子", "稀有", "wave", "水上運動點亮 5 個地點", 5, p -> "WATER".equals(p.sportType)));
        list.add(demo("EAST_COAST", "後山旅人", "稀有", "route", "在花蓮、台東點亮 5 個地點", 5, p -> EAST.contains(p.county)));
        list.add(demo("BAIYUE_THREE", "百岳收藏家", "史詩", "mountain", "登上 3 座百岳", 3, p -> p.baiyueRank != null));
        list.add(demo("SNOW_SEASON", "雪季限定", "史詩", "snow", "12～2 月在海拔 3000 m 以上打卡", 1,
                p -> p.elevationM != null && p.elevationM >= 3000));
        list.add(demo("NIGHT_OWL", "夜行者", "普通", "moon", "晚上 6 點後出發的運動打卡 3 次", 3, null));
        return list;
    }

    // related 是 null 代表任何地點都算（示範成已獲得）/ A null related means any place counts, shown as earned
    private static Demo demo(String code, String name, String rarity, String icon, String description, int target,
                             Predicate<Place> related) {
        Demo d = new Demo();
        List<BadgePlacesApi.Item> items = new ArrayList<>();
        int lit = 0;
        for (Place p : DemoData.places()) {
            if (related == null || related.test(p)) {
                boolean on = LIT.contains(p.name);
                items.add(new BadgePlacesApi.Item(p.id, on));
                lit += on ? 1 : 0;
            }
        }
        BadgePlacesApi.BadgePlaces b = d.places;
        b.code = d.badge.code = code;
        b.name = d.badge.name = name;
        b.description = d.badge.description = description;
        b.rarityLabel = d.badge.rarityLabel = rarity;
        d.badge.icon = icon;
        b.target = d.badge.target = target;
        b.current = d.badge.current = related == null ? target : Math.min(target, lit);
        b.earned = d.badge.earned = b.current >= target;
        b.anyPlace = related == null;
        b.unit = related == null || target == 1 ? "次" : "個地點";
        b.places = items;
        return d;
    }
}

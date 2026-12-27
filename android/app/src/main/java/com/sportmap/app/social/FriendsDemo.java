package com.sportmap.app.social;

import java.util.ArrayList;
import java.util.List;

import com.sportmap.app.social.api.SocialModels.BadgeView;
import com.sportmap.app.social.api.SocialModels.FriendView;
import com.sportmap.app.social.api.SocialModels.PersonView;
import com.sportmap.app.social.api.SocialModels.RequestView;

/**
 * 第二輪連不到後端時用的示範資料（和 UI 原型畫面 35、36 相同）。
 * Round-2 demo data used when the backend is unreachable (same as prototype screens 35 and 36).
 */
final class FriendsDemo {

    private FriendsDemo() {
    }

    /**
     * 主題包代碼 → 顯示名稱，和 data/packs/ 裡的名稱一樣（date、office 還沒有人認領）。
     * Theme pack code to display name, matching data/packs/ (nobody has claimed date or office yet).
     */
    static final String[] PACK_CODES = {"friends", "body", "date", "senior", "office", "relax"};
    static final String[] PACK_NAMES = {"揪團交朋友", "體態鍛鍊", "約會", "早安慢慢行", "下班動一動", "慢下來充電"};

    static String packName(String code) {
        for (int i = 0; i < PACK_CODES.length; i++) {
            if (PACK_CODES[i].equals(code)) {
                return PACK_NAMES[i];
            }
        }
        return code;
    }

    // 有帳號的示範好友（和後端 DemoFriendSeeder 相同）/ Demo friends with accounts, as in the backend seeder
    static List<FriendView> friends() {
        List<FriendView> list = new ArrayList<>();
        list.add(new FriendView("阿哲", "#8E5BB5", "zhe_run"));
        list.add(new FriendView("小美", "#2F6DA8", "mei_sea"));
        list.add(new FriendView("大熊", "#A85F32", "bear_hike"));
        return list;
    }

    /** 示範好友的使用者名稱（沒有帳號是 null）/ User name of a demo friend, null without an account */
    static String usernameOf(String name) {
        for (FriendView f : friends()) {
            if (f.name.equals(name)) {
                return f.username;
            }
        }
        return null;
    }

    static List<PersonView> search(String q) {
        List<PersonView> all = new ArrayList<>();
        all.add(new PersonView("rain_run", "小雨", 2, true, "NONE"));
        all.add(new PersonView("river_ogawa", "河岸小川", 3, true, "NONE"));
        all.add(new PersonView("shan_shan", "山山", 1, true, "NONE"));
        all.add(new PersonView("sea_hai", "阿海", 0, false, "NONE"));
        all.add(new PersonView("zhe_run", "阿哲", 4, false, "FRIEND"));
        List<PersonView> hits = new ArrayList<>();
        for (PersonView p : all) {
            if (p.username.contains(q.toLowerCase())) {
                hits.add(p);
            }
        }
        return hits;
    }

    static List<PersonView> suggestions() {
        List<PersonView> list = new ArrayList<>();
        list.add(new PersonView("river_ogawa", "河岸小川", 3, true, "NONE"));
        list.add(new PersonView("rain_run", "小雨", 2, true, "NONE"));
        list.add(new PersonView("shan_shan", "山山", 1, true, "NONE"));
        return list;
    }

    static List<RequestView> received() {
        List<RequestView> list = new ArrayList<>();
        list.add(new RequestView(1, "ade_bike", "阿德", 1, "昨天"));
        return list;
    }

    // ---------- 獎章 / Badges ----------

    // 名稱、說明、稀有度、圖示 / Name, description, rarity, icon
    private static final String[][] BADGES = {
            {"FIRST_LIGHT", "初次點亮", "完成第一次打卡", "普通", "flag"},
            {"BAIYUE_FIRST", "百岳初登", "登上第一座百岳", "稀有", "mountain"},
            {"SNOW_SEASON", "雪季限定", "12～2 月在海拔 3,000 公尺以上打卡", "史詩", "snow"},
            {"NIGHT_OWL", "夜行者", "晚上 6 點後出發的運動打卡 3 次", "普通", "moon"},
            {"NORTH_MASTER", "北部制霸", "在北部點亮 10 個地點", "稀有", "pin"},
            {"OCEAN_CHILD", "海洋之子", "水上運動點亮 5 個地點", "稀有", "wave"},
            {"MORNING_RUNNER", "晨跑達人", "早上 7 點前路跑打卡 20 次", "史詩", "run"},
            {"TEN_TRIPS", "十次出發", "打卡 10 次", "普通", "target"},
            {"EAST_COAST", "後山旅人", "在花蓮、台東點亮 5 個地點", "稀有", "route"},
            {"BAIYUE_THREE", "百岳收藏家", "登上 3 座百岳", "史詩", "mountain"},
    };

    /** 示範：朋友（阿哲、小美）的已獲得徽章 / Demo: a friend's earned badges */
    static List<BadgeView> friendBadges(String username) {
        boolean[] earned = "mei_sea".equals(username)
                ? new boolean[]{true, false, false, true, true, true, false, true, false, false}
                : new boolean[]{true, true, false, true, true, false, true, true, true, false};
        List<BadgeView> list = new ArrayList<>();
        for (int i = 0; i < BADGES.length; i++) {
            if (earned[i]) {
                list.add(badge(i, true));
            }
        }
        return list;
    }

    /** 示範：我的徽章（含還沒拿到的）/ Demo: my badges, including ones not earned yet */
    static List<BadgeView> myBadges() {
        boolean[] earned = {true, false, false, true, false, true, false, true, false, false};
        List<BadgeView> list = new ArrayList<>();
        for (int i = 0; i < BADGES.length; i++) {
            BadgeView b = badge(i, earned[i]);
            b.target = 10;
            b.current = earned[i] ? 10 : 4;
            list.add(b);
        }
        return list;
    }

    private static BadgeView badge(int i, boolean earned) {
        String[] b = BADGES[i];
        return new BadgeView(b[0], b[1], b[2], b[3], b[4], earned);
    }
}

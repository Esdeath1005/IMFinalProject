package com.sportmap.app.social;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.social.api.SocialModels.ChallengeView;
import com.sportmap.app.social.api.SocialModels.CommentView;
import com.sportmap.app.social.api.SocialModels.Contribution;
import com.sportmap.app.social.api.SocialModels.GroupDetail;
import com.sportmap.app.social.api.SocialModels.GroupSummary;
import com.sportmap.app.social.api.SocialModels.InfoRow;
import com.sportmap.app.social.api.SocialModels.LeaderboardView;
import com.sportmap.app.social.api.SocialModels.MemberView;
import com.sportmap.app.social.api.SocialModels.PostView;
import com.sportmap.app.social.api.SocialModels.RankRow;

/**
 * 連不到後端時用的示範資料（與 UI 原型相同），格式和後端 API 一樣，畫面用同一段程式顯示。
 * Demo data used when the backend is unreachable (same as the UI prototype), in the same shape as the
 * backend API so the screens draw both with the same code.
 */
final class SocialDemo {

    private SocialDemo() {
    }

    static MemberView member(String name) {
        int index = java.util.Arrays.asList(DemoData.FRIENDS).indexOf(name);
        MemberView m = new MemberView(index + 1, name, String.format(Locale.US, "#%06X", DemoData.avatarColor(name) & 0xFFFFFF),
                "我".equals(name));
        m.username = FriendsDemo.usernameOf(name);   // 有帳號的示範好友 / Demo friends with an account
        return m;
    }

    // ---------- 動態 / Feed ----------

    static List<PostView> posts() {
        List<PostView> list = new ArrayList<>();
        list.add(post(1, "小美", "點亮了 玉山主峰", "3 小時前 · GPS 已驗證", "終於登頂東北亞第一高峰！風超大但值得。", "PHOTO_PEAK", 12, 3));
        PostView badge = post(2, "阿哲", "獲得新徽章", "昨天", "花了三個月，自行車東西部各點亮 6 個地點。", "BADGE", 25, 8);
        badge.badgeName = "環島騎士";
        badge.badgeNote = "傳說 · 全站只有 2% 玩家擁有";
        list.add(badge);
        PostView group = post(3, "阿哲", "發起了揪團", "昨天", "有人要一起看日出嗎？新手友善，會慢慢走。", "GROUP", 4, 2);
        group.groupId = 1L;
        group.groupTitle = "12/20 七星山日出團";
        group.groupInfo = "週日 04:30 · 小油坑停車場集合 · 已報名 6 / 10";
        list.add(group);
        list.add(post(4, "小美", "寫了日誌 墾丁南灣", "11/28", "第一次玩 SUP，跌下水三次。", "PHOTO_SEA", 9, 1));
        return list;
    }

    private static PostView post(long id, String author, String action, String when, String body, String attachment,
                                 long cheers, long comments) {
        PostView p = new PostView();
        p.id = id;
        p.author = member(author);
        p.action = action;
        p.when = when;
        p.body = body;
        p.attachment = attachment;
        p.cheers = cheers;
        p.comments = comments;
        return p;
    }

    static List<CommentView> comments() {
        List<CommentView> list = new ArrayList<>();
        list.add(new CommentView(member("阿哲"), "恭喜！下次揪我一起", "2 小時前"));
        list.add(new CommentView(member("大熊"), "照片好美", "2 小時前"));
        return list;
    }

    // ---------- 排行榜 / Leaderboard ----------

    private static final String[] METRICS = {"PLACES", "WEEK", "MONTH"};
    private static final String[] PERIODS = {"累積", "11/23–11/29", "2026 年 11 月"};
    // 每位好友：點亮地點、本週 km、本月 km（順序同 DemoData.FRIENDS）
    // Per friend: places lit, km this week, km this month (same order as DemoData.FRIENDS)
    private static final double[][] VALUES = {
            {42, 41.2, 186}, {37, 32.5, 120}, {31, 9.8, 40}, {23, 17.5, 68},
            {19, 12.0, 52}, {12, 24.0, 95}, {8, 5.2, 22}, {5, 0, 10}};

    static LeaderboardView leaderboard(int metric) {
        LeaderboardView board = new LeaderboardView();
        board.metric = METRICS[metric];
        board.period = PERIODS[metric];
        board.circleSize = DemoData.FRIENDS.length;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < DemoData.FRIENDS.length; i++) {
            order.add(i);
        }
        order.sort((a, b) -> Double.compare(VALUES[b][metric], VALUES[a][metric]));
        for (int r = 0; r < order.size(); r++) {
            RankRow row = new RankRow();
            row.rank = r + 1;
            row.member = member(DemoData.FRIENDS[order.get(r)]);
            row.value = VALUES[order.get(r)][metric];
            row.valueLabel = label(row.value, metric == 0);
            board.rows.add(row);
        }
        int me = order.indexOf(3);
        if (me == 0) {
            board.tip = "你是好友圈第 1 名，繼續保持！";
        } else {
            int ahead = order.get(me - 1);
            double gap = VALUES[ahead][metric] - VALUES[3][metric] + (metric == 0 ? 1 : 0.1);
            board.tip = "你排第 " + (me + 1) + " 名，再 " + label(gap, metric == 0) + " 就能超越" + DemoData.FRIENDS[ahead] + "。";
        }
        return board;
    }

    private static String label(double v, boolean places) {
        return places ? Math.round(v) + " 個" : String.format(Locale.US, "%.1f km", v);
    }

    // ---------- 揪團 / Group-ups ----------

    // 運動、標題、時間、集合點、難度、發起人、已報名、上限 / Sport, title, time, meeting point, level, host, joined, limit
    private static final String[][] GROUPS = {
            {"HIKE", "12/20 七星山日出團", "12/20 週日 04:30", "小油坑停車場", "新手友善", "阿哲", "6", "10"},
            {"RUN", "大佳河濱週六晨跑 10K", "12/19 週六 06:00", "大佳河濱公園入口", "配速 6 分", "小美", "9", "15"},
            {"BIKE", "日月潭環湖慢騎", "12/26 週六 08:00", "向山遊客中心", "中等", "阿凱", "12", "12"},
            {"WATER", "小琉球浮潛一日團", "1/2 週六 09:00", "東港碼頭", "需會游泳", "Mia", "3", "8"},
    };

    static List<GroupSummary> groups(String sport) {
        List<GroupSummary> list = new ArrayList<>();
        for (int i = 0; i < GROUPS.length; i++) {
            String[] g = GROUPS[i];
            if (sport != null && !sport.equals(g[0])) {
                continue;
            }
            GroupSummary s = new GroupSummary();
            s.id = i + 1;
            s.sportType = g[0];
            s.title = g[1];
            s.when = g[2];
            s.meetingPoint = g[3];
            s.level = g[4];
            s.host = member(g[5]);
            s.joined = Integer.parseInt(g[6]);
            s.maxMembers = Integer.parseInt(g[7]);
            s.full = s.joined >= s.maxMembers;
            s.packCode = i == 0 || i == 3 ? "friends" : i == 1 ? "office" : null;   // 和後端示範資料相同 / Same as the backend
            list.add(s);
        }
        return list;
    }

    static GroupDetail groupDetail() {
        GroupDetail d = new GroupDetail();
        d.id = 1;
        d.sportType = "HIKE";
        d.title = "12/20 七星山日出團";
        d.level = "新手友善";
        d.host = member("阿哲");
        d.hostGroupCount = 7;
        d.rows.add(new InfoRow("時間", "12/20 週日 04:30 集合，約 09:00 下山"));
        d.rows.add(new InfoRow("集合點", "小油坑停車場（陽明山）"));
        d.rows.add(new InfoRow("路線", "小油坑 → 七星主峰 → 東峰，來回 3.8 km"));
        d.rows.add(new InfoRow("難度", "新手友善 · 爬升約 450 m"));
        d.rows.add(new InfoRow("打卡地點", "七星山（可點亮地圖）"));
        for (String m : new String[]{"阿哲", "小美", "大熊", "小安", "阿凱", "Mia"}) {
            d.members.add(member(m));
        }
        d.maxMembers = 10;
        d.notice = "請攜帶頭燈與保暖衣物。山上清晨約 8°C，下雨會在前一天晚上 8 點通知取消。";
        d.comments.add(new CommentView(member("小美"), "可以從台北車站共乘嗎？", "昨天"));
        d.comments.add(new CommentView(member("阿哲"), "可以！我 03:40 從北車出發，還有 2 個位子。", "昨天"));
        return d;
    }

    // ---------- 團體挑戰 / Challenges ----------

    static List<ChallengeView> challenges() {
        List<ChallengeView> list = new ArrayList<>();
        ChallengeView main = challenge(1, "12 月合力點亮 30 個地點", "週末登山社", 12, "PLACES", 18, 30, "個", "剩 26 天");
        main.featured = true;
        main.joined = true;
        main.forecast = "照目前速度（每天 3.6 個），預計 12/9 就能達標。";
        main.rewardName = "同心協力徽章";
        main.rewardRarity = "稀有";
        String[][] contributions = {{"阿哲", "5"}, {"小美", "4"}, {"我", "3"}, {"大熊", "3"}, {"小安", "2"}, {"阿凱", "1"}};
        for (String[] c : contributions) {
            main.contributions.add(new Contribution(member(c[0]), Integer.parseInt(c[1])));
        }
        list.add(main);

        ChallengeView distance = challenge(2, "12 月合計移動 500 km", "好友圈", 8, "DISTANCE", 312, 500, "km", "剩 26 天");
        distance.joined = true;
        list.add(distance);

        ChallengeView sprint = challenge(3, "跨年衝刺：合力點亮 22 縣市", "全站活動", 3, "COUNTIES", 0, 22, "縣市", "12/20 開始");
        sprint.pitch = "和隊友一起在跨年前蓋滿集章冊";
        list.add(sprint);
        return list;
    }

    private static ChallengeView challenge(long id, String title, String scope, long members, String type,
                                           double current, int target, String unit, String status) {
        ChallengeView c = new ChallengeView();
        c.id = id;
        c.title = title;
        c.scopeLabel = scope;
        c.memberCount = members;
        c.type = type;
        c.current = current;
        c.target = target;
        c.unit = unit;
        c.statusLabel = status;
        c.started = !status.endsWith("開始");
        return c;
    }
}

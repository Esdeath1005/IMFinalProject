package com.sportmap.social;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.SportType;
import com.sportmap.stats.CheckinRecord;

/**
 * 啟動時放入社群的示範資料（在 PlaceSeeder 之後執行，因為要用到地點）。
 *
 * - 會員、好友、動態、揪團、挑戰：資料表是空的才放，之後在 App 上做的操作（按讚、報名、發文）都會保留。
 * - 運動紀錄：每次啟動都重新產生，日期跟著「今天」走，所以哪天開會展示，排行榜的「本週」「本月」都有資料。
 *   示範時在 App 上新增的紀錄（seed = false）不會被刪掉。
 *
 * Seeds the social demo data on start (after PlaceSeeder, since it needs places).
 * - Members, friends, posts, group-ups and challenges: only when the tables are empty, so actions taken in
 *   the app (cheers, sign-ups, posts) are kept.
 * - Activity records: regenerated on every start relative to today, so the weekly and monthly boards always
 *   have data on presentation day. Records added during a demo (seed = false) are kept.
 */
@Component
public class SocialSeeder {

    private final MemberRepository memberRepository;
    private final FriendshipRepository friendshipRepository;
    private final ActivityRecordRepository recordRepository;
    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final GroupUpRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChallengeRepository challengeRepository;
    private final ChallengeMemberRepository challengeMemberRepository;
    private final PlaceRepository placeRepository;

    private final Map<String, Member> members = new HashMap<>();

    public SocialSeeder(MemberRepository memberRepository, FriendshipRepository friendshipRepository,
                        ActivityRecordRepository recordRepository, PostRepository postRepository,
                        PostLikeRepository likeRepository, CommentRepository commentRepository,
                        GroupUpRepository groupRepository, GroupMemberRepository groupMemberRepository,
                        ChallengeRepository challengeRepository, ChallengeMemberRepository challengeMemberRepository,
                        PlaceRepository placeRepository) {
        this.memberRepository = memberRepository;
        this.friendshipRepository = friendshipRepository;
        this.recordRepository = recordRepository;
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.challengeRepository = challengeRepository;
        this.challengeMemberRepository = challengeMemberRepository;
        this.placeRepository = placeRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(1)
    @Transactional
    public void seed() {
        seedMembers();
        seedActivityRecords();
        if (groupRepository.count() == 0) {
            seedGroups();
        }
        if (postRepository.count() == 0) {
            seedPosts();
        }
        if (challengeRepository.count() == 0) {
            seedChallenges();
        }
    }

    // ---------- 會員與好友 / Members and friends ----------

    // 好友圈 8 人（含「我」），顏色與 App 的 DemoData.avatarColor 相同 / Friend circle, same colors as the app
    private static final String[][] FRIENDS = {
            {"阿哲", "#8E5BB5"}, {"小美", "#2F6DA8"}, {"大熊", "#A85F32"}, {"我", "#2F5D3A"},
            {"小安", "#5E6658"}, {"阿凱", "#D07A34"}, {"Mia", "#6E3FA0"}, {"老王", "#2E8540"}};
    // 不是好友、但會出現在揪團和社團挑戰裡的使用者 / Other users who appear in group-ups and club challenges
    private static final String[] OTHERS = {"志明", "春嬌", "阿德", "佳佳", "小陳", "阿玲", "建宏", "雅婷", "宗翰"};

    private void seedMembers() {
        for (String[] f : FRIENDS) {
            member(f[0], f[1], "我".equals(f[0]));
        }
        for (String name : OTHERS) {
            member(name, "#5E6658", false);
        }
        Member me = members.get("我");
        for (String[] f : FRIENDS) {
            Member friend = members.get(f[0]);
            if (friend != me && !friendshipRepository.existsByMemberAndFriend(me, friend)) {
                friendshipRepository.save(new Friendship(me, friend));
            }
        }
    }

    // 「我」連到示範帳號 trail@example.com（使用者 1）/ 我 is linked to the demo account (user 1)
    private void member(String name, String color, boolean me) {
        Member m = memberRepository.findByName(name).orElseGet(() -> memberRepository.save(
                new Member(name, color, me ? CurrentUser.DEMO_USER_ID : null)));
        if (me && m.userId == null) {
            m.userId = CurrentUser.DEMO_USER_ID;
        }
        members.put(name, m);
    }

    // ---------- 運動紀錄 / Activity records ----------

    /*
     * 最近的紀錄：會員、幾天前、公里、地點、是否已驗證。
     * 本週＝最近 7 天（1～6 天前），本月＝這個月（7～10 天前也算，前提是今天是 11 號以後）。
     * 大熊有一筆「補登」，用來示範補登不列入排行榜。
     *
     * Recent records: member, days ago, km, place, verified. 大熊's back-fill shows that back-fills are not ranked.
     */
    private static final Object[][] RECENT = {
            {"阿哲", 1, 20.0, "日月潭環湖", true}, {"阿哲", 3, 21.2, "東豐自行車綠廊", true},
            {"阿哲", 8, 72.0, "花東縱谷", true}, {"阿哲", 9, 40.0, "石門水庫環湖", true},
            {"阿哲", 10, 32.8, "十七公里海岸線", true},
            {"小美", 2, 5.0, "大佳河濱路跑", true}, {"小美", 4, 27.5, "愛河河畔路跑", true},
            {"小美", 7, 42.2, "台南古都馬拉松", true}, {"小美", 9, 45.3, "蘭潭環湖路跑", true},
            {"大熊", 2, 9.8, "七星山", true}, {"大熊", 1, 25.0, "雪山主峰", false},
            {"大熊", 8, 15.0, "基隆山", true}, {"大熊", 10, 15.2, "柴山", true},
            {"我", 1, 12.5, "抹茶山聖母步道", true}, {"我", 5, 5.0, "砂卡礑步道", true},
            {"我", 8, 50.5, "冬山河自行車道", true},
            {"小安", 3, 12.0, "拉拉山巨木步道", true}, {"小安", 9, 40.0, "王功漁港自行車道", true},
            {"阿凱", 2, 24.0, "旗津海岸自行車道", true}, {"阿凱", 9, 71.0, "旗津海岸自行車道", true},
            {"Mia", 4, 5.2, "小琉球浮潛", true}, {"Mia", 8, 16.8, "墾丁南灣", true},
            {"老王", 9, 10.0, "漁光島海灘", true},
    };

    // 每人累積點亮的地點數（排行榜「點亮地點」）/ Places lit per member, all time
    private static final Object[][] LIT_TOTAL = {
            {"阿哲", 30}, {"小美", 26}, {"大熊", 21}, {"我", 15}, {"小安", 12}, {"阿凱", 9}, {"Mia", 6}, {"老王", 4}};

    private void seedActivityRecords() {
        recordRepository.deleteSeeded();
        LocalDate today = LocalDate.now();
        List<Place> places = placeRepository.findAll(Sort.by("id"));
        Map<String, Place> byName = new HashMap<>();
        places.forEach(p -> byName.put(p.getName(), p));

        Map<String, Set<Long>> litByMember = new HashMap<>();
        for (Object[] r : RECENT) {
            Place p = byName.get((String) r[3]);
            if (p == null) {
                continue;   // 地點被改名時跳過，不讓啟動失敗 / Skip renamed places instead of failing
            }
            boolean verified = (Boolean) r[4];
            record((String) r[0], p, (Double) r[2], today.minusDays((Integer) r[1]).atTime(7, 30), verified);
            if (verified) {
                litByMember.computeIfAbsent((String) r[0], k -> new HashSet<>()).add(p.getId());
            }
        }

        // 較早以前的紀錄，補到每人的累積地點數 / Older records to reach each member's all-time total
        for (int i = 0; i < LIT_TOTAL.length; i++) {
            String name = (String) LIT_TOTAL[i][0];
            int target = (Integer) LIT_TOTAL[i][1];
            Set<Long> lit = litByMember.computeIfAbsent(name, k -> new HashSet<>());
            int k = 0;
            for (int j = 0; j < places.size() && lit.size() < target; j++) {
                Place p = places.get((j + i * 5) % places.size());
                if (lit.add(p.getId())) {
                    // 和統計頁同一套公里算法（登山算來回）/ Same distance rule as the stats page
                    double km = CheckinRecord.of(0, 0, p, LocalDateTime.now(), null, null, null, true).distanceKm();
                    record(name, p, km, today.minusDays(40 + k * 11L).atTime(8, 0), true);
                    k++;
                }
            }
        }
    }

    private void record(String member, Place p, double km, LocalDateTime when, boolean verified) {
        recordRepository.save(new ActivityRecord(members.get(member), p.getId(), p.getName(), p.getCounty(),
                p.getSportType(), km, when, verified, verified ? "GPS" : "MANUAL", true));
    }

    // ---------- 揪團 / Group-ups ----------

    private void seedGroups() {
        // 日期跟著第一次啟動的日子走：下個週六、週日開始，展示時一定是「接下來」的揪團
        // Dates follow the first start: from the coming weekend, so the demo always shows upcoming group-ups
        LocalDate saturday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.SATURDAY));
        GroupUp g1 = group(SportType.HIKE, "七星山日出團", saturday.plusDays(1).atTime(4, 30), "小油坑停車場",
                "新手友善", 10, "阿哲", "好友");
        g1.endNote = "約 09:00 下山";
        g1.levelNote = "爬升約 450 m";
        g1.route = "小油坑 → 七星主峰 → 東峰，來回 3.8 km";
        g1.placeName = "七星山";
        g1.description = "請攜帶頭燈與保暖衣物。山上清晨約 8°C，下雨會在前一天晚上 8 點通知取消。";
        g1.packCode = "friends";
        joinAll(groupRepository.save(g1), "阿哲", "小美", "大熊", "小安", "阿凱", "Mia");
        commentRepository.save(new Comment(null, g1, members.get("小美"), "可以從台北車站共乘嗎？", LocalDateTime.now().minusHours(20)));
        commentRepository.save(new Comment(null, g1, members.get("阿哲"), "可以！我 03:40 從北車出發，還有 2 個位子。", LocalDateTime.now().minusHours(19)));

        GroupUp g2 = group(SportType.RUN, "大佳河濱週六晨跑 10K", saturday.atTime(6, 0), "大佳河濱公園入口",
                "配速 6 分", 15, "小美", "所有人");
        g2.endNote = "約 07:30 結束";
        g2.route = "大佳河濱 → 美堤 → 折返，共 10 km";
        g2.placeName = "大佳河濱路跑";
        g2.description = "跑完一起去吃早餐，配速跟不上也沒關係，會有人陪跑。";
        g2.packCode = "office";
        joinAll(groupRepository.save(g2), "小美", "阿哲", "志明", "春嬌", "阿德", "佳佳", "小陳", "阿玲", "建宏");

        GroupUp g3 = group(SportType.BIKE, "日月潭環湖慢騎", saturday.plusDays(7).atTime(8, 0), "向山遊客中心",
                "中等", 12, "阿凱", "我的社團");
        g3.endNote = "約 12:00 結束";
        g3.route = "向山 → 伊達邵 → 水社，環湖 30 km";
        g3.placeName = "日月潭環湖";
        g3.description = "可以現場租車，請先在群組登記車型。";
        joinAll(groupRepository.save(g3), "阿凱", "阿哲", "小美", "大熊", "小安", "Mia", "老王", "志明", "春嬌", "阿德", "佳佳", "小陳");

        GroupUp g4 = group(SportType.WATER, "小琉球浮潛一日團", saturday.plusDays(14).atTime(9, 0), "東港碼頭",
                "需會游泳", 8, "Mia", "所有人");
        g4.endNote = "約 16:00 回到東港";
        g4.route = "東港搭船 → 花瓶岩 → 美人洞浮潛點";
        g4.placeName = "小琉球浮潛";
        g4.description = "浮潛裝備由店家提供，請自備防曬與毛巾。";
        g4.packCode = "friends";
        joinAll(groupRepository.save(g4), "Mia", "雅婷", "宗翰");
    }

    private GroupUp group(SportType sport, String title, LocalDateTime start, String meet, String level, int max,
                          String host, String scope) {
        return new GroupUp(sport, title, start, meet, level, max, members.get(host), scope);
    }

    private void joinAll(GroupUp g, String... names) {
        for (String n : names) {
            groupMemberRepository.save(new GroupMember(g, members.get(n)));
        }
    }

    // ---------- 動態 / Posts ----------

    private void seedPosts() {
        LocalDateTime now = LocalDateTime.now();
        Post p1 = post("小美", "點亮了 玉山主峰", "GPS 已驗證", "終於登頂東北亞第一高峰！風超大但值得。", "PHOTO_PEAK", now.minusHours(3));
        cheers(p1, "阿哲", "大熊", "小安", "阿凱", "Mia", "老王");
        comments(p1, "阿哲", "恭喜！下次揪我一起", "大熊", "照片好美", "阿凱", "風那麼大還能拍得這麼穩");

        Post p2 = post("阿哲", "獲得新徽章", null, "花了三個月，自行車東西部各點亮 6 個地點。", "BADGE", now.minusDays(1).minusHours(2));
        p2.badgeName = "環島騎士";
        p2.badgeNote = "傳說 · 全站只有 2% 玩家擁有";
        cheers(p2, "小美", "大熊", "小安", "阿凱", "Mia");
        comments(p2, "小美", "太強了吧", "老王", "什麼時候帶我騎一段");

        Post p3 = post("阿哲", "發起了揪團", null, "有人要一起看日出嗎？新手友善，會慢慢走。", "GROUP", now.minusDays(1).minusHours(4));
        p3.groupUp = groupRepository.findAll(Sort.by("id")).get(0);
        cheers(p3, "小美", "大熊", "小安", "Mia");
        comments(p3, "小安", "我要報名！");

        Post p4 = post("小美", "寫了日誌 墾丁南灣", null, "第一次玩 SUP，跌下水三次。", "PHOTO_SEA", now.minusDays(13));
        cheers(p4, "阿哲", "大熊", "阿凱");
        comments(p4, "Mia", "下次一起去！");
    }

    private Post post(String author, String action, String note, String body, String attachment, LocalDateTime at) {
        return postRepository.save(new Post(members.get(author), action, note, body, attachment, at));
    }

    private void cheers(Post p, String... names) {
        for (String n : names) {
            likeRepository.save(new PostLike(p, members.get(n)));
        }
    }

    // 參數兩兩一組：留言者、內容 / Pairs of commenter and text
    private void comments(Post p, String... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            commentRepository.save(new Comment(p, null, members.get(pairs[i]), pairs[i + 1],
                    p.createdAt.plusMinutes(20L + i * 15L)));
        }
    }

    // ---------- 團體挑戰 / Challenges ----------

    private void seedChallenges() {
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = monthStart.plusMonths(1).minusDays(1);
        int month = today.getMonthValue();

        Challenge main = new Challenge(month + " 月合力點亮 30 個地點", "週末登山社", Challenge.Type.PLACES, 30,
                monthStart, monthEnd);
        main.featured = true;
        main.rewardName = "同心協力徽章";
        main.rewardRarity = "稀有";
        main = challengeRepository.save(main);
        joinChallenge(main, "阿哲", "小美", "我", "大熊", "小安", "阿凱", "志明", "春嬌", "阿德", "佳佳", "小陳", "阿玲");

        Challenge distance = challengeRepository.save(new Challenge(month + " 月合計移動 800 km", "好友圈",
                Challenge.Type.DISTANCE, 800, monthStart, monthEnd));
        joinChallenge(distance, "阿哲", "小美", "大熊", "我", "小安", "阿凱", "Mia", "老王");

        // 跨年衝刺從 20 號開始，「我」還沒加入，示範時可以按「加入」/ Starts on the 20th; 我 has not joined yet
        LocalDate sprintStart = today.getDayOfMonth() < 20 ? today.withDayOfMonth(20) : today.plusDays(3);
        Challenge sprint = new Challenge("跨年衝刺：合力點亮 22 縣市", "全站活動", Challenge.Type.COUNTIES, 22,
                sprintStart, LocalDate.of(sprintStart.getYear() + 1, 1, 1));
        sprint.pitch = "和隊友一起在跨年前蓋滿集章冊";
        sprint.rewardName = "跨年旅人徽章";
        sprint.rewardRarity = "史詩";
        sprint = challengeRepository.save(sprint);
        joinChallenge(sprint, "阿哲", "小美", "大熊");
    }

    private void joinChallenge(Challenge c, String... names) {
        for (String n : names) {
            challengeMemberRepository.save(new ChallengeMember(c, members.get(n)));
        }
    }
}

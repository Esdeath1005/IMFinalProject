package com.sportmap.social;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.common.CurrentUser;
import com.sportmap.profile.PrivacyService;
import com.sportmap.social.SocialDtos.LeaderboardView;
import com.sportmap.social.SocialDtos.MemberView;
import com.sportmap.social.SocialDtos.RankRow;

/**
 * 好友排行榜 API（畫面 10，功能 #26）。只計算已驗證的紀錄（第 3 份的真實打卡＋社群運動紀錄，見 SocialActivities），補登不列入。
 * Friend leaderboard API (screen 10, feature #26). Counts verified activity only (share 3's check-ins plus social
 * records, see SocialActivities); back-fills are excluded.
 *
 * GET /api/leaderboard?metric=PLACES  累積點亮地點數 / places lit, all time
 * GET /api/leaderboard?metric=WEEK    最近 7 天距離 / distance in the last 7 days
 * GET /api/leaderboard?metric=MONTH   本月距離 / distance this calendar month
 */
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final SocialActivities activities;
    private final FriendshipRepository friendshipRepository;
    private final CurrentMember currentMember;
    private final PrivacyService privacyService;
    private final UserRepository userRepository;

    public LeaderboardController(SocialActivities activities, FriendshipRepository friendshipRepository,
                                 CurrentMember currentMember, PrivacyService privacyService,
                                 UserRepository userRepository) {
        this.privacyService = privacyService;
        this.userRepository = userRepository;
        this.activities = activities;
        this.friendshipRepository = friendshipRepository;
        this.currentMember = currentMember;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public LeaderboardView leaderboard(@RequestParam(defaultValue = "PLACES") String metric) {
        Member me = currentMember.get();

        // 好友圈＝我＋我的好友 / Friend circle = me plus my friends
        List<Member> circle = new ArrayList<>();
        circle.add(me);
        for (Friendship f : friendshipRepository.findByMember(me)) {
            // 有帳號的好友照他的隱私設定決定要不要出現在排行榜 / Friends with an account follow their privacy setting
            if (f.friend.userId == null || privacyService.showOnLeaderboard(f.friend.userId, CurrentUser.id())) {
                circle.add(f.friend);
            }
        }

        LocalDate today = LocalDate.now();
        Map<Long, Double> value = new HashMap<>();
        String period;
        switch (metric.toUpperCase(Locale.ROOT)) {
            case "PLACES" -> {
                // 每人點亮過幾個不同地點（打卡＋運動紀錄合併後去重複）/ Distinct places per member, both sources merged
                Map<Long, Set<Long>> places = new HashMap<>();
                for (SocialActivities.Activity a : activities.verified(circle)) {
                    places.computeIfAbsent(a.memberId(), k -> new HashSet<>()).add(a.placeId());
                }
                places.forEach((member, set) -> value.put(member, (double) set.size()));
                period = "累積";
            }
            case "WEEK" -> {
                LocalDate from = today.minusDays(6);
                sumKm(value, activities.verified(circle, from.atStartOfDay(), today.plusDays(1).atStartOfDay()));
                period = TimeLabels.monthDay(from) + "–" + TimeLabels.monthDay(today);
            }
            case "MONTH" -> {
                LocalDate from = today.withDayOfMonth(1);
                sumKm(value, activities.verified(circle, from.atStartOfDay(), from.plusMonths(1).atStartOfDay()));
                period = today.getYear() + " 年 " + today.getMonthValue() + " 月";
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "metric 只能是 PLACES、WEEK、MONTH / metric must be PLACES, WEEK or MONTH");
        }
        boolean places = "PLACES".equalsIgnoreCase(metric);

        List<Member> order = new ArrayList<>(circle);
        order.sort(Comparator.comparingDouble((Member m) -> value.getOrDefault(m.id, 0.0)).reversed()
                .thenComparing(m -> m.isViewer() ? 0 : 1)
                .thenComparing(m -> m.id));

        List<RankRow> rows = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            Member m = order.get(i);
            double v = round1(value.getOrDefault(m.id, 0.0));
            // 有帳號的人附上使用者名稱，App 點了可以看他的獎章 / Add the user name so the app can open their badges
            String username = m.userId == null ? null
                    : userRepository.findById(m.userId).map(User::getUsername).orElse(null);
            rows.add(new RankRow(i + 1, MemberView.of(m).withUsername(username), v, label(v, places)));
        }

        // 提示：還差多少超越前一名 / Tip: how much more to pass the person ahead
        int myIndex = order.indexOf(me);
        String tip;
        if (myIndex == 0) {
            tip = "你是好友圈第 1 名，繼續保持！";
        } else {
            Member ahead = order.get(myIndex - 1);
            double gap = value.getOrDefault(ahead.id, 0.0) - value.getOrDefault(me.id, 0.0) + (places ? 1 : 0.1);
            tip = "你排第 " + (myIndex + 1) + " 名，再 " + label(round1(gap), places) + " 就能超越" + ahead.name + "。";
        }
        return new LeaderboardView(metric.toUpperCase(Locale.ROOT), period, circle.size(), rows, tip);
    }

    // 把每筆運動的公里數加到各人身上 / Add up each member's kilometres
    private static void sumKm(Map<Long, Double> value, List<SocialActivities.Activity> list) {
        for (SocialActivities.Activity a : list) {
            value.merge(a.memberId(), a.km(), Double::sum);
        }
    }

    private static String label(double v, boolean places) {
        return places ? Math.round(v) + " 個" : String.format(Locale.US, "%.1f km", v);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}

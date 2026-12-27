package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.SportType;
import com.sportmap.profile.PrivacyService;
import com.sportmap.profile.ProfileDtos.PrivacyUpdate;

import jakarta.persistence.EntityManager;

/**
 * 第二輪示範帳號（密碼都是 hiking2026），在 SocialSeeder 之後執行。
 *
 * 連到現有示範好友的帳號（有真的打卡，所以看得到徽章）：
 *   zhe_run 阿哲、mei_sea 小美、bear_hike 大熊（徽章設成只有自己看得到，用來展示隱私）
 * 還不是好友、可以搜尋到的人：
 *   rain_run 小雨（2 位共同好友）、river_ogawa 河岸小川（3 位）、shan_shan 山山（1 位）、
 *   sea_hai 阿海（不接受好友邀請）、ade_bike 阿德（已經邀請「我」，等我接受）
 *
 * Round-2 demo accounts (password hiking2026), run after SocialSeeder. Three are linked to existing demo friends and
 * get real check-ins so their badges exist (bear_hike hides badges to show privacy); the rest can be found and added.
 */
@Component
public class DemoFriendSeeder {

    static final String PASSWORD = "hiking2026";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MemberRepository memberRepository;
    private final FriendshipRepository friendshipRepository;
    private final FriendRequestRepository requestRepository;
    private final ActivityRecordRepository recordRepository;
    private final CheckInRepository checkInRepository;
    private final PrivacyService privacyService;
    private final EntityManager entityManager;

    public DemoFriendSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
                            MemberRepository memberRepository, FriendshipRepository friendshipRepository,
                            FriendRequestRepository requestRepository, ActivityRecordRepository recordRepository,
                            CheckInRepository checkInRepository, PrivacyService privacyService,
                            EntityManager entityManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.memberRepository = memberRepository;
        this.friendshipRepository = friendshipRepository;
        this.requestRepository = requestRepository;
        this.recordRepository = recordRepository;
        this.checkInRepository = checkInRepository;
        this.privacyService = privacyService;
        this.entityManager = entityManager;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(3)
    @Transactional
    public void seed() {
        // 現有示範好友 → 帳號 / Existing demo friends linked to accounts
        Member zhe = link("阿哲", "zhe_run", "週末騎車、平日跑河濱。", "台北市", SportType.BIKE, SportType.RUN);
        Member mei = link("小美", "mei_sea", "喜歡海，夏天都在南部。", "高雄市", SportType.WATER, SportType.RUN);
        Member bear = link("大熊", "bear_hike", "北部的山幾乎都走過了。", "新北市", SportType.HIKE);
        Member ade = link("阿德", "ade_bike", "揪團常客，騎車爬山都可以。", "台中市", SportType.BIKE);

        // 新的人（還不是「我」的好友）/ New people, not friends of 我 yet
        Member rain = create("小雨", "#2F6DA8", "rain_run", "下雨也照跑。", "新北市", SportType.RUN);
        Member river = create("河岸小川", "#5E6658", "river_ogawa", "河濱慢跑十年。", "台北市", SportType.RUN, SportType.BIKE);
        Member shan = create("山山", "#A85F32", "shan_shan", "剛開始爬郊山。", "桃園市", SportType.HIKE);
        Member hai = create("阿海", "#2E8540", "sea_hai", "只跟認識的人一起游。", "基隆市", SportType.WATER);

        // 共同好友：小雨認識阿哲、小美；河岸小川認識阿哲、小美、大熊；山山認識小安
        // Mutual friends: 小雨 knows 阿哲 and 小美; 河岸小川 knows three; 山山 knows 小安
        befriend(rain, zhe);
        befriend(rain, mei);
        befriend(river, zhe);
        befriend(river, mei);
        befriend(river, bear);
        memberRepository.findByName("小安").ifPresent(an -> befriend(shan, an));

        // 隱私：大熊不公開徽章、阿海不接受邀請 / Privacy: 大熊 hides badges, 阿海 takes no requests
        privacy(bear, new PrivacyUpdate(null, null, null, null, "PRIVATE", null, null, null, null));
        privacy(hai, new PrivacyUpdate(null, null, null, null, null, "NOBODY", null, null, null));

        // 阿德已經邀請「我」（只在第一次放）/ 阿德 has already asked 我 (first start only)
        if (ade != null && requestRepository.count() == 0) {
            requestRepository.save(new FriendRequest(ade.userId, CurrentUser.DEMO_USER_ID));
        }

        // 真的打卡，讓第 4 份算得出徽章 / Real check-ins so share 4 can compute badges
        for (Member m : new Member[]{zhe, mei, bear}) {
            seedCheckIns(m);
        }
    }

    // 把現有會員連到帳號（帳號不存在就建立）/ Link an existing member to an account, creating it if needed
    private Member link(String memberName, String username, String bio, String region, SportType... sports) {
        Member m = memberRepository.findByName(memberName).orElse(null);
        if (m == null) {
            return null;
        }
        User u = account(username, memberName, bio, region, sports);
        if (m.userId == null && memberRepository.findByUserId(u.getId()).isEmpty()) {
            m.userId = u.getId();
        }
        return m;
    }

    // 建立新的人：帳號＋會員 / Create a new person: account plus member
    private Member create(String name, String color, String username, String bio, String region, SportType... sports) {
        User u = account(username, name, bio, region, sports);
        return memberRepository.findByUserId(u.getId())
                .orElseGet(() -> memberRepository.findByName(name).filter(m -> m.userId == null)
                        .map(m -> {
                            m.userId = u.getId();
                            return m;
                        })
                        .orElseGet(() -> memberRepository.save(new Member(name, color, u.getId()))));
    }

    private User account(String username, String name, String bio, String region, SportType... sports) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            User u = new User();
            u.setEmail(username + "@example.com");
            u.setEmailVerified(true);
            u.setUsername(username);
            u.setDisplayName(name);
            u.setBio(bio);
            u.setRegion(region);
            u.setFavoriteSports(java.util.EnumSet.copyOf(List.of(sports)));
            u.setOnboardingCompleted(true);
            u.setPasswordHash(passwordEncoder.encode(PASSWORD));
            return userRepository.save(u);
        });
    }

    private void befriend(Member a, Member b) {
        if (a != null && b != null && !friendshipRepository.existsByMemberAndFriend(a, b)
                && !friendshipRepository.existsByMemberAndFriend(b, a)) {
            friendshipRepository.save(new Friendship(a, b));
        }
    }

    private void privacy(Member m, PrivacyUpdate update) {
        if (m != null && m.userId != null) {
            privacyService.update(m.userId, update);
        }
    }

    /*
     * 把 40 天以前的示範運動紀錄複製成真的打卡（只在這個帳號還沒有打卡時做一次）。
     * 選 40 天以前的，是因為排行榜的地點數會合併去重複，本週、本月的距離也不會重複計算。
     *
     * Copy demo records older than 40 days into real check-ins, once per account. Older ones are used so the
     * leaderboard's merged place count stays the same and this week's or month's distance is not counted twice.
     */
    private void seedCheckIns(Member m) {
        if (m == null || m.userId == null) {
            return;
        }
        Long existing = entityManager.createQuery("select count(c) from CheckIn c where c.userId = :u", Long.class)
                .setParameter("u", m.userId).getSingleResult();
        if (existing > 0) {
            return;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(40);
        for (ActivityRecord r : recordRepository.verifiedBetween(List.of(m), LocalDateTime.of(2000, 1, 1, 0, 0), cutoff)) {
            Place p = entityManager.find(Place.class, r.placeId);
            if (p == null) {
                continue;
            }
            checkInRepository.save(new CheckIn(m.userId, p, CheckInMethod.GPS, true, p.getLatitude(), p.getLongitude(),
                    10.0, 5, 1, r.occurredAt, r.occurredAt));
        }
    }
}

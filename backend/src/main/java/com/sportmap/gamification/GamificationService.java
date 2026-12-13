package com.sportmap.gamification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.gamification.GamificationViews.AchievementsView;
import com.sportmap.gamification.GamificationViews.BadgeView;
import com.sportmap.gamification.GamificationViews.StampView;
import com.sportmap.gamification.GamificationViews.StampsView;
import com.sportmap.gamification.GamificationViews.TitleView;
import com.sportmap.gamification.GamificationViews.TitlesView;
import com.sportmap.gamification.GamificationViews.UnlockedView;
import com.sportmap.stats.CheckinRecord;
import com.sportmap.stats.CheckinSource;

/**
 * 遊戲化規則（功能 #15～#18、#20）：從打卡資料判斷徽章、集章、稱號，新達成的寫進資料表。
 * Gamification rules (features #15–#18, #20): decides badges, stamps and titles from check-ins and stores
 * newly reached ones.
 *
 * evaluate(userId) 可以重複呼叫，已經拿到的不會重複寫。第 3 份打卡成功後呼叫它，就能在結果畫面顯示新徽章；
 * 每個 GET 也會先呼叫一次，所以就算沒呼叫，畫面也永遠是最新的。
 * evaluate(userId) is safe to call repeatedly; nothing is stored twice. Share 3 calls it after a successful
 * check-in to show new badges on the result screen; every GET calls it first as well, so the screens are
 * always up to date even without that call.
 */
@Service
public class GamificationService {

    private final CheckinSource source;
    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final TitleRepository titleRepository;
    private final UserTitleRepository userTitleRepository;
    private final StampRepository stampRepository;

    public GamificationService(CheckinSource source, AchievementRepository achievementRepository,
                               UserAchievementRepository userAchievementRepository, TitleRepository titleRepository,
                               UserTitleRepository userTitleRepository, StampRepository stampRepository) {
        this.source = source;
        this.achievementRepository = achievementRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.titleRepository = titleRepository;
        this.userTitleRepository = userTitleRepository;
        this.stampRepository = stampRepository;
    }

    /**
     * 檢查並寫入新達成的徽章、章、稱號，回傳這次新解鎖的。
     * Checks and stores newly reached badges, stamps and titles; returns what was newly unlocked.
     */
    @Transactional
    public UnlockedView evaluate(long userId) {
        List<CheckinRecord> checkins = source.forUser(userId);
        List<BadgeView> newBadges = new ArrayList<>();
        List<StampView> newStamps = new ArrayList<>();
        List<TitleView> newTitles = new ArrayList<>();

        // 徽章 / Badges
        Map<String, UserAchievement> earned = earnedBadges(userId);
        for (Achievement a : achievementRepository.findAllByOrderBySortOrderAsc()) {
            RuleEvaluator.Progress p = RuleEvaluator.evaluate(a.getRule(), a.getRarity().verifiedOnly(), checkins);
            if (p.reached() && !earned.containsKey(a.getCode())) {
                UserAchievement ua = userAchievementRepository.save(new UserAchievement(userId, a.getCode(), p.reachedAt()));
                earned.put(a.getCode(), ua);
                newBadges.add(badgeView(a, p, ua));
            }
        }

        // 集章：每個縣市第一次打卡 / Stamps: first check-in in each county
        Map<String, Stamp> stamps = stamps(userId);
        for (CheckinRecord c : checkins) {
            String county = Counties.normalize(c.county());
            if (county != null && !stamps.containsKey(county)) {
                Stamp s = stampRepository.save(new Stamp(userId, county, c.placeId(), c.placeName(), c.checkedInAt()));
                stamps.put(county, s);
                newStamps.add(stampView(county, s));
            }
        }

        // 稱號；還沒有使用中的稱號時，自動戴上第一個拿到的 / Titles; equip the first one if none is equipped yet
        Map<String, UserTitle> owned = ownedTitles(userId);
        for (Title t : titleRepository.findAllByOrderBySortOrderAsc()) {
            RuleEvaluator.Progress p = RuleEvaluator.evaluate(t.getRule(), false, checkins);
            if (p.reached() && !owned.containsKey(t.getCode())) {
                UserTitle ut = userTitleRepository.save(new UserTitle(userId, t.getCode(), p.reachedAt()));
                owned.put(t.getCode(), ut);
                newTitles.add(titleView(t, p, ut));
            }
        }
        if (!owned.isEmpty() && owned.values().stream().noneMatch(UserTitle::isEquipped)) {
            UserTitle first = owned.values().stream()
                    .min((x, y) -> x.getUnlockedAt().compareTo(y.getUnlockedAt())).orElseThrow();
            first.setEquipped(true);
            userTitleRepository.save(first);
        }
        return new UnlockedView(newBadges, newStamps, newTitles);
    }

    /** 徽章分頁 / Badges tab */
    @Transactional
    public AchievementsView achievements(long userId) {
        evaluate(userId);
        List<CheckinRecord> checkins = source.forUser(userId);
        Map<String, UserAchievement> earned = earnedBadges(userId);
        List<BadgeView> out = new ArrayList<>();
        for (Achievement a : achievementRepository.findAllByOrderBySortOrderAsc()) {
            RuleEvaluator.Progress p = RuleEvaluator.evaluate(a.getRule(), a.getRarity().verifiedOnly(), checkins);
            out.add(badgeView(a, p, earned.get(a.getCode())));
        }
        int count = (int) out.stream().filter(BadgeView::earned).count();
        return new AchievementsView(count, out.size(), out);
    }

    /** 集章冊分頁：22 縣市照固定順序 / Stamp-book tab: the 22 counties in fixed order */
    @Transactional
    public StampsView stamps(long userId, boolean evaluateFirst) {
        if (evaluateFirst) {
            evaluate(userId);
        }
        Map<String, Stamp> stamps = stamps(userId);
        List<StampView> out = new ArrayList<>();
        for (String county : Counties.ALL) {
            out.add(stampView(county, stamps.get(county)));
        }
        int count = (int) out.stream().filter(StampView::stamped).count();
        return new StampsView(count, out.size(), out);
    }

    /** 稱號分頁 / Titles tab */
    @Transactional
    public TitlesView titles(long userId) {
        evaluate(userId);
        return titlesView(userId);
    }

    /**
     * 換稱號：只能換成自己擁有的。回傳 false＝沒有這個稱號或還沒解鎖。
     * Equip a title; only owned titles can be equipped. Returns false when the title is unknown or not owned.
     */
    @Transactional
    public boolean equip(long userId, String code) {
        evaluate(userId);
        List<UserTitle> owned = userTitleRepository.findByUserId(userId);
        if (owned.stream().noneMatch(t -> t.getTitleCode().equals(code))) {
            return false;
        }
        for (UserTitle t : owned) {
            t.setEquipped(t.getTitleCode().equals(code));
        }
        userTitleRepository.saveAll(owned);
        return true;
    }

    private TitlesView titlesView(long userId) {
        List<CheckinRecord> checkins = source.forUser(userId);
        Map<String, UserTitle> owned = ownedTitles(userId);
        List<TitleView> out = new ArrayList<>();
        String equipped = null;
        for (Title t : titleRepository.findAllByOrderBySortOrderAsc()) {
            RuleEvaluator.Progress p = RuleEvaluator.evaluate(t.getRule(), false, checkins);
            TitleView v = titleView(t, p, owned.get(t.getCode()));
            if (v.equipped()) {
                equipped = v.name();
            }
            out.add(v);
        }
        int count = (int) out.stream().filter(TitleView::owned).count();
        return new TitlesView(count, out.size(), equipped, out);
    }

    // ===== 轉成回傳格式 / Conversions to response format =====

    private static BadgeView badgeView(Achievement a, RuleEvaluator.Progress p, UserAchievement earned) {
        boolean done = earned != null;
        return new BadgeView(a.getCode(), a.getName(), a.getDescription(), a.getRarity().name(),
                a.getRarity().label(), a.getIcon(), done ? p.target() : p.current(), p.target(), done,
                done ? earned.getUnlockedAt() : null);
    }

    private static StampView stampView(String county, Stamp s) {
        return new StampView(county, Counties.shortName(county), Counties.region(county), s != null,
                s == null ? null : s.getStampedAt(), s == null ? null : s.getPlaceName());
    }

    private static TitleView titleView(Title t, RuleEvaluator.Progress p, UserTitle owned) {
        boolean has = owned != null;
        LocalDateTime at = has ? owned.getUnlockedAt() : null;
        return new TitleView(t.getCode(), t.getName(), t.getConditionText(), has, has && owned.isEquipped(),
                has ? p.target() : p.current(), p.target(), at);
    }

    private Map<String, UserAchievement> earnedBadges(long userId) {
        Map<String, UserAchievement> map = new HashMap<>();
        for (UserAchievement ua : userAchievementRepository.findByUserId(userId)) {
            map.put(ua.getAchievementCode(), ua);
        }
        return map;
    }

    private Map<String, Stamp> stamps(long userId) {
        Map<String, Stamp> map = new HashMap<>();
        for (Stamp s : stampRepository.findByUserId(userId)) {
            map.put(Counties.normalize(s.getCounty()), s);
        }
        return map;
    }

    private Map<String, UserTitle> ownedTitles(long userId) {
        Map<String, UserTitle> map = new LinkedHashMap<>();
        for (UserTitle t : userTitleRepository.findByUserId(userId)) {
            map.put(t.getTitleCode(), t);
        }
        return map;
    }
}

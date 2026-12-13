package com.sportmap.social;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.social.SocialDtos.ChallengeView;
import com.sportmap.social.SocialDtos.Contribution;
import com.sportmap.social.SocialDtos.MemberView;

/**
 * 團體挑戰 API（畫面 14，功能 #26）。進度每次都從已驗證的運動紀錄即時算出來。
 * Group challenge API (screen 14, feature #26). Progress is computed live from verified records.
 *
 * GET    /api/challenges            全部挑戰（主挑戰在最前面）/ all challenges, featured first
 * POST   /api/challenges/{id}/join  加入挑戰 / join
 * DELETE /api/challenges/{id}/join  退出挑戰 / leave
 */
@RestController
@RequestMapping("/api/challenges")
public class ChallengeController {

    private final ChallengeRepository challengeRepository;
    private final ChallengeMemberRepository challengeMemberRepository;
    private final SocialActivities activities;
    private final CurrentMember currentMember;

    public ChallengeController(ChallengeRepository challengeRepository,
                               ChallengeMemberRepository challengeMemberRepository,
                               SocialActivities activities, CurrentMember currentMember) {
        this.challengeRepository = challengeRepository;
        this.challengeMemberRepository = challengeMemberRepository;
        this.activities = activities;
        this.currentMember = currentMember;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ChallengeView> list() {
        Member me = currentMember.get();
        return challengeRepository.findAllByOrderByFeaturedDescIdAsc().stream().map(c -> view(c, me)).toList();
    }

    @PostMapping("/{id}/join")
    @Transactional
    public ChallengeView join(@PathVariable Long id) {
        Member me = currentMember.get();
        Challenge c = find(id);
        if (!challengeMemberRepository.existsByChallengeAndMember(c, me)) {
            challengeMemberRepository.save(new ChallengeMember(c, me));
        }
        return view(c, me);
    }

    @DeleteMapping("/{id}/join")
    @Transactional
    public ChallengeView leave(@PathVariable Long id) {
        Member me = currentMember.get();
        Challenge c = find(id);
        challengeMemberRepository.findByChallenge(c).stream()
                .filter(m -> m.member.id.equals(me.id))
                .forEach(challengeMemberRepository::delete);
        return view(c, me);
    }

    private Challenge find(Long id) {
        return challengeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個挑戰 / Challenge not found"));
    }

    // 算出進度、成員貢獻與預測 / Compute progress, contributions and the forecast
    private ChallengeView view(Challenge c, Member me) {
        LocalDate today = LocalDate.now();
        List<Member> members = challengeMemberRepository.findByChallenge(c).stream().map(m -> m.member).toList();
        boolean joined = members.stream().anyMatch(m -> m.id.equals(me.id));
        boolean started = !today.isBefore(c.startDate);

        // 每位成員的貢獻，先放 0 才會照成員順序 / Per-member contribution, pre-filled with 0
        Map<Long, Double> perMember = new LinkedHashMap<>();
        members.forEach(m -> perMember.put(m.id, 0.0));
        double current = 0;
        if (started && !members.isEmpty()) {
            List<SocialActivities.Activity> records = activities.verified(members,
                    c.startDate.atStartOfDay(), c.endDate.plusDays(1).atStartOfDay());
            switch (c.type) {
                case PLACES -> {
                    // 同一地點只算第一次，算在第一個去的人身上 / Each place counts once, for whoever lit it first
                    Set<Long> seen = new HashSet<>();
                    for (SocialActivities.Activity r : records) {
                        if (seen.add(r.placeId())) {
                            perMember.merge(r.memberId(), 1.0, Double::sum);
                        }
                    }
                    current = seen.size();
                }
                case DISTANCE -> {
                    for (SocialActivities.Activity r : records) {
                        perMember.merge(r.memberId(), r.km(), Double::sum);
                        current += r.km();
                    }
                    current = Math.round(current);
                }
                case COUNTIES -> {
                    Set<String> seen = new HashSet<>();
                    for (SocialActivities.Activity r : records) {
                        if (seen.add(r.county())) {
                            perMember.merge(r.memberId(), 1.0, Double::sum);
                        }
                    }
                    current = seen.size();
                }
            }
        }

        // 主挑戰才列出成員貢獻（多到少）/ Contributions are listed for the featured challenge only
        List<Contribution> contributions = new ArrayList<>();
        if (c.featured) {
            members.stream()
                    .filter(m -> perMember.getOrDefault(m.id, 0.0) > 0)
                    .sorted((a, b) -> Double.compare(perMember.get(b.id), perMember.get(a.id)))
                    .forEach(m -> contributions.add(new Contribution(MemberView.of(m), Math.round(perMember.get(m.id)))));
        }

        String unit = switch (c.type) {
            case PLACES -> "個";
            case DISTANCE -> "km";
            case COUNTIES -> "縣市";
        };
        String status;
        if (!started) {
            status = TimeLabels.monthDay(c.startDate) + " 開始";
        } else if (today.isAfter(c.endDate)) {
            status = "已結束";
        } else {
            status = "剩 " + ChronoUnit.DAYS.between(today, c.endDate) + " 天";
        }
        return new ChallengeView(c.id, c.title, c.scopeLabel, members.size(), c.type.name(), current, c.target, unit,
                status, started, joined, c.featured, forecast(c, current, today, unit), c.rewardName, c.rewardRarity,
                c.pitch, contributions);
    }

    /**
     * 依目前速度預測什麼時候達標（資訊分析）/ Forecast the finish date from the current pace (analysis).
     */
    static String forecast(Challenge c, double current, LocalDate today, String unit) {
        if (today.isBefore(c.startDate)) {
            return null;
        }
        if (current >= c.target) {
            return "已經達標！" + (c.rewardName == null ? "" : "全員獲得「" + c.rewardName + "」。");
        }
        long elapsed = ChronoUnit.DAYS.between(c.startDate, today) + 1;
        double pace = current / elapsed;
        if (pace <= 0) {
            return "還沒有人完成，快去打卡吧！";
        }
        String paceText = String.format(Locale.US, "每天 %.1f %s", pace, unit);
        long daysNeeded = (long) Math.ceil((c.target - current) / pace);
        LocalDate eta = today.plusDays(daysNeeded);
        if (!eta.isAfter(c.endDate)) {
            return "照目前速度（" + paceText + "），預計 " + TimeLabels.monthDay(eta) + " 就能達標。";
        }
        long left = ChronoUnit.DAYS.between(today, c.endDate) + 1;
        long reachable = Math.round(current + pace * left);
        return "照目前速度（" + paceText + "），結束時約 " + reachable + " " + unit + "，還要加把勁！";
    }
}

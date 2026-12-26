package com.sportmap.admin;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.common.CurrentUser;

/**
 * 打卡審核的應用層（系統分析 P2）：找出可疑打卡、通過、駁回（改為補登）、復原，並記錄管理員操作。
 * Application layer for check-in review (P2): flags suspicious check-ins, approves, rejects (turns into a
 * backfill) and undoes, logging every admin action.
 *
 * 規則 / Rules:
 * - 打卡不刪除；駁回只把「已驗證」改成「補登」，地點仍留在使用者的地圖上
 *   Check-ins are never deleted; rejecting only turns verified into a backfill, so the place stays lit
 * - 補登不列入排行榜，所以駁回後排行榜就不算這筆 / Backfills never rank, so a rejected check-in leaves the leaderboard
 * - 每個決定都能復原，復原會把駁回的改回已驗證 / Every decision can be undone; undoing a reject restores verified
 */
@Service
public class AdminCheckInService {

    private final AdminCheckInQueries checkIns;
    private final CheckInReviewRepository reviews;
    private final UserRepository users;
    private final AdminActionRepository actions;

    public AdminCheckInService(AdminCheckInQueries checkIns, CheckInReviewRepository reviews, UserRepository users,
                               AdminActionRepository actions) {
        this.checkIns = checkIns;
        this.reviews = reviews;
        this.users = users;
        this.actions = actions;
    }

    /** 審核頁上的一張卡片 / One card on the review page. */
    public record ReviewCard(long id, String user, String place, String rule, String detail, LocalDateTime checkedInAt,
                             String method, ReviewStatus status) {
        public boolean isPending() { return status == ReviewStatus.PENDING; }
    }

    /**
     * 掃描新的打卡並標記可疑的（已標過的不會重複）。回傳這次新增幾筆。
     * Scans for new suspicious check-ins (ones already flagged are skipped). Returns how many were added.
     */
    @Transactional
    public int scan() {
        Set<Long> done = new HashSet<>(reviews.findFlaggedCheckInIds());
        LocalDateTime now = LocalDateTime.now();
        int added = 0;
        for (SuspiciousCheckInDetector.Flag f : SuspiciousCheckInDetector.scan(checkIns.findLocatedOrdered())) {
            if (done.add(f.checkInId())) {
                reviews.save(new CheckInReview(f.checkInId(), f.rule(), f.detail(), now));
                added++;
            }
        }
        return added;
    }

    // 審核頁的卡片：待審核在前 / Cards for the review page, pending first
    @Transactional(readOnly = true)
    public List<ReviewCard> cards() {
        List<CheckInReview> list = reviews.findForPage();
        if (list.isEmpty()) return List.of();
        Map<Long, CheckIn> byId = checkIns.findAllByIds(list.stream().map(CheckInReview::getCheckInId).toList())
                .stream().collect(Collectors.toMap(CheckIn::getId, Function.identity()));
        Map<Long, String> names = new HashMap<>();
        return list.stream().filter(r -> byId.containsKey(r.getCheckInId())).map(r -> {
            CheckIn c = byId.get(r.getCheckInId());
            String user = names.computeIfAbsent(c.getUserId(), this::userName);
            return new ReviewCard(r.getId(), user, c.getPlace().getName(), r.getRule().getLabel(), r.getDetail(),
                    c.getCheckedInAt(), c.getMethod() == CheckInMethod.PHOTO ? "照片" : "GPS",
                    r.getStatus());
        }).toList();
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return reviews.countByStatus(ReviewStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public Optional<CheckInReview> find(long id) {
        return reviews.findById(id);
    }

    /**
     * 通過、駁回或復原（to = PENDING）。狀態沒變就什麼都不做，回傳 null；否則回傳做了什麼。
     * Approve, reject or undo (to = PENDING). Returns null when nothing changed, otherwise what was done.
     */
    @Transactional
    public String decide(CheckInReview review, ReviewStatus to) {
        ReviewStatus before = review.getStatus();
        if (before == to) return null;
        // 駁回時改成補登；從駁回復原或改成通過時改回已驗證
        // Rejecting turns it into a backfill; leaving the rejected state makes it verified again
        if (to == ReviewStatus.REJECTED) {
            checkIns.setVerified(review.getCheckInId(), false);
        } else if (before == ReviewStatus.REJECTED) {
            checkIns.setVerified(review.getCheckInId(), true);
        }
        review.decide(to, CurrentUser.id(), LocalDateTime.now());
        reviews.save(review);
        String action = to == ReviewStatus.APPROVED ? "通過打卡"
                : to == ReviewStatus.REJECTED ? "駁回打卡（改補登）" : "復原打卡審核";
        CheckIn c = checkIns.findAllByIds(List.of(review.getCheckInId())).stream().findFirst().orElse(null);
        String detail = c == null ? review.getRule().getLabel()
                : userName(c.getUserId()) + " · " + c.getPlace().getName() + "（" + review.getRule().getLabel() + "）";
        actions.save(new AdminAction(CurrentUser.id(), action, "CHECKIN", review.getCheckInId(), detail,
                LocalDateTime.now()));
        return action;
    }

    // 顯示名稱：暱稱 → 帳號 → 使用者編號 / Display name: nickname, then username, then the user id
    private String userName(long userId) {
        return users.findById(userId).map(this::label).orElse("使用者 #" + userId);
    }

    private String label(User u) {
        if (u.getDisplayName() != null && !u.getDisplayName().isBlank()) return u.getDisplayName();
        if (u.getUsername() != null && !u.getUsername().isBlank()) return u.getUsername();
        return "使用者 #" + u.getId();
    }
}

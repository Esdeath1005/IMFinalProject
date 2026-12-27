package com.sportmap.goal;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.ApiException;
import com.sportmap.gamification.UserAchievementRepository;
import com.sportmap.goal.PackProgressService.TaskProgress;
import com.sportmap.goal.PackViews.BadgeView;
import com.sportmap.goal.PackViews.PackDetail;
import com.sportmap.goal.PackViews.PackSummary;
import com.sportmap.goal.PackViews.TaskView;

/**
 * 主題包清單、詳情、開始 / Listing, showing and starting packs.
 *
 * 下架的主題包：沒開始的人看不到，已經開始的人還是可以做完。
 * Unlisted packs are hidden from people who have not started them; those who have can still finish.
 */
@Service
public class PackService {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final ThemePackRepository packs;
    private final UserPackRepository userPacks;
    private final PackProgressService progress;
    private final UserAchievementRepository achievements;
    // 主題包代碼 → 專屬徽章，內容來自檔案 / Pack code to its badge, from the files
    private final Map<String, PackFile.Badge> badges;

    public PackService(ThemePackRepository packs, UserPackRepository userPacks, PackProgressService progress,
                       UserAchievementRepository achievements) {
        this.packs = packs;
        this.userPacks = userPacks;
        this.progress = progress;
        this.achievements = achievements;
        this.badges = PackFiles.load().stream().collect(Collectors.toMap(PackFile::code, PackFile::badge));
    }

    @Transactional
    public List<PackSummary> list(long userId) {
        Map<Long, UserPack> started = userPacks.findByUserId(userId).stream()
                .collect(Collectors.toMap(up -> up.getPack().getId(), up -> up));
        List<PackSummary> out = new ArrayList<>();
        for (ThemePack pack : packs.findAll(Sort.by("id"))) {
            UserPack up = started.get(pack.getId());
            if (up != null || pack.isListed()) {
                out.add(summary(pack, up));
            }
        }
        return out;
    }

    @Transactional
    public PackDetail detail(long userId, String code) {
        ThemePack pack = visiblePack(userId, code);
        UserPack up = userPacks.findByUserIdAndPack_Code(userId, code).orElse(null);
        List<TaskProgress> tasks = tasks(pack, up);
        return new PackDetail(pack.getCode(), pack.getName(), pack.getAudience(), pack.getStory(), pack.getIcon(),
                startedAt(up), completedAt(up), done(tasks), tasks.size(),
                tasks.stream().map(PackService::taskView).toList(), badge(userId, pack, up));
    }

    /**
     * 開始主題包；已經開始過就保留原本的開始時間。
     * Start a pack; if already started, the original start time is kept.
     *
     * 沒有加 @Transactional：連按兩次同時送到時，第二筆會被資料表的唯一限制擋下，這裡略過即可。
     * Not @Transactional: when a double tap arrives at once, the table's unique constraint rejects the second row
     * and it is simply ignored here.
     */
    public void start(long userId, String code) {
        ThemePack pack = visiblePack(userId, code);
        if (userPacks.findByUserIdAndPack_Code(userId, code).isPresent()) {
            return;
        }
        try {
            userPacks.saveAndFlush(new UserPack(userId, pack, LocalDateTime.now(TAIPEI).truncatedTo(ChronoUnit.SECONDS)));
        } catch (DataIntegrityViolationException e) {
            if (userPacks.findByUserIdAndPack_Code(userId, code).isEmpty()) {
                throw e;
            }
        }
    }

    private ThemePack visiblePack(long userId, String code) {
        return packs.findByCode(code)
                .filter(p -> p.isListed() || userPacks.findByUserIdAndPack_Code(userId, code).isPresent())
                .orElseThrow(() -> ApiException.notFound("PACK_NOT_FOUND", "找不到這個主題包"));
    }

    private PackSummary summary(ThemePack pack, UserPack up) {
        List<TaskProgress> tasks = tasks(pack, up);
        String next = up == null ? null : tasks.stream().filter(t -> !t.done()).findFirst()
                .map(t -> t.task().getTitle() + "，還差 " + (t.target() - t.current()) + " " + unit(t)).orElse(null);
        return new PackSummary(pack.getCode(), pack.getName(), pack.getAudience(), pack.getStory(), pack.getIcon(),
                startedAt(up), completedAt(up), done(tasks), tasks.size(), next);
    }

    // 還沒開始的主題包，每個任務都是 0 / Every task is 0 before the pack is started
    private List<TaskProgress> tasks(ThemePack pack, UserPack up) {
        return up != null ? progress.progress(up)
                : pack.getTasks().stream().map(t -> new TaskProgress(t, 0, t.getTarget(), false)).toList();
    }

    private BadgeView badge(long userId, ThemePack pack, UserPack up) {
        PackFile.Badge b = badges.get(pack.getCode());
        if (b == null) {
            return null;
        }
        // 第 4 份存過的徽章不收回 / A badge already stored by share 4 is never taken back
        boolean earned = achievements.findByUserId(userId).stream().anyMatch(a -> a.getAchievementCode().equals(b.code()))
                || (up != null && progress.completedVerified(up));
        return new BadgeView(b.code(), b.name(), b.rarity().label(), b.icon(), earned);
    }

    private static TaskView taskView(TaskProgress t) {
        return new TaskView(t.task().getId(), t.task().getTitle(), t.task().getHint(), t.current(), t.target(),
                unit(t), t.done());
    }

    private static String unit(TaskProgress t) {
        return t.task().getTaskType().unit();
    }

    private static int done(List<TaskProgress> tasks) {
        return (int) tasks.stream().filter(TaskProgress::done).count();
    }

    private static LocalDateTime startedAt(UserPack up) {
        return up == null ? null : up.getStartedAt();
    }

    private static LocalDateTime completedAt(UserPack up) {
        return up == null ? null : up.getCompletedAt();
    }
}

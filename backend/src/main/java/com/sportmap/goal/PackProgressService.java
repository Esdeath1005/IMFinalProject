package com.sportmap.goal;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.stats.CheckinRecord;
import com.sportmap.stats.CheckinSource;

/**
 * 某人在一個主題包的進度。每次讀取都重新計算，所以管理員改了目標，進行中的人馬上用新目標。
 * 已經完成的不會退回去，就算之後目標調高也一樣。
 *
 * Someone's progress in a pack. Recalculated on every read, so a goal changed by an admin applies at once to
 * people still working on it. A finished pack stays finished, even if a goal is raised later.
 */
@Service
public class PackProgressService {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final CheckinSource source;
    private final PlaceRepository places;
    private final UserPackRepository userPacks;
    private final ObjectProvider<GroupJoinCounter> groupJoins;

    public PackProgressService(CheckinSource source, PlaceRepository places, UserPackRepository userPacks,
                               ObjectProvider<GroupJoinCounter> groupJoins) {
        this.source = source;
        this.places = places;
        this.userPacks = userPacks;
        this.groupJoins = groupJoins;
    }

    /** 一個任務目前的進度 / One task's current progress */
    public record TaskProgress(ThemePackTask task, int current, int target, boolean done) {
    }

    /**
     * 每個任務的進度，補登也算。第一次發現全部完成時，會記下完成時間。
     * Every task's progress, backfills included. Stores the completion time the first time all tasks are done.
     */
    @Transactional
    public List<TaskProgress> progress(UserPack started) {
        // 重新讀取，才能在這個交易裡存檔 / Load it in this transaction so the change is saved
        UserPack up = userPacks.findById(started.getId()).orElseThrow();
        List<ThemePackTask> tasks = up.getPack().getTasks();
        if (up.getCompletedAt() != null) {
            return tasks.stream().map(t -> new TaskProgress(t, t.getTarget(), t.getTarget(), true)).toList();
        }
        List<TaskEvaluator.Progress> results = evaluate(up, false);
        if (allDone(results)) {
            // 完成時間＝最後達成的那次打卡；揪團任務沒有時間，用現在
            // Completed at the last completing check-in; GROUP_JOIN has no time, so use now
            LocalDateTime now = LocalDateTime.now(TAIPEI);
            up.complete(results.stream().map(p -> p.reachedAt() == null ? now : p.reachedAt())
                    .max(LocalDateTime::compareTo).orElse(now));
        }
        List<TaskProgress> out = new ArrayList<>();
        for (int i = 0; i < tasks.size(); i++) {
            TaskEvaluator.Progress p = results.get(i);
            out.add(new TaskProgress(tasks.get(i), p.current(), p.target(), p.done()));
        }
        return out;
    }

    /**
     * 只算已驗證的打卡，是不是全部任務都完成。專屬徽章用這個判斷。
     * Whether every task is done counting verified check-ins only. This decides the pack's own badge.
     */
    @Transactional(readOnly = true)
    public boolean completedVerified(UserPack started) {
        return allDone(evaluate(userPacks.findById(started.getId()).orElseThrow(), true));
    }

    private static boolean allDone(List<TaskEvaluator.Progress> results) {
        return !results.isEmpty() && results.stream().allMatch(TaskEvaluator.Progress::done);
    }

    private List<TaskEvaluator.Progress> evaluate(UserPack up, boolean verifiedOnly) {
        // 只留開始之後的打卡 / Only check-ins since the pack was started
        List<CheckinRecord> checkins = source.forUser(up.getUserId()).stream()
                .filter(c -> !c.checkedInAt().isBefore(up.getStartedAt())).toList();
        Map<Long, String> difficulties = new HashMap<>();
        for (Place p : places.findAll()) {
            difficulties.put(p.getId(), p.getDifficulty());
        }
        List<TaskEvaluator.Progress> out = new ArrayList<>();
        for (ThemePackTask task : up.getPack().getTasks()) {
            if (task.getTaskType() == PackTaskType.GROUP_JOIN) {
                GroupJoinCounter counter = groupJoins.getIfAvailable();
                out.add(TaskEvaluator.groupJoin(task,
                        counter == null ? 0 : counter.joinedSince(up.getUserId(), up.getStartedAt())));
            } else {
                out.add(TaskEvaluator.evaluate(task, verifiedOnly, checkins, difficulties,
                        LocalDateTime.now(TAIPEI).toLocalDate()));
            }
        }
        return out;
    }
}

package com.sportmap.admin;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.CurrentUser;

/**
 * 主題包管理的應用層（系統分析 P2）：上架、下架、改任務目標，以及「開始人數、每個任務幾人完成」的分析。
 * Application layer for theme-pack management (P2): list, take down, change task goals, and analyse how many people
 * started each pack and finished each task.
 *
 * 示範資料 / Demo data:
 * 第 1 份的 goal/（theme_packs、user_packs 和進度計算）還沒做好，所以先用原型的示範數字，存在記憶體裡，後端重開就回到原樣。
 * 第 1 份好了以後，把 DEMO 換成 Repository 查詢：開始、完成人數用 user_packs 的 SQL 彙總，每個任務完成人數用第 1 份的進度計算。
 * Share 1's goal/ (theme_packs, user_packs and progress) is not ready, so this uses the prototype's demo numbers kept
 * in memory; a backend restart resets them. Once share 1 lands, replace DEMO with repository queries: starters and
 * finishers summed from user_packs in SQL, per-task finishers from share 1's progress calculation.
 *
 * 規則 / Rules:
 * - 主題包不刪除，只有上架、下架 / Packs are never deleted, only listed or taken down
 * - 目標至少是 1；改了目標，正在進行的人用新目標重算，已經拿到的徽章不收回
 *   Goals are at least 1; people in progress are re-measured against the new goal, earned badges stay
 * - 每個操作寫進 admin_actions / Every action is written to admin_actions
 */
@Service
public class AdminPackService {

    /** 一個任務：名稱、目標、單位、完成人數 / One task: title, goal, unit, people who finished it. */
    public static final class Task {
        private final String title;
        private int target;
        private final String unit;
        private final int finished;

        Task(String title, int target, String unit, int finished) {
            this.title = title;
            this.target = target;
            this.unit = unit;
            this.finished = finished;
        }

        public String getTitle() { return title; }
        public int getTarget() { return target; }
        public String getUnit() { return unit; }
        public int getFinished() { return finished; }
    }

    /** 一個主題包和它的統計 / One theme pack with its statistics. */
    public static final class Pack {
        private final long id;
        private final String code;
        private final String name;
        private final String designer;
        private final int started;
        private final int completed;
        private final List<Task> tasks;
        private boolean listed = true;

        Pack(long id, String code, String name, String designer, int started, int completed, List<Task> tasks) {
            this.id = id;
            this.code = code;
            this.name = name;
            this.designer = designer;
            this.started = started;
            this.completed = completed;
            this.tasks = tasks;
        }

        public long getId() { return id; }
        public String getCode() { return code; }
        public String getName() { return name; }
        public String getDesigner() { return designer; }
        public int getStarted() { return started; }
        public int getCompleted() { return completed; }
        public List<Task> getTasks() { return tasks; }
        public boolean isListed() { return listed; }

        // 完成率（四捨五入的百分比）/ Completion rate as a rounded percentage
        public int getCompletionRate() { return percent(completed, started); }

        // 最少人完成的任務（大家卡住的地方）/ The task the fewest people finished (where people get stuck)
        public Task getHardestTask() {
            Task worst = null;
            for (Task t : tasks) if (worst == null || t.finished < worst.finished) worst = t;
            return worst;
        }
    }

    private final AdminActionRepository actions;
    private final Map<String, Pack> packs = new LinkedHashMap<>();

    public AdminPackService(AdminActionRepository actions) {
        this.actions = actions;
        reset();
    }

    // 回到示範資料的初始狀態（測試也會用）/ Back to the initial demo state (tests use it too)
    public synchronized void reset() {
        packs.clear();
        // 示範資料：和原型「主題包管理」相同的數字 / Demo data: the same numbers as the prototype's pack page
        add("office", "下班動一動", "範例", 96, 14, task("平日 18 點後打卡", 3, "次", 71), task("大佳河濱路跑打卡", 1, "次", 52),
                task("平日累積公里", 15, "km", 40), task("愛河河畔路跑打卡", 1, "次", 18), task("參加揪團", 1, "次", 33));
        add("date", "約會散步", "待認領", 82, 27, task("淡水金色水岸打卡", 1, "次", 60), task("日月潭環湖打卡", 1, "次", 41),
                task("漁光島海灘打卡", 1, "次", 35));
        add("relax", "紓壓放空", "待認領", 64, 19, task("砂卡礑步道打卡", 1, "次", 38), task("十七公里海岸線打卡", 1, "次", 30),
                task("水上活動打卡", 1, "次", 25));
        add("body", "體態鍛鍊", "待認領", 58, 8, task("一週運動", 3, "次", 34), task("七星山登頂", 1, "次", 27),
                task("登山累積爬升", 1000, "m", 9));
        add("friends", "揪友同樂", "待認領", 41, 10, task("參加揪團", 1, "次", 30), task("秀姑巒溪泛舟打卡", 1, "次", 12),
                task("東豐自行車綠廊打卡", 1, "次", 21));
        add("senior", "樂齡健走", "待認領", 23, 9, task("入門步道打卡", 3, "次", 17), task("華山觀光步道打卡", 1, "次", 12),
                task("拉拉山巨木步道打卡", 1, "次", 11));
    }

    private void add(String code, String name, String designer, int started, int completed, Task... tasks) {
        packs.put(code, new Pack(packs.size() + 1, code, name, designer, started, completed, List.of(tasks)));
    }

    private static Task task(String title, int target, String unit, int finished) {
        return new Task(title, target, unit, finished);
    }

    // 開始人數由多到少 / Packs by number of starters, most first
    public synchronized List<Pack> list() {
        List<Pack> out = new ArrayList<>(packs.values());
        out.sort((a, b) -> Integer.compare(b.started, a.started));
        return out;
    }

    public synchronized Optional<Pack> find(String code) {
        return Optional.ofNullable(code == null ? null : packs.get(code));
    }

    /**
     * 上架或下架。狀態一樣就不做事，回傳 null；否則回傳動作名稱。下架後已經開始的人還是可以做完。
     * List or take down. Returns null when nothing changed, otherwise the action name. People who already started a
     * pack can still finish it after it is taken down.
     */
    @Transactional
    public synchronized String setListed(Pack pack, boolean listed) {
        if (pack.listed == listed) return null;
        pack.listed = listed;
        String action = listed ? "重新上架主題包" : "下架主題包";
        log(action, pack, pack.name);
        return action;
    }

    /**
     * 改任務目標。targets 依任務順序；有任何一個小於 1 就不存，回傳錯誤訊息。
     * Changes task goals, in task order. If any is below 1 nothing is saved and an error message is returned.
     */
    @Transactional
    public synchronized SaveResult setTargets(Pack pack, List<Integer> targets) {
        if (targets.size() != pack.tasks.size()) {
            return new SaveResult(false, "任務數量不符，請重新整理頁面");
        }
        for (Integer t : targets) {
            if (t == null || t < 1) return new SaveResult(false, "目標至少要是 1");
        }
        List<String> changes = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            Task task = pack.tasks.get(i);
            if (task.target != targets.get(i)) {
                changes.add(task.title + " " + task.target + "→" + targets.get(i));
                task.target = targets.get(i);
            }
        }
        if (changes.isEmpty()) return new SaveResult(true, "目標沒有變更");
        String detail = pack.name + "：" + String.join("、", changes);
        log("調整主題包目標", pack, detail.length() > 200 ? detail.substring(0, 199) + "…" : detail);
        return new SaveResult(true, "已儲存，並寫進管理操作紀錄");
    }

    /** 儲存結果 / Save result. */
    public record SaveResult(boolean ok, String message) {
    }

    private void log(String action, Pack pack, String detail) {
        actions.save(new AdminAction(CurrentUser.id(), action, "PACK", pack.id, detail, LocalDateTime.now()));
    }

    static int percent(int part, int whole) {
        return whole <= 0 ? 0 : Math.round(part * 100f / whole);
    }
}

package com.sportmap.app.goal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 示範資料：沒登入或連不到後端時用。內容是第 1 份的「體態鍛鍊」和文件裡的範例「下班動一動」。
 * 進度只存在記憶體，關掉 App 就重來。
 *
 * Demo data for when nobody is signed in or the backend is down: share 1's 體態鍛鍊 and the docs' example 下班動一動.
 * Progress lives in memory only and resets when the app closes.
 */
final class PackDemo {

    private static Map<String, PackModels.Detail> packs = create();

    private PackDemo() {
    }

    /** 回到一開始的狀態 / Back to the initial state */
    static void reset() {
        packs = create();
    }

    static List<PackModels.Summary> list() {
        List<PackModels.Summary> out = new ArrayList<>();
        for (PackModels.Detail d : packs.values()) {
            PackModels.Summary s = new PackModels.Summary();
            s.code = d.code;
            s.name = d.name;
            s.audience = d.audience;
            s.story = d.story;
            s.icon = d.icon;
            s.startedAt = d.startedAt;
            s.completedAt = d.completedAt;
            s.doneTasks = d.doneTasks;
            s.totalTasks = d.totalTasks;
            PackModels.Task next = d.started() ? nextTask(d) : null;
            s.nextStep = next == null ? null
                    : next.title + "，還差 " + (next.target - next.current) + " " + next.unit;
            out.add(s);
        }
        return out;
    }

    /** 沒有這個示範主題包時是 null / Null when there is no such demo pack */
    static PackModels.Detail detail(String code) {
        return packs.get(code);
    }

    static PackModels.Detail start(String code) {
        PackModels.Detail d = packs.get(code);
        if (d != null && !d.started()) {
            d.startedAt = "2026-12-20T09:00:00";
        }
        return d;
    }

    /** 示範：完成下一個任務；全部完成後再按就重來 / Demo: finish the next task; once all are done, start over */
    static PackModels.Detail finishNext(String code) {
        PackModels.Detail d = packs.get(code);
        PackModels.Task next = nextTask(d);
        if (next == null) {
            PackModels.Detail fresh = create().get(code);
            packs.put(code, fresh);
            return start(code);
        }
        next.current = next.target;
        refresh(d);
        return d;
    }

    private static PackModels.Task nextTask(PackModels.Detail d) {
        for (PackModels.Task t : d.tasks) {
            if (!t.done) {
                return t;
            }
        }
        return null;
    }

    private static Map<String, PackModels.Detail> create() {
        Map<String, PackModels.Detail> out = new LinkedHashMap<>();
        PackModels.Detail office = pack("office", "下班動一動", "給上班族",
                "坐了一整天，下班先別急著回家。平日晚上動 30 分鐘就算數。", "briefcase", "下班俠",
                task("平日 18 點後打卡", "任何地點、任何運動", 2, 3, "次"),
                task("大佳河濱路跑打卡", "指定地點", 1, 1, "次"),
                task("平日累積公里", "任何運動", 10, 15, "km"),
                task("愛河河畔路跑打卡", "指定地點", 0, 1, "次"),
                task("參加揪團", "在社群報名並完成", 1, 1, "次"));
        office.startedAt = "2026-12-20T09:00:00";
        out.put(office.code, office);
        PackModels.Detail body = pack("body", "體態鍛鍊", "給有在動、想變強的人",
                "變強不靠一次拚命。用一個月爬山、跑步、騎車，讓運動變成習慣。", "target", "全能鍛鍊者",
                task("一週運動 3 次", "同一週內打卡，任何運動", 0, 3, "次"),
                task("登山累積爬升", "例如七星山一次 320 m", 0, 900, "m"),
                task("累積公里", "任何運動，登山算來回", 0, 50, "km"),
                task("嘗試不同運動", "登山、水上、路跑、自行車任選 3 種", 0, 3, "種"));
        out.put(body.code, body);
        return out;
    }

    private static PackModels.Detail pack(String code, String name, String audience, String story, String icon,
                                          String badgeName, PackModels.Task... tasks) {
        PackModels.Detail d = new PackModels.Detail();
        d.code = code;
        d.name = name;
        d.audience = audience;
        d.story = story;
        d.icon = icon;
        d.badge = new PackModels.Badge();
        d.badge.name = badgeName;
        d.badge.rarityLabel = "稀有";
        d.badge.icon = icon;
        for (PackModels.Task t : tasks) {
            d.tasks.add(t);
        }
        refresh(d);
        return d;
    }

    private static PackModels.Task task(String title, String hint, int current, int target, String unit) {
        PackModels.Task t = new PackModels.Task();
        t.title = title;
        t.hint = hint;
        t.current = current;
        t.target = target;
        t.unit = unit;
        return t;
    }

    // 重算完成數；全部完成就拿到徽章 / Recount finished tasks; all done earns the badge
    private static void refresh(PackModels.Detail d) {
        d.doneTasks = 0;
        for (PackModels.Task t : d.tasks) {
            t.done = t.current >= t.target;
            if (t.done) {
                d.doneTasks++;
            }
        }
        d.totalTasks = d.tasks.size();
        d.badge.earned = d.doneTasks == d.totalTasks;
        d.completedAt = d.badge.earned ? "2026-12-27T09:00:00" : null;
    }
}

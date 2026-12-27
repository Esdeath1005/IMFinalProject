package com.sportmap.goal;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 主題包 API 的回傳格式 / Response formats of the pack API.
 */
public final class PackViews {

    private PackViews() {
    }

    /**
     * 清單裡的一個主題包 / One pack in the list.
     *
     * @param startedAt   還沒開始是 null / null when not started
     * @param completedAt 全部任務完成的時間，還沒完成是 null / null until every task is done
     * @param nextStep    下一個還沒完成的任務；還沒開始或已經完成是 null
     *                    the next unfinished task; null when not started or finished
     */
    public record PackSummary(String code, String name, String audience, String story, String icon,
                              LocalDateTime startedAt, LocalDateTime completedAt, int doneTasks, int totalTasks,
                              String nextStep) {
    }

    /** 一個主題包的詳情 / One pack in detail */
    public record PackDetail(String code, String name, String audience, String story, String icon,
                             LocalDateTime startedAt, LocalDateTime completedAt, int doneTasks, int totalTasks,
                             List<TaskView> tasks, BadgeView badge) {
    }

    public record TaskView(Long id, String title, String hint, int current, int target, String unit, boolean done) {
    }

    /**
     * 專屬徽章。earned 只看已驗證的打卡，所以用補登完成任務時，completedAt 有值但 earned 是 false。
     * The pack's own badge. earned counts verified check-ins only, so a pack finished with backfills has a
     * completedAt while earned is false.
     */
    public record BadgeView(String code, String name, String rarityLabel, String icon, boolean earned) {
    }
}

package com.sportmap.app.goal;

import java.util.ArrayList;
import java.util.List;

/**
 * 主題包 API 的資料，欄位名稱和後端 goal/PackViews 相同。
 * Data from the pack API; field names match the backend's goal/PackViews.
 */
public final class PackModels {

    private PackModels() {
    }

    /** 清單和詳情都有的欄位 / Fields shared by the list and the detail */
    public static class Pack {
        public String code;
        public String name;
        public String audience;
        public String story;
        public String icon;
        public String startedAt;     // 還沒開始是 null / null when not started
        public String completedAt;   // 還沒全部完成是 null / null until every task is done
        public int doneTasks;
        public int totalTasks;

        public boolean started() {
            return startedAt != null;
        }

        public boolean completed() {
            return completedAt != null;
        }
    }

    /** GET /api/packs 的一筆 / One item of GET /api/packs */
    public static class Summary extends Pack {
        public String nextStep;
    }

    /** GET /api/packs/{code} */
    public static class Detail extends Pack {
        public List<Task> tasks = new ArrayList<>();
        public Badge badge;
    }

    public static class Task {
        public long id;
        public String title;
        public String hint;
        public int current;
        public int target;
        public String unit;
        public boolean done;
    }

    /** earned 只看已驗證的打卡 / earned counts verified check-ins only */
    public static class Badge {
        public String code;
        public String name;
        public String rarityLabel;
        public String icon;
        public boolean earned;
    }
}

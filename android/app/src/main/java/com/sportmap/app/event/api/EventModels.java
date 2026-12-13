package com.sportmap.app.event.api;

import java.util.ArrayList;
import java.util.List;

/**
 * 賽事 API 的資料格式，欄位名稱必須和後端 EventController 的 JSON 一模一樣。
 * Data shapes of the event API; field names must match the backend EventController JSON exactly.
 */
public final class EventModels {

    private EventModels() {
    }

    /** 賽事卡片 / Event card */
    public static class EventSummary {
        public long id;
        public String date;            // 2027-01-10
        public String sportType;
        public String name;
        public String county;
        public String registration;    // 例如「報名至 12/20 · 剩 9 天」/ e.g. 報名至 12/20 · 剩 9 天
        public boolean registrationOpen;
        public boolean bookmarked;

        public EventSummary() {
        }

        public EventSummary(long id, String date, String sportType, String name, String county, String registration,
                            boolean bookmarked) {
            this.id = id;
            this.date = date;
            this.sportType = sportType;
            this.name = name;
            this.county = county;
            this.registration = registration;
            this.registrationOpen = !registration.contains("截止") && !registration.contains("開放");
            this.bookmarked = bookmarked;
        }
    }

    /** 組別 / Division */
    public static class DivisionView {
        public long id;
        public String name;
        public String fee;
        public String note;

        public DivisionView() {
        }

        public DivisionView(long id, String name, String fee, String note) {
            this.id = id;
            this.name = name;
            this.fee = fee;
            this.note = note;
        }
    }

    /** 詳情頁的一列 / One info row */
    public static class InfoRow {
        public String label;
        public String value;

        public InfoRow() {
        }

        public InfoRow(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    /** 賽事詳情 / Event detail */
    public static class EventDetail {
        public long id;
        public String name;
        public String sportType;
        public String county;
        public String dateLine;
        public List<InfoRow> rows = new ArrayList<>();
        public List<DivisionView> divisions = new ArrayList<>();
        public boolean bookmarked;
        public boolean remindDeadline;
        public boolean remindDayBefore;
        public boolean finished;
        public Long finishDivisionId;
        public String finishText;
        public String finisherBadge;
        public String finisherNote;
    }

    /** 收藏設定 / Bookmark settings */
    public static class BookmarkRequest {
        public Boolean bookmarked;
        public Boolean remindDeadline;
        public Boolean remindDayBefore;
    }

    /** 完賽點亮 / Finisher request */
    public static class FinishRequest {
        public Long divisionId;

        public FinishRequest(Long divisionId) {
            this.divisionId = divisionId;
        }
    }
}

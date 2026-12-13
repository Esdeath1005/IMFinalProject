package com.sportmap.app.event;

import java.util.ArrayList;
import java.util.List;

import com.sportmap.app.event.api.EventModels.DivisionView;
import com.sportmap.app.event.api.EventModels.EventDetail;
import com.sportmap.app.event.api.EventModels.EventSummary;
import com.sportmap.app.event.api.EventModels.InfoRow;

/**
 * 連不到後端時用的示範賽事（虛構活動，和後端 EventSeeder 相同）。
 * Demo events used when the backend is unreachable (made up; same as the backend EventSeeder).
 */
final class EventDemo {

    private EventDemo() {
    }

    static List<EventSummary> events() {
        List<EventSummary> list = new ArrayList<>();
        list.add(new EventSummary(1, "2026-12-20", "BIKE", "日月潭環湖自行車節", "南投縣", "報名已截止", false));
        list.add(new EventSummary(2, "2026-12-27", "WATER", "北海岸冬泳挑戰", "新北市", "報名至 12/15", false));
        list.add(new EventSummary(3, "2027-01-10", "RUN", "淡水河岸半程馬拉松", "新北市", "報名至 12/20 · 剩 15 天", true));
        list.add(new EventSummary(4, "2027-01-24", "HIKE", "合歡山雪地健行日", "南投縣", "報名至 1/10", false));
        list.add(new EventSummary(5, "2027-02-14", "RUN", "雙人情人節路跑", "台中市", "1/5 開放報名", false));
        list.add(new EventSummary(6, "2027-02-28", "BIKE", "花東縱谷單車挑戰", "台東縣", "1/15 開放報名", false));
        list.add(new EventSummary(7, "2027-03-08", "WATER", "墾丁海泳 1500 m", "屏東縣", "2/1 開放報名", false));
        list.add(new EventSummary(8, "2027-03-21", "HIKE", "玉山步道淨山健行", "南投縣", "2/10 開放報名", false));
        return list;
    }

    // 淡水河岸半程馬拉松的詳情 / Detail of the Tamsui half marathon
    static EventDetail detail() {
        EventDetail d = new EventDetail();
        d.id = 3;
        d.name = "淡水河岸半程馬拉松";
        d.sportType = "RUN";
        d.county = "新北市";
        d.dateLine = "2027/1/10 週日 06:30 起跑";
        d.rows.add(new InfoRow("地點", "新北市 淡水河岸自行車道（起終點：漁人碼頭）"));
        d.rows.add(new InfoRow("報名期間", "即日起至 12/20，額滿為止"));
        d.rows.add(new InfoRow("名額", "3,000 人 · 已報名約 2,410 人"));
        d.rows.add(new InfoRow("主辦", "示範用賽事，非真實活動"));
        d.divisions.add(new DivisionView(1, "21K", "報名費 NT$900", "關門時間 3 小時 30 分"));
        d.divisions.add(new DivisionView(2, "10K", "報名費 NT$700", "關門時間 1 小時 40 分"));
        d.divisions.add(new DivisionView(3, "5K", "報名費 NT$500", "適合第一次參賽"));
        d.bookmarked = true;
        d.remindDeadline = true;
        d.remindDayBefore = true;
        d.finisherBadge = "淡水河岸半馬 2027 完賽";
        d.finisherNote = "比賽當天在終點 200 m 內 GPS 打卡，或匯入 Strava／Garmin 紀錄且距離符合組別，就會點亮。";
        return d;
    }

    // 示範完賽成績（依組別）/ Demo finish time per division
    static String demoTime(String division) {
        switch (division) {
            case "10K": return "0:54:31";
            case "5K": return "0:29:47";
            default: return "1:52:08";
        }
    }
}

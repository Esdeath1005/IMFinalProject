package com.sportmap.trip;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 管理後台：行程安全事件紀錄（功能 #22）。瀏覽器打開 http://localhost:8080/admin/trip-alerts
 * 頁面樣式跟著管理後台首頁（工作包 K）；資料屬於工作包 I，所以程式放在 trip。
 *
 * Admin page listing trip safety events (feature #22). Open http://localhost:8080/admin/trip-alerts
 * It follows the admin home page's style (package K); the data belongs to package I, so the code lives in trip.
 */
@Controller
public class TripAlertAdminController {

    private final TripAlertRepository alerts;
    private final TripRepository trips;

    public TripAlertAdminController(TripAlertRepository alerts, TripRepository trips) {
        this.alerts = alerts;
        this.trips = trips;
    }

    @GetMapping("/admin/trip-alerts")
    public String list(Model model) {
        List<TripAlert> all = alerts.findAllByOrderByCreatedAtDescIdDesc();
        // 行程 id → 行程名稱 / Trip id → trip title
        Map<Long, String> titles = new HashMap<>();
        for (Trip t : trips.findAllById(all.stream().map(TripAlert::getTripId).distinct().toList())) {
            titles.put(t.getId(), t.getTitle());
        }
        model.addAttribute("alerts", all);
        model.addAttribute("titles", titles);
        model.addAttribute("labels", Map.of(
                TripAlert.Type.OVERDUE, "逾時提醒",
                TripAlert.Type.NOTIFIED, "通知聯絡人",
                TripAlert.Type.SOS, "緊急求救",
                TripAlert.Type.SAFE, "回報平安"));
        return "admin/trip-alerts";
    }
}

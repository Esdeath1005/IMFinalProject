package com.sportmap.admin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.sportmap.place.PlaceRepository;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 管理後台首頁：數據總覽（工作包 K）。瀏覽器打開 http://localhost:8080/admin
 * 目前的數字都從 places 表算；註冊人數、打卡數等要等第 1、3 份的資料表。
 *
 * Admin back-office home: the overview (package K). Open http://localhost:8080/admin
 * Every number is computed from the places table for now; sign-ups and check-ins wait for shares 1 and 3.
 */
@Controller
public class AdminController {

    private final PlaceRepository placeRepository;
    private final PlaceStats stats;
    private final AdminActionRepository actions;

    public AdminController(PlaceRepository placeRepository, PlaceStats stats, AdminActionRepository actions) {
        this.placeRepository = placeRepository;
        this.stats = stats;
        this.actions = actions;
    }

    @GetMapping("/admin")
    public String index(Model model) {
        // 各狀態的地點數（舊資料 status 是 null，算上架中）/ Places per status (null = listed)
        Map<PlaceStatus, Long> byStatus = new EnumMap<>(PlaceStatus.class);
        for (PlaceStatus s : PlaceStatus.values()) byStatus.put(s, 0L);
        for (Object[] row : stats.countByStatus()) {
            PlaceStatus s = row[0] == null ? PlaceStatus.LISTED : (PlaceStatus) row[0];
            byStatus.merge(s, (Long) row[1], Long::sum);
        }
        model.addAttribute("placeCount", placeRepository.count());
        model.addAttribute("byStatus", byStatus);
        model.addAttribute("countyCount", stats.countListedCounties());
        model.addAttribute("countyTotal", AdminLabels.COUNTIES.size());

        // 上架地點的運動比例，順序固定 / Sport share of listed places, in the fixed order
        Map<SportType, Long> bySport = new EnumMap<>(SportType.class);
        for (Object[] row : stats.countListedBySport()) bySport.put((SportType) row[0], (Long) row[1]);
        long listed = bySport.values().stream().mapToLong(Long::longValue).sum();
        List<Map<String, Object>> share = new ArrayList<>();
        for (SportType sport : AdminLabels.SPORT.keySet()) {
            long n = bySport.getOrDefault(sport, 0L);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", AdminLabels.SPORT.get(sport));
            item.put("color", AdminLabels.SPORT_COLOR.get(sport));
            item.put("count", n);
            item.put("pct", listed == 0 ? 0 : Math.round(n * 100.0 / listed));
            share.add(item);
        }
        model.addAttribute("share", share);
        // 地點最多的 5 個縣市 / The 5 counties with the most places
        model.addAttribute("topCounties", placeRepository.countByCounty().stream().limit(5).toList());
        model.addAttribute("actions", actions.findTop10ByOrderByCreatedAtDescIdDesc());
        return "admin/index";
    }
}

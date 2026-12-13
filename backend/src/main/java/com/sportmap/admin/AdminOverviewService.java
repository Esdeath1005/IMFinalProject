package com.sportmap.admin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.place.CountyCount;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 數據總覽的應用層（系統分析 P2，UC33 查看全站統計）：把資料存取層（PlaceStats、PlaceRepository、
 * AdminActionRepository）查到的數字整理成畫面要的樣子。目前只有地點；會員、打卡等第 1、3 份的資料表。
 *
 * Application layer for the overview (P2 in the system analysis, UC33 site statistics): shapes the numbers from
 * the data-access layer (PlaceStats, PlaceRepository, AdminActionRepository) for the page. Places only for now;
 * members and check-ins wait for shares 1 and 3.
 */
@Service
public class AdminOverviewService {

    // 一種運動在上架地點裡的數量和百分比 / One sport's count and share among listed places
    public record SportShare(String label, String color, long count, long pct) {
    }

    // 總覽頁要的全部數字 / Everything the overview page shows
    public record Overview(long placeCount, Map<PlaceStatus, Long> byStatus, long countyCount, int countyTotal,
                           List<SportShare> share, List<CountyCount> topCounties, List<AdminAction> actions) {
    }

    private final PlaceRepository places;
    private final PlaceStats stats;
    private final AdminActionRepository actions;

    public AdminOverviewService(PlaceRepository places, PlaceStats stats, AdminActionRepository actions) {
        this.places = places;
        this.stats = stats;
        this.actions = actions;
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        // 各狀態的地點數（舊資料 status 是 null，算上架中）/ Places per status (null = listed)
        Map<PlaceStatus, Long> byStatus = new EnumMap<>(PlaceStatus.class);
        for (PlaceStatus s : PlaceStatus.values()) byStatus.put(s, 0L);
        for (Object[] row : stats.countByStatus()) {
            PlaceStatus s = row[0] == null ? PlaceStatus.LISTED : (PlaceStatus) row[0];
            byStatus.merge(s, (Long) row[1], Long::sum);
        }

        // 上架地點的運動比例，順序固定 / Sport share of listed places, in the fixed order
        Map<SportType, Long> bySport = new EnumMap<>(SportType.class);
        for (Object[] row : stats.countListedBySport()) bySport.put((SportType) row[0], (Long) row[1]);
        long listed = bySport.values().stream().mapToLong(Long::longValue).sum();
        List<SportShare> share = new ArrayList<>();
        for (SportType sport : AdminLabels.SPORT.keySet()) {
            long n = bySport.getOrDefault(sport, 0L);
            share.add(new SportShare(AdminLabels.SPORT.get(sport), AdminLabels.SPORT_COLOR.get(sport), n,
                    listed == 0 ? 0 : Math.round(n * 100.0 / listed)));
        }

        return new Overview(places.count(), byStatus, stats.countListedCounties(), AdminLabels.COUNTIES.size(),
                share,
                // 地點最多的 5 個縣市 / The 5 counties with the most places
                places.countByCounty().stream().limit(5).toList(),
                actions.findTop10ByOrderByCreatedAtDescIdDesc());
    }
}

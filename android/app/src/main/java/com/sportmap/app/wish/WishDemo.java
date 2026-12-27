package com.sportmap.app.wish;

import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;

import java.time.LocalDate;
import java.util.ArrayList;

/**
 * 連不到後端時的示範願望，內容和原型一樣；畫面會標「示範資料」。
 * Demo wishes from the prototype, shown (labeled 示範資料) when the backend is unreachable.
 */
final class WishDemo {

    // 地點、年、月（0 = 還沒排）、實現日期、打卡方式 / Place, year, month (0 = none), fulfilled date, method
    private static final Object[][] ROWS = {
            {"合歡山主峰", 2026, 1, "2026-01-18", "GPS"},
            {"砂卡礑步道", 2026, 4, "2026-04-05", "MANUAL"},
            {"墾丁南灣", 2026, 7, null, null},
            {"七星山", 2026, 10, "2026-10-04", "GPS"},
            {"日月潭環湖", 2026, 10, "2026-10-25", "PHOTO"},
            {"太魯閣峽谷", 2026, 11, "2026-11-15", "GPS"},
            {"大佳河濱路跑", 2026, 11, "2026-11-29", "GPS"},
            {"阿里山大塔山", 2026, 12, null, null},
            {"淡水金色水岸自行車道", 2026, 12, null, null},
            {"玉山主峰", 2026, 0, null, null},
            {"石門水庫環湖", 2027, 3, null, null},
            {"秀姑巒溪泛舟", 2027, 7, null, null},
            {"大霸尖山", 2027, 0, null, null},
            {"合歡山主峰", 2025, 10, "2025-10-05", "GPS"},
            {"七星山", 2025, 12, "2025-12-05", "GPS"},
            {"小琉球浮潛", 2025, 8, null, null},
    };

    private WishDemo() {
    }

    static WishApi.YearWishes year(int year, LocalDate today) {
        WishApi.YearWishes out = new WishApi.YearWishes();
        out.year = year;
        out.wishes = new ArrayList<>();
        int lastTotal = 0;
        int lastDone = 0;
        for (Object[] row : ROWS) {
            int rowYear = (Integer) row[1];
            boolean done = row[3] != null;
            if (rowYear == year - 1) {
                lastTotal++;
                lastDone += done ? 1 : 0;
            }
            if (rowYear != year) {
                continue;
            }
            WishApi.Wish w = new WishApi.Wish();
            Place place = placeNamed((String) row[0]);
            w.placeId = place.id;
            w.placeName = place.name;
            w.county = place.county;
            w.sport = place.sportType;
            w.targetYear = rowYear;
            w.targetMonth = (Integer) row[2] == 0 ? null : (Integer) row[2];
            w.fulfilledAt = done ? row[3] + "T12:00:00" : null;
            w.method = (String) row[4];
            w.verified = done ? !"MANUAL".equals(row[4]) : null;
            w.overdue = !done && WishlistFragment.isPast(rowYear, w.targetMonth, today);
            out.wishes.add(w);
            out.total++;
            out.fulfilled += done ? 1 : 0;
        }
        out.ratePercent = percent(out.fulfilled, out.total);
        out.lastYearRatePercent = lastTotal == 0 ? null : percent(lastDone, lastTotal);
        return out;
    }

    private static int percent(int done, int total) {
        return total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
    }

    private static Place placeNamed(String name) {
        for (Place p : DemoData.places()) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        throw new IllegalStateException("示範地點不存在 / Unknown demo place: " + name);
    }
}

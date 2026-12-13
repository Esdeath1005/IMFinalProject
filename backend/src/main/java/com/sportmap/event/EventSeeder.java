package com.sportmap.event;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.SportType;
import com.sportmap.social.MemberRepository;

/**
 * 啟動時放入示範賽事（資料表是空的才放）。賽事都是虛構的，名稱與 App 原本的示範資料相同。
 * 在 SocialSeeder 之後執行，因為收藏要用到會員「我」。
 *
 * Seeds the made-up demo events when the table is empty (same names as the app's former demo data).
 * Runs after SocialSeeder because the bookmark needs the member 我.
 */
@Component
public class EventSeeder {

    private final SportEventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventBookmarkRepository bookmarkRepository;
    private final MemberRepository memberRepository;

    public EventSeeder(SportEventRepository eventRepository, EventDivisionRepository divisionRepository,
                       EventBookmarkRepository bookmarkRepository, MemberRepository memberRepository) {
        this.eventRepository = eventRepository;
        this.divisionRepository = divisionRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.memberRepository = memberRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(2)
    @Transactional
    public void seed() {
        if (eventRepository.count() > 0) {
            return;
        }
        // 名稱、運動、縣市、日期、時間、地點、開放報名、截止、名額、已報名、完賽徽章
        // Name, sport, county, date, time, venue, opens, closes, quota, registered, finisher badge
        event("日月潭環湖自行車節", SportType.BIKE, "南投縣", d(2026, 12, 20), "07:00", "向山遊客中心",
                d(2026, 10, 1), d(2026, 11, 30), 2000, 2000, "日月潭騎士 2026");
        event("北海岸冬泳挑戰", SportType.WATER, "新北市", d(2026, 12, 27), "09:00", "福隆海水浴場",
                d(2026, 11, 1), d(2026, 12, 15), 600, 412, "冬泳勇者 2026");
        SportEvent tamsui = event("淡水河岸半程馬拉松", SportType.RUN, "新北市", d(2027, 1, 10), "06:30",
                "淡水河岸自行車道（起終點：漁人碼頭）", d(2026, 11, 15), d(2026, 12, 20), 3000, 2410, "淡水河岸半馬 2027 完賽");
        event("合歡山雪地健行日", SportType.HIKE, "南投縣", d(2027, 1, 24), "07:00", "松雪樓",
                d(2026, 12, 1), d(2027, 1, 10), 300, 128, "雪地健行者 2027");
        event("雙人情人節路跑", SportType.RUN, "台中市", d(2027, 2, 14), "07:00", "台中都會公園",
                d(2027, 1, 5), d(2027, 2, 1), 1500, 0, "情人節雙人跑 2027");
        event("花東縱谷單車挑戰", SportType.BIKE, "台東縣", d(2027, 2, 28), "06:30", "池上伯朗大道",
                d(2027, 1, 15), d(2027, 2, 15), 1200, 0, "縱谷騎士 2027");
        event("墾丁海泳 1500 m", SportType.WATER, "屏東縣", d(2027, 3, 8), "08:00", "墾丁南灣",
                d(2027, 2, 1), d(2027, 2, 28), 800, 0, "墾丁海泳 2027 完賽");
        event("玉山步道淨山健行", SportType.HIKE, "南投縣", d(2027, 3, 21), "06:00", "塔塔加遊客中心",
                d(2027, 2, 10), d(2027, 3, 10), 200, 0, "玉山守護者 2027");

        // 「我」已經收藏淡水半馬 / 我 has already bookmarked the Tamsui half marathon
        memberRepository.findByUserId(CurrentUser.DEMO_USER_ID).ifPresent(me -> bookmarkRepository.save(new EventBookmark(tamsui, me)));
    }

    private SportEvent event(String name, SportType sport, String county, LocalDate date, String time, String venue,
                             LocalDate opens, LocalDate closes, int quota, int registered, String badge) {
        SportEvent e = eventRepository.save(new SportEvent(name, sport, county, date, LocalTime.parse(time), venue,
                opens, closes, quota, registered, badge));
        // 依運動放組別：名稱、報名費、說明、示範完賽成績 / Divisions per sport: name, fee, note, demo finish time
        String[][] divisions = switch (sport) {
            case RUN -> new String[][]{{"21K", "900", "關門時間 3 小時 30 分", "1:52:08"},
                    {"10K", "700", "關門時間 1 小時 40 分", "0:54:31"}, {"5K", "500", "適合第一次參賽", "0:29:47"}};
            case BIKE -> new String[][]{{"挑戰組", "1200", "全程約 100 km，需自備公路車", "3:41:20"},
                    {"休閒組", "600", "全程約 30 km，可現場租車", "1:35:12"}};
            case WATER -> new String[][]{{"1500 m", "800", "需有 1500 m 游泳能力", "0:38:45"},
                    {"500 m", "500", "可穿防寒衣", "0:14:02"}};
            case HIKE -> new String[][]{{"全程", "600", "約 8 小時，需有高山經驗", "7:12:00"},
                    {"半程", "400", "約 4 小時，新手友善", "3:48:30"}};
        };
        for (int i = 0; i < divisions.length; i++) {
            String[] dv = divisions[i];
            divisionRepository.save(new EventDivision(e, dv[0], Integer.parseInt(dv[1]), dv[2], dv[3], i));
        }
        return e;
    }

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }
}

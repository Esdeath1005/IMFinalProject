package com.sportmap.stats;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.SportType;

/**
 * 【暫時】示範使用者沒有示範打卡時，產生大約兩年的打卡紀錄，讓統計圖表和成就有東西可以看。
 * 用固定的亂數種子，所以每次產生的內容都一樣（只跟今天的日期有關）。第 3 份做好後連同 SampleCheckin 一起刪掉。
 *
 * [Temporary] When the demo user has no sample check-ins, generates about two years of them so the charts and
 * achievements have something to show. A fixed random seed makes the result repeatable (it only depends on today's
 * date). Delete together with SampleCheckin once share 3 is done.
 */
@Component
@Order(4)
public class SampleCheckinSeeder implements CommandLineRunner {

    // 固定的亂數種子：每次產生一樣的資料 / Fixed seed so the data is the same every time
    static final long SEED = 2026L;

    private final SampleCheckinRepository repository;
    private final PlaceRepository placeRepository;

    public SampleCheckinSeeder(SampleCheckinRepository repository, PlaceRepository placeRepository) {
        this.repository = repository;
        this.placeRepository = placeRepository;
    }

    @Override
    public void run(String... args) {
        long user = CurrentUser.DEMO_USER_ID;
        if (repository.countByUserId(user) > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        // 從 23 個月前的 1 號到昨天，這樣「今年」和「去年」都有資料 / From the 1st, 23 months ago, to yesterday
        LocalDate from = today.minusMonths(23).withDayOfMonth(1);
        repository.saveAll(plan(user, placeRepository.findAll(), from, today.minusDays(1)));
    }

    /**
     * 產生示範打卡：週末比較常運動；夏天才有水上活動；路跑多在清晨或晚上，配速每個月慢慢進步。
     * Builds sample check-ins: more activity on weekends, water sports only in summer, runs mostly at dawn or in
     * the evening with the pace slowly improving month by month.
     */
    static List<SampleCheckin> plan(long userId, List<Place> places, LocalDate from, LocalDate to) {
        Random r = new Random(SEED);
        Map<SportType, List<Place>> bySport = new EnumMap<>(SportType.class);
        for (SportType s : SportType.values()) {
            bySport.put(s, new ArrayList<>());
        }
        for (Place p : places) {
            bySport.get(p.getSportType()).add(p);
        }
        List<SampleCheckin> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (r.nextDouble() >= (weekend ? 0.42 : 0.11)) {
                continue;
            }
            SportType sport = pickSport(r, d.getMonthValue());
            List<Place> candidates = bySport.get(sport);
            if (candidates.isEmpty()) {
                continue;
            }
            Place place = pickPlace(r, sport, candidates);
            LocalDateTime at = d.atTime(pickHour(r, sport), 15 * r.nextInt(4));
            boolean verified = r.nextDouble() < 0.92;

            Double km = null;
            Integer climb = null;
            Integer minutes = null;
            switch (sport) {
                case RUN -> {
                    if (place.getDistanceKm() == null || place.getDistanceKm() < 20) {
                        km = round1(5 + r.nextDouble() * 7);   // 平常練跑 5～12 km / Regular runs of 5–12 km
                    }
                    double runKm = km != null ? km : place.getDistanceKm();
                    long month = ChronoUnit.MONTHS.between(from.withDayOfMonth(1), d.withDayOfMonth(1));
                    // 配速（秒／公里）每月快約 2.3 秒 / Pace in s/km improves about 2.3 s a month
                    double pace = 385 - 2.3 * month + r.nextGaussian() * 6;
                    minutes = (int) Math.round(runKm * pace / 60);
                }
                case HIKE -> {
                    if (place.getDistanceKm() == null) {
                        km = round1(4 + r.nextDouble() * 6);
                    }
                    if (place.getClimbM() == null) {
                        climb = 150 + 10 * r.nextInt(31);   // 150～450 m
                    }
                }
                case BIKE -> {
                    if (place.getDistanceKm() == null) {
                        km = round1(15 + r.nextDouble() * 25);
                    }
                }
                case WATER -> minutes = 60 + 15 * r.nextInt(7);
            }
            out.add(new SampleCheckin(userId, place.getId(), at, km, climb, minutes, verified));
        }
        return out;
    }

    // 依月份挑運動：水上活動只在 5～10 月，冬天多登山 / Sport by month: water only May–Oct, more hiking in winter
    private static SportType pickSport(Random r, int month) {
        double hike = month >= 11 || month <= 3 ? 0.30 : 0.18;
        double water = month >= 6 && month <= 9 ? 0.28 : (month == 5 || month == 10 ? 0.10 : 0);
        double run = 0.38;
        double bike = 0.30;
        double x = r.nextDouble() * (hike + water + run + bike);
        if (x < hike) {
            return SportType.HIKE;
        }
        x -= hike;
        if (x < water) {
            return SportType.WATER;
        }
        x -= water;
        return x < run ? SportType.RUN : SportType.BIKE;
    }

    // 住台北：常去家附近的地點，偶爾出遠門 / Lives in Taipei: mostly nearby places, sometimes far away
    private static Place pickPlace(Random r, SportType sport, List<Place> candidates) {
        String home = switch (sport) {
            case RUN -> "大佳河濱路跑";
            case BIKE -> "淡水金色水岸自行車道";
            case HIKE -> r.nextBoolean() ? "七星山" : "基隆山";
            default -> null;
        };
        double homeChance = switch (sport) {
            case RUN -> 0.75;
            case BIKE -> 0.60;
            case HIKE -> 0.40;
            default -> 0;
        };
        if (home != null && r.nextDouble() < homeChance) {
            for (Place p : candidates) {
                if (home.equals(p.getName())) {
                    return p;
                }
            }
        }
        return candidates.get(r.nextInt(candidates.size()));
    }

    // 開始時間：路跑多在清晨或晚上 / Start hour: runs mostly at dawn or in the evening
    private static int pickHour(Random r, SportType sport) {
        double x = r.nextDouble();
        return switch (sport) {
            case RUN -> x < 0.55 ? 5 + r.nextInt(2) : (x < 0.85 ? 18 + r.nextInt(3) : 7 + r.nextInt(3));
            case HIKE -> 6 + r.nextInt(3);
            case BIKE -> 7 + r.nextInt(4);
            default -> 9 + r.nextInt(6);
        };
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}

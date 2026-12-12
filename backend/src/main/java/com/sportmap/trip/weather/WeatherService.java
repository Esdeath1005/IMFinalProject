package com.sportmap.trip.weather;

import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.sportmap.place.Place;

/**
 * 天氣預報（功能 #23），資料來自中央氣象署開放資料「鄉鎮天氣預報－未來 3 天」：溫度逐時、降雨機率每 3 小時一段。
 * 地點 5 公里內有「育樂（登山）天氣預報」的預報點時（例如合歡山），改用登山預報（12 小時一段），
 * 因為鄉鎮預報代表聚落，不是山頂（2026-12-12 實測：仁愛鄉 27°C，合歡山 9°C）。
 *
 * 授權碼從環境變數 CWA_API_KEY 讀（application.yml 的 sportmap.cwa.api-key），不能寫進程式或 GitHub。
 * 沒有授權碼、氣象署連不到、或地點沒有鄉鎮資料時，回傳 demo = true 的示範資料，App 會標「示範資料」，
 * 所以沒申請授權碼的組員也能正常開發。同一個鄉鎮 30 分鐘內只問氣象署一次。
 *
 * Weather forecast (feature #23) from the Central Weather Administration's 3-day township forecast (hourly
 * temperature, 3-hour rain chance). It describes the township's settlement, not a summit; high mountains need the
 * mountain (recreation) forecast.
 * The key comes from the CWA_API_KEY environment variable and must never be committed. Without a key, when CWA
 * is unreachable, or when a place has no township, the answer is demo data with demo = true, which the app labels,
 * so teammates without a key can still work. Each township is fetched at most once per 30 minutes.
 */
@Service
public class WeatherService {

    static final String SOURCE = "中央氣象署 鄉鎮天氣預報（溫度逐時，降雨機率 3 小時一段）";
    static final String MOUNTAIN_SOURCE = "中央氣象署 育樂（登山）天氣預報，12 小時一段";
    /**
     * 登山預報的資料集：育樂區未來 1 週逐 12 小時（2026-12-12 用真的資料確認有合歡山）。
     * F-B0053-031 是同樣的地點但逐 24 小時，比較粗，所以不用。
     * Mountain dataset: recreation areas, 1 week in 12-hour periods (confirmed with real data to include 合歡山).
     * F-B0053-031 covers the same spots in 24-hour periods, which is coarser, so it is not used.
     */
    static final String MOUNTAIN_DATASET = "F-B0053-033";
    /** 地點離登山預報點多近才用它（公里）/ How close a place must be to a mountain spot to use it, in km */
    static final double MOUNTAIN_MAX_KM = 5;
    private static final Duration MOUNTAIN_CACHE_FOR = Duration.ofMinutes(60);
    private static final Duration CACHE_FOR = Duration.ofMinutes(30);
    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final String apiKey;
    private final String baseUrl;
    private final String fileBaseUrl;
    // 登山預報整份（所有預報點）上次拿到的時間與內容 / The whole mountain forecast (all spots) and when it was fetched
    private volatile LocalDateTime mountainAt;
    private volatile List<MountainForecastParser.Spot> mountainSpots;
    // 會跟著轉址（氣象署的檔案型 API 會轉到真正的檔案位置）/ Follows redirects (the CWA file API redirects to the file)
    // 讀取最多等 15 秒，氣象署沒回應時 App 不會一直轉圈 / Wait at most 15 s, so a silent CWA never hangs the app
    private final RestClient http = RestClient.builder()
            .requestFactory(requestFactory())
            .build();

    private static JdkClientHttpRequestFactory requestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }

    /** 登山預報讀取失敗後，隔多久才再試（期間直接用鄉鎮預報）/ After a mountain-forecast failure, wait this long before retrying */
    static final Duration MOUNTAIN_RETRY_AFTER = Duration.ofMinutes(5);
    private volatile LocalDateTime mountainFailedAt;
    // 鄉鎮 → 上次拿到的資料 / Township → last answer from CWA
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    private record Cached(LocalDateTime at, List<HourForecast> hours) {
    }

    public WeatherService(@Value("${sportmap.cwa.api-key:}") String apiKey,
                          @Value("${sportmap.cwa.base-url:https://opendata.cwa.gov.tw/api/v1/rest/datastore/}") String baseUrl,
                          @Value("${sportmap.cwa.file-base-url:https://opendata.cwa.gov.tw/fileapi/v1/opendataapi/}") String fileBaseUrl) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.baseUrl = baseUrl;
        this.fileBaseUrl = fileBaseUrl;
    }

    public boolean hasKey() {
        return !apiKey.isEmpty();
    }

    /**
     * 這個地點某一天的預報；date 是 null 就給接下來 24 小時。
     * The forecast for a place on one day, or the next 24 hours when date is null.
     */
    public WeatherForecast forecast(Place place, LocalDate date, LocalDateTime now) {
        String area = place.getCounty() + (place.getTownship() != null ? place.getTownship() : "");
        String dataset = CwaDatasets.threeDay(place.getCounty());
        if (place.getTownship() == null || dataset == null) {
            return demo(place, area, date, now, "這個地點沒有鄉鎮資料，先顯示示範資料");
        }
        if (!hasKey()) {
            return demo(place, area, date, now, "還沒設定氣象署授權碼（CWA_API_KEY），先顯示示範資料");
        }
        // 山區先找 5 公里內的登山預報點；鄉鎮預報代表聚落，山頂會差很多
        // Mountains first: a mountain spot within 5 km; the township forecast describes the settlement, not the summit
        try {
            MountainForecastParser.Spot spot = MountainForecastParser.nearest(mountainSpots(now),
                    place.getLatitude(), place.getLongitude(), MOUNTAIN_MAX_KM);
            if (spot == null) {
                log.info("{} 附近 {} 公里內沒有登山預報點，用鄉鎮預報 / No mountain spot within {} km of {}",
                        place.getName(), MOUNTAIN_MAX_KM, MOUNTAIN_MAX_KM, place.getName());
            } else if (spot.periods().isEmpty()) {
                // 有預報點但讀不到任何時段，可能是格式變了；用鄉鎮預報，不要回傳空的
                // The spot has no periods we can read (the format may have changed); use the township forecast instead
                log.warn("登山預報點 {} 讀不到任何時段，改用鄉鎮預報 / Mountain spot {} has no readable periods",
                        spot.name(), spot.name());
            } else {
                List<HourForecast> picked = pickPeriods(spot.periods(), date, now);
                String note = picked.isEmpty() ? "登山預報只有未來 1 週" : null;
                return new WeatherForecast(place.getName(), "育樂區 " + spot.name(), MOUNTAIN_SOURCE, now, false, 12,
                        note, picked);
            }
        } catch (Exception e) {
            // 登山預報失敗就退回鄉鎮預報 / Fall back to the township forecast
            log.warn("登山預報讀取失敗，改用鄉鎮預報 / Mountain forecast failed, using the township forecast: {}", describe(e));
        }
        List<HourForecast> all;
        try {
            all = hours(dataset, place.getTownship(), now);
        } catch (Exception e) {
            // 不要把網址印出來，網址裡有授權碼 / Do not log the URL: it contains the key
            log.warn("氣象署預報讀取失敗 / CWA forecast failed: {}", describe(e));
            return demo(place, area, date, now, "氣象署暫時連不到，先顯示示範資料");
        }
        List<HourForecast> picked = pick(all, date, now);
        String note = picked.isEmpty() ? "鄉鎮預報只有未來 3 天，出發前 3 天內再來看" : null;
        return new WeatherForecast(place.getName(), area, SOURCE, now, false, 1, note, picked);
    }

    private List<HourForecast> hours(String dataset, String township, LocalDateTime now) throws Exception {
        String cacheKey = dataset + "/" + township;
        Cached c = cache.get(cacheKey);
        if (c != null && c.at().plus(CACHE_FOR).isAfter(now)) {
            return c.hours();
        }
        String url = baseUrl + dataset
                + "?Authorization=" + enc(apiKey)
                + "&format=JSON"
                + "&LocationName=" + enc(township)
                + "&ElementName=" + enc(CwaForecastParser.TEMPERATURE + "," + CwaForecastParser.WEATHER + "," + CwaForecastParser.RAIN);
        String json = fetchUtf8(url);
        List<HourForecast> parsed = CwaForecastParser.parse(json, township);
        cache.put(cacheKey, new Cached(now, parsed));
        return parsed;
    }

    // 登山預報整份，1 小時內只拿一次 / The whole mountain forecast, fetched at most once an hour
    private List<MountainForecastParser.Spot> mountainSpots(LocalDateTime now) throws Exception {
        if (mountainSpots != null && mountainAt.plus(MOUNTAIN_CACHE_FOR).isAfter(now)) {
            return mountainSpots;
        }
        // 剛失敗過就先不要再試，免得每次查天氣都多等一次 / Just failed: skip it for a while so each request does not wait again
        if (mountainFailedAt != null && mountainFailedAt.plus(MOUNTAIN_RETRY_AFTER).isAfter(now)) {
            return mountainSpots != null ? mountainSpots : List.of();
        }
        String url = fileBaseUrl + MOUNTAIN_DATASET + "?Authorization=" + enc(apiKey) + "&downloadType=WEB&format=JSON";
        String json;
        try {
            json = fetchUtf8(url);
        } catch (Exception e) {
            mountainFailedAt = now;
            throw e;
        }
        mountainFailedAt = null;
        List<MountainForecastParser.Spot> spots = MountainForecastParser.parse(json);
        log.info("登山預報載入 {} 個預報點（{} 字元）/ Mountain forecast loaded: {} spots ({} chars)",
                spots.size(), json == null ? 0 : json.length(), spots.size(), json == null ? 0 : json.length());
        mountainSpots = spots;
        mountainAt = now;
        return spots;
    }

    /**
     * 讀氣象署的回應，一律當 UTF-8。檔案型 API 不標 charset，交給預設會變成亂碼（2026-12-12 實測）。
     * Read a CWA response as UTF-8. The file API sends no charset, and the default decoding garbles Chinese
     * (seen on 2026-12-12).
     */
    private String fetchUtf8(String url) {
        byte[] body = http.get().uri(java.net.URI.create(url)).retrieve().body(byte[].class);
        return body == null ? "" : new String(body, StandardCharsets.UTF_8);
    }

    /**
     * 錯誤說明：類別名稱，加上氣象署回的 HTTP 狀態碼。不印網址，因為網址裡有授權碼。
     * An error description: the class name plus CWA's HTTP status. Never the URL, which contains the key.
     */
    static String describe(Exception e) {
        if (e instanceof RestClientResponseException r) {
            return e.getClass().getSimpleName() + " HTTP " + r.getStatusCode().value();
        }
        return e.getClass().getSimpleName() + (e.getCause() != null ? " ← " + e.getCause().getClass().getSimpleName() : "");
    }

    /**
     * 12 小時一段的預報：指定日期就取「前一晚 18 時起」到當天結束，清晨出發才看得到前一晚那段；沒指定就取現在起 24 小時。
     * 12-hour periods: for a date, from 18:00 the evening before to the end of the day, so an early start sees the
     * overnight period; otherwise the next 24 hours.
     */
    static List<HourForecast> pickPeriods(List<HourForecast> all, LocalDate date, LocalDateTime now) {
        List<HourForecast> out = new ArrayList<>();
        for (HourForecast h : all) {
            boolean keep = date != null
                    ? !h.time().isBefore(date.minusDays(1).atTime(18, 0)) && h.time().isBefore(date.plusDays(1).atStartOfDay())
                    : !h.time().isBefore(now.minusHours(12)) && h.time().isBefore(now.plusHours(24));
            if (keep) {
                out.add(h);
            }
        }
        return out;
    }

    // 指定日期就取那天；沒指定就取現在起 24 小時 / That day, or the next 24 hours
    static List<HourForecast> pick(List<HourForecast> all, LocalDate date, LocalDateTime now) {
        List<HourForecast> out = new ArrayList<>();
        for (HourForecast h : all) {
            boolean keep = date != null
                    ? h.time().toLocalDate().equals(date)
                    : !h.time().isBefore(now.minusHours(3)) && h.time().isBefore(now.plusHours(24));
            if (keep) {
                out.add(h);
            }
        }
        return out;
    }

    /**
     * 示範資料：與 UI 原型相同的合歡山清晨（05～10 時）。
     * Demo data: the prototype's early morning on Hehuan (05:00-10:00).
     */
    static WeatherForecast demo(Place place, String area, LocalDate date, LocalDateTime now, String note) {
        LocalDate day = date != null ? date : now.toLocalDate();
        int[][] h = {{5, -2}, {6, -1}, {7, 0}, {8, 3}, {9, 5}, {10, 7}};
        String[] w = {"晴", "晴", "晴", "晴", "多雲", "多雲"};
        List<HourForecast> hours = new ArrayList<>();
        for (int i = 0; i < h.length; i++) {
            hours.add(new HourForecast(day.atTime(h[i][0], 0), h[i][1], w[i], 10, h[i][1]));
        }
        return new WeatherForecast(place.getName(), area, "示範資料", now, true, 1, note, hours);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}

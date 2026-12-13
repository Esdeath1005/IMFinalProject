package com.sportmap;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.sun.net.httpserver.HttpServer;

/**
 * 有授權碼時：在測試裡開一個假的氣象署伺服器回傳樣本，確認整條路（網址、參數、解析、篩選日期）都對。
 * With a key: a fake CWA server inside the test returns the sample, checking the URL, parameters, parsing and
 * date filter end to end.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WeatherFromCwaTest {

    private static final List<String> REQUESTS = new ArrayList<>();
    private static HttpServer server;

    @DynamicPropertySource
    static void fakeCwa(DynamicPropertyRegistry registry) throws Exception {
        String township = WeatherTest.sample();
        String mountain = new String(new org.springframework.core.io.ClassPathResource("cwa/F-B0053-033-sample.json")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getRawPath();
            REQUESTS.add(URLDecoder.decode(path + "?" + exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8));
            // 檔案型（登山）先轉址到真正的檔案，跟氣象署一樣 / The file (mountain) API redirects to the file, like CWA does
            if (path.startsWith("/file/")) {
                exchange.getResponseHeaders().add("Location", "/files/mountain.json");
                exchange.sendResponseHeaders(302, -1);
                exchange.close();
                return;
            }
            byte[] bytes = (path.startsWith("/files/") ? mountain : township).getBytes(StandardCharsets.UTF_8);
            // 檔案下載不標 JSON 也不標 charset（真的氣象署讀出亂碼的情況），程式要自己用 UTF-8 讀
            // A file download with neither JSON type nor charset (what made real CWA data garbled); the code must read UTF-8
            exchange.getResponseHeaders().add("Content-Type",
                    path.startsWith("/files/") ? "application/octet-stream" : "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        registry.add("sportmap.cwa.api-key", () -> "TEST-KEY");
        registry.add("sportmap.cwa.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/");
        registry.add("sportmap.cwa.file-base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/file/");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void mountainPlacesUseTheMountainForecast() throws Exception {
        // 合歡山主峰：5 公里內有「合歡山」登山預報點 / Hehuan main peak has the 合歡山 mountain spot within 5 km
        mockMvc.perform(get("/api/weather").param("placeId", "1").param("date", "2026-12-19"))
                .andExpect(jsonPath("$.demo", is(false)))
                .andExpect(jsonPath("$.periodHours", is(12)))
                .andExpect(jsonPath("$.area", is("育樂區 合歡山")))   // 不能是亂碼 / Must not be mojibake
                // 前一晚 18 時那段也要，清晨出發才看得到 / Includes the overnight period for an early start
                .andExpect(jsonPath("$.hours", hasSize(3)))
                .andExpect(jsonPath("$.hours[0].time", is("2026-12-18T18:00:00")))
                .andExpect(jsonPath("$.hours[0].temperature", is(-2)));
        assertTrue(REQUESTS.stream().anyMatch(r -> r.startsWith("/file/F-B0053-033?") && r.contains("Authorization=TEST-KEY")),
                REQUESTS.toString());
    }

    @Test
    void emptyMountainSpotFallsBackToTownship() throws Exception {
        // 阿里山大塔山旁邊的「阿里山」預報點沒有資料，改用鄉鎮預報（嘉義縣阿里山鄉）
        // The 阿里山 spot next to 阿里山大塔山 has no data, so the township forecast is used
        mockMvc.perform(get("/api/weather").param("placeId", "30").param("date", "2026-12-19"))
                .andExpect(jsonPath("$.periodHours", is(1)))
                .andExpect(jsonPath("$.area", is("嘉義縣阿里山鄉")));
    }

    @Test
    void otherPlacesUseTheTownshipForecast() throws Exception {
        // 玉山主峰離合歡山很遠，用信義鄉的鄉鎮預報 / Yushan is far from 合歡山, so it uses the 信義鄉 township forecast
        mockMvc.perform(get("/api/weather").param("placeId", "2").param("date", "2026-12-19"))
                .andExpect(jsonPath("$.demo", is(false)))
                .andExpect(jsonPath("$.periodHours", is(1)))
                .andExpect(jsonPath("$.area", is("南投縣信義鄉")))
                .andExpect(jsonPath("$.hours", hasSize(3)))   // 12/20 那筆被篩掉 / The 12/20 entry is filtered out
                .andExpect(jsonPath("$.hours[2].weather", is("多雲短暫雨")))
                .andExpect(jsonPath("$.hours[2].rainChance", is(60)));
        assertTrue(REQUESTS.stream().anyMatch(r -> r.startsWith("/F-D0047-021?") && r.contains("LocationName=信義鄉")),
                REQUESTS.toString());

        // 超過 3 天沒有預報，不是示範資料而是說明 / Beyond 3 days: a note, not demo data
        mockMvc.perform(get("/api/weather").param("placeId", "2").param("date", "2027-01-30"))
                .andExpect(jsonPath("$.demo", is(false)))
                .andExpect(jsonPath("$.hours", hasSize(0)))
                .andExpect(jsonPath("$.note", is("鄉鎮預報只有未來 3 天，出發前 3 天內再來看")));
        // 同一個鄉鎮 30 分鐘內只問一次 / The same township is fetched once per 30 minutes
        assertTrue(REQUESTS.stream().filter(r -> r.contains("LocationName=信義鄉")).count() == 1, REQUESTS.toString());
    }
}

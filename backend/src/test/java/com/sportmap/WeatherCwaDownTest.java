package com.sportmap;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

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
 * 氣象署壞掉時：回示範資料，而且登山預報失敗後 5 分鐘內不再重試（不會每次查天氣都多等一次）。
 * When CWA is broken: demo data comes back, and after a mountain-forecast failure it is not retried for
 * 5 minutes, so each weather request does not wait for it again.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WeatherCwaDownTest {

    private static final AtomicInteger MOUNTAIN_CALLS = new AtomicInteger();
    private static HttpServer server;

    @DynamicPropertySource
    static void brokenCwa(DynamicPropertyRegistry registry) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if (exchange.getRequestURI().getPath().startsWith("/file/")) {
                MOUNTAIN_CALLS.incrementAndGet();
            }
            exchange.sendResponseHeaders(500, -1);   // 氣象署錯誤 / CWA error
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
    void brokenCwaGivesDemoDataAndIsNotRetriedAtOnce() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/weather").param("placeId", "1"))
                    .andExpect(jsonPath("$.demo", is(true)))
                    .andExpect(jsonPath("$.note", is("氣象署暫時連不到，先顯示示範資料")));
        }
        assertEquals(1, MOUNTAIN_CALLS.get());
    }
}

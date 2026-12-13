package com.sportmap.auth;

import static com.sportmap.auth.TestApi.postJson;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * /api/auth/** 的 IP 頻率限制。這裡把上限設成 3 次，其他測試類別用很高的上限。
 * Per-IP limit on /api/auth/**. The limit is 3 here; other test classes use a very high one.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ratelimit;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "app.auth.rate-limit-per-minute=3"})
@AutoConfigureMockMvc
class AuthRateLimitTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void fourthAuthRequestInAMinuteIsLimited() throws Exception {
        Map<String, String> body = Map.of("email", "someone@example.com");
        for (int i = 0; i < 3; i++) {
            mvc.perform(postJson("/api/auth/forgot-password", body)).andExpect(status().isOk());
        }
        mvc.perform(postJson("/api/auth/forgot-password", body))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code", is("RATE_LIMITED")))
                .andExpect(header().exists("Retry-After"));
        // 其他 API 不受影響 / Other APIs are not limited
        mvc.perform(get("/api/places")).andExpect(status().isOk());
    }
}

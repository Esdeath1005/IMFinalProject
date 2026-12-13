package com.sportmap;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 骨架冒煙測試：確認後端能啟動、API 能回資料。
 * Skeleton smoke tests: the backend starts and the APIs answer.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiSmokeTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthIsOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ok")));
    }

    @Test
    void placesAreSeeded() throws Exception {
        mockMvc.perform(get("/api/places"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(39)));
    }

    @Test
    void placesCanBeFilteredBySport() throws Exception {
        mockMvc.perform(get("/api/places").param("sport", "HIKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sportType", everyItem(is("HIKE"))));
    }

    @Test
    void placesCanBeFilteredByCountyAndSport() throws Exception {
        mockMvc.perform(get("/api/places").param("county", "南投縣").param("sport", "HIKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("合歡山主峰", "玉山主峰")));
    }

    @Test
    void placesCanBeSearchedByText() throws Exception {
        // 「秀林」只出現在鄉鎮欄位 / 秀林 only appears in the township field
        mockMvc.perform(get("/api/places").param("q", "秀林"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("太魯閣峽谷", "砂卡礑步道")));
        mockMvc.perform(get("/api/places").param("q", "  "))
                .andExpect(jsonPath("$", hasSize(39)));
    }

    @Test
    void everyMainIslandCountyHasPlaces() throws Exception {
        mockMvc.perform(get("/api/places/counties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(19)))
                .andExpect(jsonPath("$[0].placeCount", is(3)));
    }

    @Test
    void placeDetailHasElevationDistanceAndDifficulty() throws Exception {
        mockMvc.perform(get("/api/places/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("合歡山主峰")))
                .andExpect(jsonPath("$.township", is("仁愛鄉")))
                .andExpect(jsonPath("$.elevationM", is(3417)))
                .andExpect(jsonPath("$.distanceKm", is(2.2)))
                .andExpect(jsonPath("$.climbM", is(312)))
                .andExpect(jsonPath("$.difficulty", is("入門")));
    }

    @Test
    void unknownPlaceIs404() throws Exception {
        mockMvc.perform(get("/api/places/9999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminPageShowsPlaceCount() throws Exception {
        mockMvc.perform(get("/admin").with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("地點總數")));
    }
}

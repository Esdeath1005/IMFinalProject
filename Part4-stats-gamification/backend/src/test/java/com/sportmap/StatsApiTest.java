package com.sportmap;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * 統計 API 測試（工作包 F）/ Statistics API tests (work package F).
 */
@SpringBootTest
@AutoConfigureMockMvc
class StatsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sampleCheckinsAreSeededAndYearHasTwelveBars() throws Exception {
        mockMvc.perform(get("/api/stats?range=year"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.range", is("year")))
                .andExpect(jsonPath("$.bars", hasSize(12)))
                .andExpect(jsonPath("$.bars[0]", hasSize(4)))
                .andExpect(jsonPath("$.heat", hasSize(4)))
                .andExpect(jsonPath("$.demo", is(true)));
        // 去年一整年一定有示範打卡 / Last year always has sample check-ins
        String json = mockMvc.perform(get("/api/stats?range=year&date=" + java.time.LocalDate.now().minusYears(1)
                        .withMonth(12).withDayOfMonth(31)))
                .andReturn().getResponse().getContentAsString();
        int count = JsonPath.read(json, "$.current.checkins");
        org.junit.jupiter.api.Assertions.assertTrue(count > 20, "示範打卡太少 / too few sample check-ins: " + count);
    }

    @Test
    void unknownRangeIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/stats?range=decade")).andExpect(status().isBadRequest());
    }

    @Test
    void aNewCheckinChangesTheStats() throws Exception {
        // 用 2030 年，示範資料不會碰到 / Use 2030 so the sample data does not interfere
        String week = "/api/stats?range=week&date=2030-06-05";
        mockMvc.perform(get(week)).andExpect(jsonPath("$.current.checkins", is(0)));

        String json = mockMvc.perform(post("/api/stats/sample-checkins").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"checkedInAt\":\"2030-06-05T06:00:00\",\"distanceKm\":4.4}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.id");

        mockMvc.perform(get(week))
                .andExpect(jsonPath("$.current.checkins", is(1)))
                .andExpect(jsonPath("$.current.distanceKm", is(4.4)))
                .andExpect(jsonPath("$.bars[2][0]", is(4.4)))        // 週三、登山 / Wednesday, hiking
                .andExpect(jsonPath("$.heat[0][2]", is(1)));         // 清晨、週三 / dawn, Wednesday

        mockMvc.perform(delete("/api/stats/sample-checkins/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get(week)).andExpect(jsonPath("$.current.checkins", is(0)));
    }

    @Test
    void sampleCheckinNeedsAKnownPlace() throws Exception {
        mockMvc.perform(post("/api/stats/sample-checkins").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":9999}"))
                .andExpect(status().isBadRequest());
    }
}

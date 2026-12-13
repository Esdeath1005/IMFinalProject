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
    private org.springframework.web.context.WebApplicationContext context;
    // 統計、成就 API 要登入（第 1 份），以示範帳號（使用者 1）登入 / These APIs need a login (share 1); sign in as demo user 1
    private MockMvc mockMvc;

    @org.junit.jupiter.api.BeforeEach
    void signIn() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
    }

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

    @Autowired
    private com.sportmap.checkin.CheckInRepository checkInRepository;
    @Autowired
    private com.sportmap.footprint.JournalRepository journalRepository;

    // 第 3 份的真打卡也要算進統計（CombinedCheckinSource）/ Share 3's real check-ins count too (CombinedCheckinSource)
    @Test
    void aRealCheckInCountsInTheStats() throws Exception {
        // 用台北日期：打卡存的是台北時間，UTC 週日晚上台北已是下週一 / Use the Taipei date: check-ins are stored in Taipei time, and late Sunday UTC is already Monday there
        String week = "/api/stats?range=week&date=" + java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei"));
        String before = mockMvc.perform(get(week)).andReturn().getResponse().getContentAsString();
        int count = JsonPath.read(before, "$.current.checkins");
        double km = ((Number) JsonPath.read(before, "$.current.distanceKm")).doubleValue();

        // 合歡山主峰補登：沒有距離，用地點估算＝來回 4.4 km / A backfill at Hehuan: no distance, so 4.4 km round trip
        mockMvc.perform(post("/api/checkins").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"method\":\"MANUAL\"}"))
                .andExpect(status().isCreated());
        String after = mockMvc.perform(get(week)).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(count + 1, (int) JsonPath.read(after, "$.current.checkins"));
        org.junit.jupiter.api.Assertions.assertEquals(km + 4.4,
                ((Number) JsonPath.read(after, "$.current.distanceKm")).doubleValue(), 0.05);

        journalRepository.deleteAll();
        checkInRepository.deleteAll();   // 不影響其他測試 / Leave nothing behind for other tests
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

package com.sportmap;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

/**
 * 行程 API 測試（工作包 I）/ Trip API tests (work package I).
 */
@SpringBootTest
@AutoConfigureMockMvc
class TripApiTest {

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;

    // /api/trips 要登入，先以示範帳號（使用者 1）登入 / /api/trips needs a login, so sign in as the demo user 1 first
    @BeforeEach
    void signIn() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
    }

    @Test
    void demoTripsAreSeeded() throws Exception {
        mockMvc.perform(get("/api/trips"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem("合歡山主峰 雪季二訪")))
                .andExpect(jsonPath("$[*].status", hasItem("DONE")));
    }

    @Test
    void createComputesReturnTimeWithTheAppFormula() throws Exception {
        // 4.4 km、爬升 312 m → 走 163 分＋休息 30 分，05:00 出發 → 08:13 下山
        // 4.4 km and 312 m climb → 163 min walking + 30 min rest; start 05:00 → back 08:13
        String body = """
                {"placeId":1,"title":"合歡山 測試行程","startAt":"2026-12-26T05:00:00",
                 "distanceKm":4.4,"climbM":312,"restMinutes":30,"companions":"小美","gearPacked":3,"gearTotal":8}
                """;
        String json = mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnAt", is("2026-12-26T08:13:00")))
                .andExpect(jsonPath("$.status", is("PLANNED")))
                .andExpect(jsonPath("$.placeName", is("合歡山主峰")))
                .andExpect(jsonPath("$.sportType", is("HIKE")))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.id");

        mockMvc.perform(get("/api/trips/" + id)).andExpect(jsonPath("$.title", is("合歡山 測試行程")));
        mockMvc.perform(delete("/api/trips/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/trips/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void invalidTripsAreRejected() throws Exception {
        // 沒有名稱 / No title
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"title\":\" \",\"startAt\":\"2026-12-26T05:00:00\"}"))
                .andExpect(status().isBadRequest());
        // 不存在的地點 / Unknown place
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":9999,\"title\":\"x\",\"startAt\":\"2026-12-26T05:00:00\"}"))
                .andExpect(status().isBadRequest());
        // 已準備比總數多 / More packed than total
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"title\":\"x\",\"startAt\":\"2026-12-26T05:00:00\",\"distanceKm\":1,\"gearPacked\":5,\"gearTotal\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnTimeUsesTheSportsSpeed() throws Exception {
        // 路跑（地點 8）10 km ÷ 8 km/h = 75 分 / Running (place 8): 10 km at 8 km/h = 75 min
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":8,\"title\":\"跑步\",\"startAt\":\"2026-12-27T06:00:00\",\"distanceKm\":10}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnAt", is("2026-12-27T07:15:00")));
        // 自行車（地點 10）30 km ÷ 15 km/h = 120 分＋休息 15 / Cycling (place 10): 30 km = 120 min plus 15 rest
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":10,\"title\":\"環湖\",\"startAt\":\"2026-12-27T08:00:00\",\"distanceKm\":30,\"restMinutes\":15}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnAt", is("2026-12-27T10:15:00")));
        // 水上（地點 5）用自己填的 90 分 / Water (place 5) uses the 90 minutes entered
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":5,\"title\":\"浮潛\",\"startAt\":\"2026-12-27T09:00:00\",\"durationMinutes\":90}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnAt", is("2026-12-27T10:30:00")))
                .andExpect(jsonPath("$.durationMinutes", is(90)));
    }

    @Test
    void eachSportNeedsItsOwnInput() throws Exception {
        // 水上沒填活動時間 / Water sport without an activity time
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":5,\"title\":\"浮潛\",\"startAt\":\"2026-12-27T09:00:00\"}"))
                .andExpect(status().isBadRequest());
        // 登山沒填距離 / Hike without a distance
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"title\":\"x\",\"startAt\":\"2026-12-27T09:00:00\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void plannedTripsCanBeChangedButNotAfterStarting() throws Exception {
        String json = mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"title\":\"改之前\",\"startAt\":\"2026-12-26T05:00:00\",\"distanceKm\":4.4,\"climbM\":312,"
                                + "\"restMinutes\":30,\"gearPacked\":2,\"gearTotal\":8,\"gearItems\":\"0,3\"}"))
                .andExpect(jsonPath("$.gearItems", is("0,3")))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.id");
        // 改成日月潭、06:00 出發：30 km 自行車 120 分＋休息 0 → 08:00
        // Change to Sun Moon Lake at 06:00: 30 km by bike is 120 min, no rest → 08:00
        mockMvc.perform(put("/api/trips/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":10,\"title\":\"改之後\",\"startAt\":\"2026-12-27T06:00:00\",\"distanceKm\":30,"
                                + "\"restMinutes\":0,\"gearPacked\":1,\"gearTotal\":8,\"gearItems\":\"5\",\"contactName\":\"小美\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(id)))
                .andExpect(jsonPath("$.title", is("改之後")))
                .andExpect(jsonPath("$.placeName", is("日月潭環湖")))
                .andExpect(jsonPath("$.returnAt", is("2026-12-27T08:00:00")))
                .andExpect(jsonPath("$.gearItems", is("5")))
                .andExpect(jsonPath("$.contactName", is("小美")));
        // 出發後不能改 / No changes after starting
        mockMvc.perform(post("/api/trips/" + id + "/start"));
        mockMvc.perform(put("/api/trips/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":10,\"title\":\"x\",\"startAt\":\"2026-12-27T06:00:00\",\"distanceKm\":30}"))
                .andExpect(status().isConflict());
    }
}

package com.sportmap;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.sportmap.trip.TripSafetyService;

/**
 * 行進中安全分享與逾時通知測試（功能 #22）/ Tests for on-trip safety and overdue alerts (feature #22).
 */
@SpringBootTest
@AutoConfigureMockMvc
class TripSafetyTest {

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;

    // /api/trips 要登入，先以示範帳號（使用者 1）登入 / /api/trips needs a login, so sign in as the demo user 1 first
    @BeforeEach
    void signIn() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
    }
    @Autowired
    private TripSafetyService safety;

    // 建一個登山行程，聯絡人是 App 好友（使用者 2）/ Create a hike whose contact is an app friend (user 2)
    private int createTrip(String title) throws Exception {
        String body = "{\"placeId\":1,\"title\":\"" + title + "\",\"startAt\":\"2026-12-26T05:00:00\",\"distanceKm\":4.4,"
                + "\"climbM\":312,\"restMinutes\":30,\"contactName\":\"小美\",\"contactPhone\":\"0911-111-111\",\"contactUserId\":2}";
        String json = mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contactName", is("小美")))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private LocalDateTime returnAt(int id) throws Exception {
        String json = mockMvc.perform(get("/api/trips/" + id)).andReturn().getResponse().getContentAsString();
        return LocalDateTime.parse(JsonPath.read(json, "$.returnAt"));
    }

    @Test
    void overdueThenContactNotifiedThenSafe() throws Exception {
        int id = createTrip("安全測試 A");
        // 出發：預計下山時間跟著平移到「現在＋3 時 13 分」/ Start: the return moves to now + 3 h 13 min
        mockMvc.perform(post("/api/trips/" + id + "/start"))
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andExpect(jsonPath("$.secondsUntilNotify", nullValue()));
        LocalDateTime back = returnAt(id);

        // 還沒到時間：不變 / Not yet due: nothing changes
        safety.check(back.minusMinutes(1));
        mockMvc.perform(get("/api/trips/" + id)).andExpect(jsonPath("$.status", is("ACTIVE")));

        // 超過 1 分鐘：逾時，先提醒本人（使用者 1 的 App 通知）/ 1 minute past: overdue, owner reminded in-app
        safety.check(back.plusMinutes(1));
        mockMvc.perform(get("/api/trips/" + id)).andExpect(jsonPath("$.status", is("OVERDUE")));
        mockMvc.perform(get("/api/trips/alerts/inbox")).andExpect(jsonPath("$[*].message", hasItem(containsString("安全測試 A"))));

        // 逾時滿 30 分鐘：通知聯絡人 / 30 minutes past: contact notified
        safety.check(back.plusMinutes(TripSafetyService.NOTIFY_AFTER_MINUTES));
        mockMvc.perform(get("/api/trips/" + id + "/alerts"))
                .andExpect(jsonPath("$[0].type", is("OVERDUE")))
                .andExpect(jsonPath("$[1].type", is("NOTIFIED")))
                .andExpect(jsonPath("$[1].recipientName", is("小美")))
                .andExpect(jsonPath("$[1].recipientUserId", is(2)));

        // 回報平安：結束，並告訴聯絡人 / Report safe: done, and the contact is told
        mockMvc.perform(post("/api/trips/" + id + "/safe")).andExpect(jsonPath("$.status", is("DONE")));
        mockMvc.perform(get("/api/trips/" + id + "/alerts")).andExpect(jsonPath("$[2].type", is("SAFE")));

        // 後台看得到 / Visible on the admin page
        mockMvc.perform(get("/admin/trip-alerts").with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("安全測試 A")))
                .andExpect(content().string(containsString("通知聯絡人")))
                .andExpect(content().string(containsString("App 通知")));
    }

    @Test
    void extendSosAndWrongOrder() throws Exception {
        int id = createTrip("安全測試 B");
        // 還沒出發不能回報平安 / Cannot report safe before starting
        mockMvc.perform(post("/api/trips/" + id + "/safe")).andExpect(status().isConflict());
        mockMvc.perform(post("/api/trips/" + id + "/start")).andExpect(status().isOk());
        // 不能出發兩次 / Cannot start twice
        mockMvc.perform(post("/api/trips/" + id + "/start")).andExpect(status().isConflict());

        // 示範跳到逾時，再延長 30 分 / Demo jump to overdue, then extend by 30 minutes
        mockMvc.perform(post("/api/trips/" + id + "/demo-skip"))
                .andExpect(jsonPath("$.status", is("OVERDUE")))
                // 約 29 分鐘（呼叫之間會過幾毫秒）/ About 29 minutes (a few milliseconds pass between calls)
                .andExpect(jsonPath("$.secondsUntilNotify", allOf(greaterThan(28 * 60), lessThanOrEqualTo(29 * 60))));
        mockMvc.perform(post("/api/trips/" + id + "/extend"))
                .andExpect(jsonPath("$.status", is("ACTIVE")));

        // 求救：馬上通知聯絡人 / SOS: the contact is told at once
        mockMvc.perform(post("/api/trips/" + id + "/sos")).andExpect(jsonPath("$.status", is("NOTIFIED")));
        mockMvc.perform(get("/api/trips/" + id + "/alerts")).andExpect(jsonPath("$[*].type", hasItem("SOS")));
    }

    @Test
    void demoSkipGoesOverdueThenNotified() throws Exception {
        int id = createTrip("安全測試 C");
        mockMvc.perform(post("/api/trips/" + id + "/start"));
        mockMvc.perform(post("/api/trips/" + id + "/demo-skip")).andExpect(jsonPath("$.status", is("OVERDUE")));
        mockMvc.perform(post("/api/trips/" + id + "/demo-skip")).andExpect(jsonPath("$.status", is("NOTIFIED")));
        mockMvc.perform(post("/api/trips/" + id + "/demo-skip")).andExpect(status().isConflict());
    }
}

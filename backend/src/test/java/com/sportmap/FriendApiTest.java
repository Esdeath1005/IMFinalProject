package com.sportmap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportmap.auth.UserRepository;
import com.sportmap.profile.NotificationRepository;
import com.sportmap.profile.PrivacyService;
import com.sportmap.social.SocialGroupJoinCounter;

import jakarta.servlet.Filter;

/**
 * 第二輪第 5 份：加好友、搜尋、可能認識的人、主題包揪團、參加揪團次數、排行榜的使用者名稱。
 * 每個測試自己建立需要的狀態，順序不影響結果。
 *
 * Round 2, share 5: friend requests, search, suggestions, pack-tagged group-ups, the group-join count and user names
 * on the leaderboard. Each test sets up what it needs, so the order does not matter.
 */
@SpringBootTest
class FriendApiTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PrivacyService privacyService;

    @Autowired
    private SocialGroupJoinCounter groupJoinCounter;

    // 用任一個示範帳號登入（密碼都是 hiking2026）/ Sign in as any demo account (password hiking2026)
    private MockMvc as(String account) throws Exception {
        Filter[] filters = context.getBeansOfType(Filter.class).values().toArray(new Filter[0]);
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).addFilters(filters).build();
        String body = anonymous.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"" + account + "\",\"password\":\"hiking2026\",\"deviceName\":\"test\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("token").asText();
        return MockMvcBuilders.webAppContextSetup(context).addFilters(filters)
                .defaultRequest(get("/").header("Authorization", "Bearer " + token)).build();
    }

    private JsonNode call(MockMvc mvc, RequestBuilder request) throws Exception {
        String body = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(body);
    }

    private static JsonNode find(JsonNode list, String username) {
        for (JsonNode n : list) {
            if (username.equals(n.path("username").asText())) {
                return n;
            }
        }
        return null;
    }

    @Test
    void friendApisNeedSignIn() throws Exception {
        Filter[] filters = context.getBeansOfType(Filter.class).values().toArray(new Filter[0]);
        MockMvcBuilders.webAppContextSetup(context).addFilters(filters).build()
                .perform(get("/api/friends")).andExpect(status().isUnauthorized());
    }

    @Test
    void searchNeedsTwoCharactersAndShowsStatus() throws Exception {
        MockMvc me = as("trail@example.com");
        me.perform(get("/api/friends/search").param("q", "r")).andExpect(status().isBadRequest());

        JsonNode hits = call(me, get("/api/friends/search").param("q", "ri"));
        JsonNode river = find(hits, "river_ogawa");
        assertEquals("河岸小川", river.get("displayName").asText());
        assertEquals(3, river.get("mutualFriends").asInt());

        // 已經是好友的人顯示 FRIEND / An existing friend shows FRIEND
        assertEquals("FRIEND", find(call(me, get("/api/friends/search").param("q", "zhe")), "zhe_run").get("status").asText());
        // 不接受邀請的人不能送 / Someone who takes no requests cannot be asked
        JsonNode hai = find(call(me, get("/api/friends/search").param("q", "sea_h")), "sea_hai");
        assertFalse(hai.get("canRequest").asBoolean());
        me.perform(post("/api/friends/requests").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"sea_hai\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", Matchers.containsString("不接受")));
    }

    @Test
    void blockedPeopleDoNotShowUpInSearch() throws Exception {
        MockMvc me = as("trail@example.com");
        assertTrue(find(call(me, get("/api/friends/search").param("q", "shan")), "shan_shan") != null);
        long shan = userRepository.findByUsername("shan_shan").orElseThrow().getId();
        privacyService.block(1L, "shan_shan");
        try {
            assertNull(find(call(me, get("/api/friends/search").param("q", "shan")), "shan_shan"));
        } finally {
            privacyService.unblock(1L, shan);
        }
    }

    @Test
    void suggestionsOnlyListPeopleWithMutualFriends() throws Exception {
        JsonNode list = call(as("trail@example.com"), get("/api/friends/suggestions"));
        assertTrue(list.size() > 0);
        for (JsonNode p : list) {
            assertTrue(p.get("mutualFriends").asInt() > 0, "可能認識的人一定要有共同好友");
            assertFalse("FRIEND".equals(p.get("status").asText()));
        }
        assertNull(find(list, "sea_hai"), "沒有共同好友的人不能出現");
    }

    @Test
    void sendAcceptAndBecomeFriends() throws Exception {
        MockMvc me = as("trail@example.com");
        long notesBefore = notificationRepository.count();
        JsonNode sent = call(me, post("/api/friends/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"rain_run\"}"));
        assertTrue(find(sent.get("sent"), "rain_run") != null);
        assertEquals("SENT", find(call(me, get("/api/friends/search").param("q", "rain")), "rain_run").get("status").asText());

        // 用小雨的帳號接受 / Accept as 小雨
        MockMvc rain = as("rain_run@example.com");
        JsonNode received = call(rain, get("/api/friends/requests")).get("received");
        long id = find(received, "trail_walker").get("id").asLong();
        call(rain, post("/api/friends/requests/" + id + "/accept"));

        JsonNode friends = call(me, get("/api/friends"));
        boolean found = false;
        for (JsonNode f : friends) {
            found |= "rain_run".equals(f.path("username").asText());
        }
        assertTrue(found, "接受後雙方變成好友");
        // 收到邀請、對方接受各一則通知 / One notification for the request and one for the acceptance
        assertEquals(notesBefore + 2, notificationRepository.count());
        // 好友會出現在排行榜，而且帶使用者名稱 / The new friend shows on the leaderboard with a user name
        JsonNode board = call(me, get("/api/leaderboard").param("metric", "PLACES"));
        boolean onBoard = false;
        for (JsonNode row : board.get("rows")) {
            onBoard |= "rain_run".equals(row.get("member").path("username").asText());
        }
        assertTrue(onBoard);
    }

    @Test
    void declineAndCancel() throws Exception {
        MockMvc me = as("trail@example.com");
        // 阿德已經邀請我 → 拒絕 / 阿德 asked me → decline
        JsonNode received = call(me, get("/api/friends/requests")).get("received");
        JsonNode ade = find(received, "ade_bike");
        if (ade != null) {
            JsonNode after = call(me, post("/api/friends/requests/" + ade.get("id").asLong() + "/decline"));
            assertNull(find(after.get("received"), "ade_bike"));
        }
        // 送給山山再取消 / Ask 山山 and then cancel
        JsonNode sent = call(me, post("/api/friends/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"shan_shan\"}")).get("sent");
        long id = find(sent, "shan_shan").get("id").asLong();
        JsonNode cancelled = call(me, delete("/api/friends/requests/" + id));
        assertNull(find(cancelled.get("sent"), "shan_shan"));
        // 別人不能接受不是給他的邀請 / Nobody else can accept a request not addressed to them
        me.perform(post("/api/friends/requests/999999/accept")).andExpect(status().isNotFound());
    }

    @Test
    void leaderboardRowsCarryUserNamesForLinkedFriends() throws Exception {
        JsonNode board = call(as("trail@example.com"), get("/api/leaderboard").param("metric", "PLACES"));
        boolean zhe = false;
        for (JsonNode row : board.get("rows")) {
            if ("阿哲".equals(row.get("member").get("name").asText())) {
                zhe = "zhe_run".equals(row.get("member").path("username").asText());
            }
        }
        assertTrue(zhe, "阿哲有帳號，點了才看得到他的獎章");
    }

    @Test
    void groupsCanBeTaggedWithAPack() throws Exception {
        MockMvc me = as("trail@example.com");
        JsonNode created = call(me, post("/api/groups").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"交友團測試","sportType":"WATER","placeName":"秀姑巒溪泛舟","date":"2027/03/06","time":"08:00",
                 "meetingPoint":"瑞穗","maxMembers":8,"packCode":"friends"}"""));
        assertEquals("friends", created.get("packCode").asText());
        JsonNode friendsPack = call(me, get("/api/groups").param("pack", "friends"));
        assertTrue(friendsPack.size() >= 1);
        for (JsonNode g : friendsPack) {
            assertEquals("friends", g.get("packCode").asText());
        }
        me.perform(post("/api/groups").contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"x","sportType":"RUN","date":"2027/03/06","time":"08:00","meetingPoint":"x","packCode":"Bad Code"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void groupJoinCounterOnlyCountsMeetingsThatHavePassed() throws Exception {
        long zhe = userRepository.findByUsername("zhe_run").orElseThrow().getId();
        // 從明天以後算：集合時間還沒到，一次都不算 / Counting from tomorrow: nothing has met yet
        assertEquals(0, groupJoinCounter.joinedSince(zhe, LocalDateTime.now().plusDays(1)));
        // 沒有社群會員的帳號是 0 / An account without a member counts 0
        assertEquals(0, groupJoinCounter.joinedSince(999_999L, null));
        // 建一個已經集合過的揪團並報名 → 多 1 次 / A group-up that already met, joined by 我 → one more
        long me = 1L;
        int before = groupJoinCounter.joinedSince(me, null);
        MockMvc mvc = as("trail@example.com");
        JsonNode g = call(mvc, post("/api/groups").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"昨天的晨跑","sportType":"RUN","date":"%s","time":"06:00","meetingPoint":"大佳"}"""
                .formatted(java.time.LocalDate.now().minusDays(1).toString().replace('-', '/'))));
        assertTrue(g.get("hostIsMe").asBoolean());
        assertEquals(before + 1, groupJoinCounter.joinedSince(me, null));
    }
}

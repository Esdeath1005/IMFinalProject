package com.sportmap;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.profile.FriendshipChecker;
import com.sportmap.social.Member;
import com.sportmap.social.MemberRepository;
import com.sportmap.social.SocialActivities;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 第 5 份（社群與賽事）的 API 測試。每個測試都只比較「操作前後」的差異，順序不影響結果。
 * API tests for share 5 (social and events). Each test compares before/after values, so order does not matter.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SocialApiTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CheckInRepository checkInRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private FriendshipChecker friendshipChecker;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SocialActivities activities;

    private MockMvc mockMvc;

    // 用示範帳號 trail@example.com 登入（就是社群裡的「我」）/ Sign in as the demo account, which is 我
    @BeforeEach
    void signIn() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
    }

    @Autowired
    private ObjectMapper json;

    private JsonNode call(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        String body = mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return json.readTree(body);
    }

    private static double valueOf(JsonNode board, String name) {
        for (JsonNode row : board.get("rows")) {
            if (row.get("member").get("name").asText().equals(name)) {
                return row.get("value").asDouble();
            }
        }
        throw new AssertionError("找不到 " + name);
    }

    // ---------- 動態 / Feed ----------

    @Test
    void feedIsSeededNewestFirst() throws Exception {
        JsonNode feed = call(get("/api/feed"));
        assertTrue(feed.size() >= 4);
        mockMvc.perform(get("/api/feed"))
                .andExpect(jsonPath("$[*].author.name").isArray())
                .andExpect(jsonPath("$[*].cheers", everyItem(greaterThanOrEqualTo(0))));
    }

    @Test
    void cheerAddsOneAndUncheerRemovesIt() throws Exception {
        JsonNode first = call(get("/api/feed")).get(0);
        long id = first.get("id").asLong();
        long before = first.get("cheers").asLong();
        // 先確保沒按過 / Make sure it starts un-cheered
        call(delete("/api/feed/" + id + "/cheer"));
        long base = call(get("/api/feed")).get(0).get("cheers").asLong();
        JsonNode cheered = call(post("/api/feed/" + id + "/cheer"));
        assertEquals(base + 1, cheered.get("cheers").asLong());
        assertTrue(cheered.get("cheeredByMe").asBoolean());
        // 重複按不會多算 / Cheering twice counts once
        assertEquals(base + 1, call(post("/api/feed/" + id + "/cheer")).get("cheers").asLong());
        assertEquals(base, call(delete("/api/feed/" + id + "/cheer")).get("cheers").asLong());
        assertTrue(before >= base);
    }

    @Test
    void publishAndCommentShowUpInFeed() throws Exception {
        JsonNode created = call(post("/api/feed").contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"測試發文：今天去爬山\"}"));
        assertEquals("我", created.get("author").get("name").asText());
        assertEquals(created.get("id").asLong(), call(get("/api/feed")).get(0).get("id").asLong());

        JsonNode comments = call(post("/api/feed/" + created.get("id").asLong() + "/comments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"加油！\"}"));
        assertEquals(1, comments.size());
        assertEquals("加油！", comments.get(0).get("body").asText());
    }

    @Test
    void emptyPostIsRejected() throws Exception {
        mockMvc.perform(post("/api/feed").contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- 排行榜 / Leaderboard ----------

    @Test
    void leaderboardCountsVerifiedOnly() throws Exception {
        JsonNode places = call(get("/api/leaderboard").param("metric", "PLACES"));
        assertEquals(8, places.get("circleSize").asInt());
        assertEquals("阿哲", places.get("rows").get(0).get("member").get("name").asText());
        // 大熊有一筆「雪山主峰」補登，不能算進去 / 大熊's back-filled 雪山主峰 must not count
        assertEquals(21, valueOf(places, "大熊"));

        JsonNode week = call(get("/api/leaderboard").param("metric", "WEEK"));
        assertEquals(9.8, valueOf(week, "大熊"), 0.001);
        assertEquals(41.2, valueOf(week, "阿哲"), 0.001);
    }

    @Test
    void unknownMetricIs400() throws Exception {
        mockMvc.perform(get("/api/leaderboard").param("metric", "YEAR")).andExpect(status().isBadRequest());
    }

    @Test
    void demoActivityMovesTheLeaderboardButBackfillDoesNot() throws Exception {
        double placesBefore = valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我");
        double weekBefore = valueOf(call(get("/api/leaderboard").param("metric", "WEEK")), "我");

        call(post("/api/demo/activity").param("verified", "false"));
        assertEquals(placesBefore, valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我"));

        JsonNode result = call(post("/api/demo/activity").param("verified", "true"));
        assertTrue(result.get("verified").asBoolean());
        assertEquals(placesBefore + 1, valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我"));
        assertEquals(weekBefore + 10, valueOf(call(get("/api/leaderboard").param("metric", "WEEK")), "我"), 0.001);
        // 打卡後動態最上面是「點亮了」/ The newest post announces the new place
        assertTrue(call(get("/api/feed")).get(0).get("action").asText().startsWith("點亮了"));

        call(post("/api/demo/reset"));
        assertEquals(placesBefore, valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我"));
        // 重設後示範動態也消失 / The demo post is gone after the reset
        for (JsonNode p : call(get("/api/feed"))) {
            assertTrue(!p.get("body").asText().equals("完成 10 km，又點亮一個地點！"));
        }
    }

    // ---------- 揪團 / Group-ups ----------

    @Test
    void groupsCanBeFilteredBySport() throws Exception {
        mockMvc.perform(get("/api/groups").param("sport", "HIKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sportType", everyItem(is("HIKE"))));
        mockMvc.perform(get("/api/groups")).andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))));
    }

    @Test
    void joinAndLeaveGroup() throws Exception {
        JsonNode group = call(get("/api/groups/1"));
        call(delete("/api/groups/1/join"));
        int base = call(get("/api/groups/1")).get("members").size();
        JsonNode joined = call(post("/api/groups/1/join"));
        assertTrue(joined.get("joinedByMe").asBoolean());
        assertEquals(base + 1, joined.get("members").size());
        assertEquals(base, call(delete("/api/groups/1/join")).get("members").size());
        assertTrue(group.get("rows").size() >= 4);
    }

    @Test
    void fullGroupCannotBeJoined() throws Exception {
        // 第 3 團（日月潭）是 12 / 12 額滿 / Group 3 is full
        JsonNode full = call(get("/api/groups/3"));
        assertTrue(full.get("full").asBoolean());
        mockMvc.perform(post("/api/groups/3/join")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("額滿")));
    }

    @Test
    void createGroupAddsHostAndFeedPost() throws Exception {
        Map<String, Object> form = Map.of("title", "測試揪團", "sportType", "HIKE", "placeName", "合歡山主峰",
                "date", "2027/01/09", "time", "16:00", "meetingPoint", "松雪樓停車場", "maxMembers", 8,
                "level", "中等", "scope", "好友", "description", "請穿雪衣");
        JsonNode created = call(post("/api/groups").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(form)));
        assertTrue(created.get("hostIsMe").asBoolean());
        assertEquals(1, created.get("members").size());
        JsonNode newest = call(get("/api/feed")).get(0);
        assertEquals("發起了揪團", newest.get("action").asText());
        assertEquals("測試揪團", newest.get("groupTitle").asText());
    }

    @Test
    void badGroupDateIs400() throws Exception {
        mockMvc.perform(post("/api/groups").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"sportType\":\"RUN\",\"date\":\"明天\",\"time\":\"16:00\",\"meetingPoint\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- 團體挑戰 / Challenges ----------

    @Test
    void featuredChallengeComesFirstWithContributions() throws Exception {
        JsonNode list = call(get("/api/challenges"));
        JsonNode main = list.get(0);
        assertTrue(main.get("featured").asBoolean());
        assertEquals(30, main.get("target").asInt());
        assertEquals(12, main.get("memberCount").asInt());
        // 貢獻加總等於進度（同一地點只算第一次）/ Contributions add up to the progress
        double sum = 0;
        for (JsonNode c : main.get("contributions")) {
            sum += c.get("value").asDouble();
        }
        assertEquals(main.get("current").asDouble(), sum, 0.001);
    }

    @Test
    void joinSprintChallenge() throws Exception {
        List<JsonNode> list = json.convertValue(call(get("/api/challenges")),
                json.getTypeFactory().constructCollectionType(List.class, JsonNode.class));
        JsonNode sprint = list.stream().filter(c -> c.get("type").asText().equals("COUNTIES")).findFirst().orElseThrow();
        long id = sprint.get("id").asLong();
        call(delete("/api/challenges/" + id + "/join"));
        JsonNode joined = call(post("/api/challenges/" + id + "/join"));
        assertTrue(joined.get("joined").asBoolean());
        assertEquals(4, joined.get("memberCount").asInt());
    }

    // ---------- 賽事 / Events ----------

    @Test
    void eventsFilterByMonthAndSport() throws Exception {
        mockMvc.perform(get("/api/events").param("month", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/events").param("month", "1").param("sport", "RUN"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("淡水河岸半程馬拉松")));
    }

    @Test
    void bookmarkAndFinishEvent() throws Exception {
        long id = call(get("/api/events").param("month", "1").param("sport", "RUN")).get(0).get("id").asLong();
        JsonNode detail = call(get("/api/events/" + id));
        assertEquals(3, detail.get("divisions").size());

        JsonNode off = call(put("/api/events/" + id + "/bookmark").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookmarked\":false}"));
        assertTrue(!off.get("bookmarked").asBoolean());
        JsonNode on = call(put("/api/events/" + id + "/bookmark").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookmarked\":true,\"remindDayBefore\":false}"));
        assertTrue(on.get("bookmarked").asBoolean());
        assertTrue(!on.get("remindDayBefore").asBoolean());

        long division = detail.get("divisions").get(0).get("id").asLong();
        call(delete("/api/events/" + id + "/finish"));
        JsonNode finished = call(post("/api/events/" + id + "/finish").contentType(MediaType.APPLICATION_JSON)
                .content("{\"divisionId\":" + division + "}"));
        assertTrue(finished.get("finished").asBoolean());
        mockMvc.perform(get("/api/feed")).andExpect(jsonPath("$[0].action", containsString("完賽")));
        assertTrue(!call(delete("/api/events/" + id + "/finish")).get("finished").asBoolean());
    }

    // ---------- 和第 1、3 份的整合 / Integration with shares 1 and 3 ----------

    @Test
    void realCheckInCountsOnTheLeaderboard() throws Exception {
        double before = valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我");
        double weekBefore = valueOf(call(get("/api/leaderboard").param("metric", "WEEK")), "我");

        // 找兩個「我」還沒點亮的地點 / Two places 我 has not lit yet
        Member me = memberRepository.findByUserId(1L).orElseThrow();
        java.util.Set<Long> lit = new java.util.HashSet<>();
        activities.verified(java.util.List.of(me)).forEach(a -> lit.add(a.placeId()));
        java.util.List<Place> fresh = placeRepository.findAll().stream()
                .filter(p -> !lit.contains(p.getId())).limit(2).toList();
        Place gpsPlace = fresh.get(0);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();

        // 第 3 份的真實打卡：示範帳號（使用者 1）GPS 打卡 → 排行榜 +1 個地點、本週加上路線長度
        // A real share-3 check-in by user 1: one more place, and the route length added to this week
        CheckIn verified = checkInRepository.save(new CheckIn(1L, gpsPlace, CheckInMethod.GPS, true,
                gpsPlace.getLatitude(), gpsPlace.getLongitude(), 10.0, 5, 1, now, now));
        // 補登（verified = false）不算 / A back-fill does not count
        CheckIn backfill = checkInRepository.save(new CheckIn(1L, fresh.get(1), CheckInMethod.GPS, false,
                null, null, null, null, 1, now, now));
        try {
            assertEquals(before + 1, valueOf(call(get("/api/leaderboard").param("metric", "PLACES")), "我"));
            // 和統計頁一樣：登山算來回 / Same as the stats page: hikes count the round trip
            double km = com.sportmap.stats.CheckinRecord.of(0, 1, gpsPlace, now, null, null, null, true).distanceKm();
            assertEquals(weekBefore + km, valueOf(call(get("/api/leaderboard").param("metric", "WEEK")), "我"), 0.11);
        } finally {
            checkInRepository.delete(verified);
            checkInRepository.delete(backfill);
        }
    }

    @Test
    void friendshipCheckerUsesSocialFriendships() {
        // 示範好友都沒有帳號，所以使用者 1 和不存在的使用者不是好友 / Demo friends have no account
        assertTrue(!friendshipChecker.areFriends(1L, 999_999L));
        assertTrue(friendshipChecker.getClass().getSimpleName().startsWith("Social"));
    }
}

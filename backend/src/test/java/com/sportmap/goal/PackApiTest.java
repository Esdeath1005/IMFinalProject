package com.sportmap.goal;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import com.sportmap.auth.DevOutbox;
import com.sportmap.auth.TestApi;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.gamification.UserAchievement;
import com.sportmap.gamification.UserAchievementRepository;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 主題包 API：開始 → 打卡 → 任務前進。每個測試註冊一個新帳號，結束後把主題包和打卡還原。
 * Pack API: start, check in, see the task move. Each test registers a new account and restores the
 * pack and check-ins afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PackApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private DevOutbox outbox;
    @Autowired
    private PlaceRepository places;
    @Autowired
    private ThemePackRepository packs;
    @Autowired
    private UserPackRepository userPacks;
    @Autowired
    private UserAchievementRepository achievements;

    @Autowired
    private CheckInRepository checkIns;
    @Autowired
    private TransactionTemplate tx;

    private static int accounts;

    private String token;

    @BeforeEach
    void signIn() throws Exception {
        accounts++;
        token = new TestApi(mvc, outbox).registerAndLogin("packs" + accounts + "@example.com", "hiking2026",
                "pack_tester" + accounts);
    }

    @AfterEach
    void restore() throws Exception {
        long me = userId();
        checkIns.deleteAll(checkIns.findByUserIdOrderByCheckedInAtDesc(me));
        userPacks.deleteAll(userPacks.findByUserId(me));
        achievements.deleteAll(achievements.findByUserId(me));
        PackFile file = PackFiles.load().stream().filter(p -> p.code().equals("body")).findFirst().orElseThrow();
        changeBody(body -> {
            body.setListed(true, LocalDateTime.now());
            body.getTasks().forEach(t -> t.setTarget(file.tasks().get(t.getSeq() - 1).target()));
        });
    }

    @Test
    void everyEndpointNeedsALogin() throws Exception {
        mvc.perform(get("/api/packs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/packs/body")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/packs/body/start")).andExpect(status().isUnauthorized());
    }

    @Test
    void aPackNotStartedYet() throws Exception {
        getAs("/api/packs").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='body')].name", hasItem("體態鍛鍊")))
                .andExpect(jsonPath("$[?(@.code=='body')].totalTasks", hasItem(4)))
                .andExpect(jsonPath("$[?(@.code=='body')].startedAt", hasItem(nullValue())))
                .andExpect(jsonPath("$[?(@.code=='body')].nextStep", hasItem(nullValue())));
        getAs("/api/packs/body").andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt", nullValue()))
                .andExpect(jsonPath("$.doneTasks", is(0)))
                .andExpect(jsonPath("$.tasks", hasSize(4)))
                .andExpect(jsonPath("$.tasks[1].target", is(900)))
                .andExpect(jsonPath("$.tasks[1].unit", is("m")))
                .andExpect(jsonPath("$.badge.name", is("全能鍛鍊者")))
                .andExpect(jsonPath("$.badge.rarityLabel", is("稀有")))
                .andExpect(jsonPath("$.badge.earned", is(false)));
    }

    /** 展示流程：開始 → 打卡 → 任務前進 / The demo flow */
    @Test
    void startThenCheckInMovesTheTasks() throws Exception {
        start("body").andExpect(status().isOk()).andExpect(jsonPath("$.startedAt", notNullValue()));
        checkIn("七星山", "GPS");
        getAs("/api/packs/body")
                .andExpect(jsonPath("$.tasks[0].current", is(1)))
                .andExpect(jsonPath("$.tasks[1].current", is(320)))
                .andExpect(jsonPath("$.tasks[2].current", is(4)))
                .andExpect(jsonPath("$.tasks[3].current", is(1)))
                .andExpect(jsonPath("$.completedAt", nullValue()));
        getAs("/api/packs")
                .andExpect(jsonPath("$[?(@.code=='body')].nextStep", hasItem("一週運動 3 次，還差 2 次")));
    }

    @Test
    void startingAgainKeepsTheProgress() throws Exception {
        start("body");
        // 把開始時間往前移，才看得出第二次有沒有覆蓋 / Move the start back so an overwrite would show
        LocalDateTime earlier = LocalDateTime.of(2026, 12, 1, 9, 0);
        UserPack first = userPacks.findByUserIdAndPack_Code(userId(), "body").orElseThrow();
        userPacks.delete(first);
        userPacks.saveAndFlush(new UserPack(first.getUserId(), first.getPack(), earlier));

        start("body").andExpect(status().isOk()).andExpect(jsonPath("$.startedAt", is("2026-12-01T09:00:00")));
        assertEquals(1, userPacks.findByUserId(first.getUserId()).size());
    }

    /** 已驗證的打卡完成 → 拿到徽章；補登完成 → 任務完成但沒有徽章 / Verified check-ins earn the badge, backfills do not */
    @Test
    void theBadgeNeedsVerifiedCheckIns() throws Exception {
        // 每個目標都降到一次打卡就達成 / Lower every goal so one check-in reaches it
        changeBody(body -> body.getTasks().forEach(t -> t.setTarget(1)));
        start("body");
        checkIn("七星山", "MANUAL");
        getAs("/api/packs/body")
                .andExpect(jsonPath("$.doneTasks", is(4)))
                .andExpect(jsonPath("$.completedAt", notNullValue()))
                .andExpect(jsonPath("$.badge.earned", is(false)));
        checkIn("七星山", "GPS");
        getAs("/api/packs/body").andExpect(jsonPath("$.badge.earned", is(true)));
        getAs("/api/packs").andExpect(jsonPath("$[?(@.code=='body')].nextStep", hasItem(nullValue())));
    }

    /** 第 4 份存過的徽章不收回 / A stored badge is kept */
    @Test
    void aStoredBadgeStaysEarned() throws Exception {
        achievements.save(new UserAchievement(userId(), "PACK_BODY", LocalDateTime.now()));
        getAs("/api/packs/body").andExpect(jsonPath("$.badge.earned", is(true)));
    }

    @Test
    void unlistedPacksAreHiddenUnlessStarted() throws Exception {
        changeBody(body -> body.setListed(false, LocalDateTime.now()));
        getAs("/api/packs").andExpect(jsonPath("$[*].code", not(hasItem("body"))));
        getAs("/api/packs/body").andExpect(status().isNotFound()).andExpect(jsonPath("$.code", is("PACK_NOT_FOUND")));
        start("body").andExpect(status().isNotFound());

        // 先開始、後下架的人還看得到 / Someone who started before it was unlisted still sees it
        userPacks.saveAndFlush(new UserPack(userId(), packs.findByCode("body").orElseThrow(), LocalDateTime.now()));
        getAs("/api/packs").andExpect(jsonPath("$[*].code", hasItem("body")));
        getAs("/api/packs/body").andExpect(status().isOk());
        start("body").andExpect(status().isOk());
    }

    @Test
    void unknownPack() throws Exception {
        getAs("/api/packs/nope").andExpect(status().isNotFound()).andExpect(jsonPath("$.code", is("PACK_NOT_FOUND")));
        start("nope").andExpect(status().isNotFound());
    }

    // 像管理員一樣改主題包並存檔 / Change the pack and save it, as an admin would
    private void changeBody(Consumer<ThemePack> change) {
        tx.executeWithoutResult(s -> change.accept(packs.findByCode("body").orElseThrow()));
    }

    private ResultActions getAs(String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", TestApi.bearer(token)));
    }

    private ResultActions start(String code) throws Exception {
        return mvc.perform(post("/api/packs/" + code + "/start").header("Authorization", TestApi.bearer(token)));
    }

    private long userId() throws Exception {
        Number id = TestApi.read(getAs("/api/me").andReturn(), "$.id");
        return id.longValue();
    }

    private void checkIn(String placeName, String method) throws Exception {
        Place place = places.findAll().stream().filter(p -> p.getName().equals(placeName)).findFirst().orElseThrow();
        Map<String, Object> body = new HashMap<>(Map.of("placeId", place.getId(), "method", method));
        if (method.equals("GPS")) {
            body.putAll(Map.of("latitude", place.getLatitude(), "longitude", place.getLongitude(), "accuracyM", 8));
        }
        mvc.perform(TestApi.postJson("/api/checkins", body).header("Authorization", TestApi.bearer(token)))
                .andExpect(status().isCreated());
    }
}

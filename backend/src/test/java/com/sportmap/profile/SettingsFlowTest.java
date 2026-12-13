package com.sportmap.profile;

import static com.sportmap.auth.TestApi.bearer;
import static com.sportmap.auth.TestApi.json;
import static com.sportmap.auth.TestApi.postJson;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sportmap.auth.DevOutbox;
import com.sportmap.auth.TestApi;

/**
 * 工作包 B：個人資料、@ID、隱私、隱私區域、封鎖、通知設定、偏好設定、訂閱、匯出、停用與刪除帳號。
 * Work package B flows end to end.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SettingsFlowTest {

    // 4242… 是成功的測試卡 / 4242… is the succeeding test card
    private static final Map<String, Object> GOOD_CARD = Map.of("cardNumber", "4242 4242 4242 4242",
            "expMonth", 12, "expYear", 2030, "cvc", "123");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DevOutbox outbox;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc, outbox);
    }

    private static MockHttpServletRequestBuilder putJson(String url, Object body, String token) {
        return put(url).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    @Test
    void profileUpdateOnlyChangesSentFields() throws Exception {
        String token = api.registerAndLogin("profile@example.com", "prof20266", "profiler");
        mvc.perform(putJson("/api/me", Map.of("bio", "週末爬山", "favoriteSports", List.of("RUN", "HIKE"),
                        "gender", "female", "birthday", "2003-05-20"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio", is("週末爬山")))
                .andExpect(jsonPath("$.displayName", is("測試者")))
                .andExpect(jsonPath("$.favoriteSports[0]", is("HIKE")))
                .andExpect(jsonPath("$.gender", is("FEMALE")));
        mvc.perform(putJson("/api/me", Map.of("region", "新北市"), token))
                .andExpect(jsonPath("$.bio", is("週末爬山")))
                .andExpect(jsonPath("$.region", is("新北市")));
        mvc.perform(putJson("/api/me", Map.of("birthday", "2999-01-01"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usernameMustBeUniqueAndValid() throws Exception {
        String token = api.registerAndLogin("rename@example.com", "name20266", "renamer");
        mvc.perform(get("/api/users/username-available").param("username", "@trail_walker"))
                .andExpect(jsonPath("$.available", is(false)));
        mvc.perform(putJson("/api/me/username", Map.of("username", "trail_walker"), token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("USERNAME_TAKEN")));
        mvc.perform(putJson("/api/me/username", Map.of("username", "9bad"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("USERNAME_INVALID")));
        mvc.perform(putJson("/api/me/username", Map.of("username", "@Sunrise.Runner"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username", is("sunrise.runner")));
    }

    @Test
    void avatarUploadAcceptsImagesOnly() throws Exception {
        String token = api.registerAndLogin("avatar@example.com", "avat20266", "avatarist");
        // 現在用檔頭判斷格式，要一張真的 PNG / The format comes from the header now, so use a real PNG
        MockMultipartFile png = new MockMultipartFile("file", "a.png", "image/png", ProfileApiTest.png(40, 30));
        mvc.perform(multipart("/api/me/avatar").file(png).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl", Matchers.startsWith("/uploads/avatars/")));
        MockMultipartFile text = new MockMultipartFile("file", "a.txt", "text/plain", "hi".getBytes());
        mvc.perform(multipart("/api/me/avatar").file(text).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("FILE_TYPE_INVALID")));
    }

    @Test
    void privacyCapsSectionsAndPreviewShowsIt() throws Exception {
        String token = api.registerAndLogin("private@example.com", "priv20266", "privateone");
        mvc.perform(putJson("/api/me/privacy", Map.of("profileVisibility", "FRIENDS", "photosVisibility", "PUBLIC"),
                        token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photosVisibility", is("PUBLIC")))
                .andExpect(jsonPath("$.effective.PHOTOS", is("FRIENDS")));
        mvc.perform(get("/api/me/preview").param("as", "PUBLIC").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.profileVisible", is(false)))
                .andExpect(jsonPath("$.sections.PHOTOS", is(false)));
        mvc.perform(get("/api/me/preview").param("as", "FRIEND").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.profileVisible", is(true)))
                .andExpect(jsonPath("$.sections.PHOTOS", is(true)));
        // 沒登入看：只看到名稱 / Signed-out viewer sees just the name
        mvc.perform(get("/api/users/privateone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileVisible", is(false)))
                .andExpect(jsonPath("$.bio").doesNotExist());
        mvc.perform(putJson("/api/me/privacy", Map.of("statsVisibility", "EVERYBODY"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void blockingHidesProfilesBothWays() throws Exception {
        String token = api.registerAndLogin("blocker@example.com", "blok20266", "blocker");
        String friend = api.login("friend@example.com", "hiking2026", "Pixel 8");
        mvc.perform(get("/api/users/blocker").header("Authorization", bearer(friend))).andExpect(status().isOk());
        mvc.perform(postJson("/api/me/blocks", Map.of("username", "@mountain_lin")).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username", is("mountain_lin")));
        mvc.perform(get("/api/users/blocker").header("Authorization", bearer(friend))).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/mountain_lin").header("Authorization", bearer(token))).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/me/blocks", Map.of("username", "blocker")).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void privacyZoneLimitDependsOnPlan() throws Exception {
        String token = api.registerAndLogin("zones@example.com", "zone20266", "zoner");
        Map<String, Object> home = Map.of("label", "家", "latitude", 25.1752, "longitude", 121.4504);
        mvc.perform(postJson("/api/me/privacy-zones", home).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limit", is(1)))
                .andExpect(jsonPath("$.zones[0].radiusM", is(500)));
        Map<String, Object> work = Map.of("label", "公司", "latitude", 25.03, "longitude", 121.56);
        mvc.perform(postJson("/api/me/privacy-zones", work).header("Authorization", bearer(token)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code", is("PLAN_LIMIT")));

        // 被拒的卡 / Declined card
        Map<String, Object> declined = Map.of("plan", "PRO_MONTHLY", "cardNumber", "4000000000000002",
                "expMonth", 12, "expYear", 2030, "cvc", "123");
        mvc.perform(postJson("/api/me/subscription/checkout", declined).header("Authorization", bearer(token)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code", is("PAYMENT_FAILED")));

        Map<String, Object> checkout = new java.util.HashMap<>(GOOD_CARD);
        checkout.put("plan", "PRO_YEARLY");
        mvc.perform(postJson("/api/me/subscription/checkout", checkout).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan", is("PRO_YEARLY")))
                .andExpect(jsonPath("$.cardLast4", is("4242")))
                .andExpect(jsonPath("$.entitlements.privacyZoneLimit", is(5)));
        mvc.perform(postJson("/api/me/privacy-zones", work).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zones", hasSize(2)));
        mvc.perform(get("/api/me/payments").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status", is("SUCCEEDED")))
                .andExpect(jsonPath("$[1].status", is("FAILED")));

        // 取消續訂：到期前仍是 Pro / Cancel renewal: still Pro until the end
        mvc.perform(post("/api/me/subscription/cancel").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status", is("CANCELED")))
                .andExpect(jsonPath("$.plan", is("PRO_YEARLY")))
                .andExpect(jsonPath("$.autoRenew", is(false)));
    }

    @Test
    void originalPhotosNeedPro() throws Exception {
        String token = api.registerAndLogin("photos@example.com", "phot20266", "photog");
        mvc.perform(putJson("/api/me/preferences", Map.of("photoQuality", "ORIGINAL"), token))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code", is("PLAN_REQUIRED")));
        mvc.perform(putJson("/api/me/preferences", Map.of("distanceUnit", "mi", "theme", "DARK",
                        "defaultLayers", List.of("PLACES", "FRIENDS")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceUnit", is("MI")))
                .andExpect(jsonPath("$.theme", is("DARK")))
                .andExpect(jsonPath("$.language", is("zh-TW")))
                .andExpect(jsonPath("$.defaultLayers", hasSize(2)));
        mvc.perform(putJson("/api/me/preferences", Map.of("timeZone", "Mars/Base"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notificationSettingsAndQuietHours() throws Exception {
        String token = api.registerAndLogin("notify@example.com", "noti20266", "notified");
        mvc.perform(get("/api/me/notification-settings").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.channels", hasSize(NotificationType.values().length)))
                .andExpect(jsonPath("$.quietHours.enabled", is(false)));
        mvc.perform(putJson("/api/me/notification-settings", Map.of(
                        "channels", List.of(Map.of("type", "LIKE_COMMENT", "push", false)),
                        "quietHours", Map.of("enabled", true, "start", "22:00", "end", "07:00")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channels[?(@.type == 'LIKE_COMMENT')].push", Matchers.contains(false)))
                .andExpect(jsonPath("$.quietHours.enabled", is(true)));
        mvc.perform(putJson("/api/me/notification-settings",
                        Map.of("channels", List.of(Map.of("type", "SECURITY", "push", false))), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("NOT_CONFIGURABLE")));

        mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.unreadCount", is(1)))
                .andExpect(jsonPath("$.items[0].title", is("歡迎加入運動地圖")));
        mvc.perform(post("/api/notifications/read-all").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.unreadCount", is(0)));
    }

    @Test
    void exportNeedsReauthAndContainsProfile() throws Exception {
        String token = api.registerAndLogin("export@example.com", "expo20266", "exporter");
        mvc.perform(get("/api/me/export").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        String reauth = api.reauth(token, "expo20266");
        byte[] zip = mvc.perform(get("/api/me/export").header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", Matchers.containsString("sportmap-exporter-")))
                .andReturn().getResponse().getContentAsByteArray();
        Set<String> names = new HashSet<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                names.add(e.getName());
            }
        }
        assertTrue(names.contains("README.txt"));
        assertTrue(names.contains("account/profile.json"));
        assertTrue(names.contains("account/login-history.json"));
    }

    @Test
    void deactivateThenLoginRestores() throws Exception {
        String token = api.registerAndLogin("pause@example.com", "paus20266", "pauser");
        String reauth = api.reauth(token, "paus20266");
        mvc.perform(post("/api/me/deactivate").header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DEACTIVATED")));
        mvc.perform(get("/api/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/pauser")).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/auth/login", Map.of("account", "pause@example.com", "password", "paus20266")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountRestored", is(true)));
        mvc.perform(get("/api/users/pauser")).andExpect(status().isOk());
    }

    @Test
    void deletionHasSevenDayGraceThenPurges() throws Exception {
        String token = api.registerAndLogin("bye@example.com", "byebye2026", "leaver");
        String reauth = api.reauth(token, "byebye2026");
        mvc.perform(postJson("/api/me/delete", Map.of("confirmUsername", "wrongname"))
                        .header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("CONFIRMATION_MISMATCH")));
        mvc.perform(postJson("/api/me/delete", Map.of("confirmUsername", "@leaver"))
                        .header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PENDING_DELETION")))
                .andExpect(jsonPath("$.deletionScheduledAt").exists());

        // 反悔期內登入 → 取消刪除 / Logging in during the grace period cancels it
        String back = api.login("bye@example.com", "byebye2026", "Pixel 8");
        String reauth2 = api.reauth(back, "byebye2026");
        mvc.perform(postJson("/api/me/delete", Map.of("confirmUsername", "leaver"))
                        .header("Authorization", bearer(back)).header("X-Reauth-Token", reauth2))
                .andExpect(status().isOk());

        // 快轉 8 天（冷靜期 7 天）→ 真的刪除 / Fast-forward 8 days (7-day grace) → really deleted
        mvc.perform(post("/api/demo/fast-forward").param("days", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountsDeleted", Matchers.greaterThanOrEqualTo(1)));
        mvc.perform(postJson("/api/auth/login", Map.of("account", "bye@example.com", "password", "byebye2026")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/leaver")).andExpect(status().isNotFound());
        // @ID 釋出，可以被別人用 / The username is free again
        mvc.perform(get("/api/users/username-available").param("username", "leaver"))
                .andExpect(jsonPath("$.available", is(true)));
    }

    @Test
    void publicInfoEndpoints() throws Exception {
        mvc.perform(get("/api/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[1].priceTwd", is(90)))
                .andExpect(jsonPath("$[2].billingPeriod", is("YEAR")));
        mvc.perform(get("/api/app/info")).andExpect(status().isOk())
                .andExpect(jsonPath("$.termsUrl", is("/legal/terms.html")));
        mvc.perform(get("/legal/terms.html")).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("<!DOCTYPE html>")));
        mvc.perform(get("/api/demo/outbox")).andExpect(status().isOk());
    }

    @Test
    void feedbackIsSaved() throws Exception {
        String token = api.registerAndLogin("feedback@example.com", "feed20266", "feedbacker");
        mvc.perform(postJson("/api/feedback", Map.of("category", "BUG", "message", "打卡按鈕按了沒反應",
                        "appVersion", "0.1.0")).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists());
        mvc.perform(delete("/api/me/privacy-zones/99999").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }
}

package com.sportmap.profile;

import static com.sportmap.auth.TestApi.bearer;
import static com.sportmap.auth.TestApi.json;
import static com.sportmap.auth.TestApi.postJson;
import static com.sportmap.auth.TestApi.read;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sportmap.auth.DevOutbox;
import com.sportmap.auth.GoogleTokenVerifier;
import com.sportmap.auth.TestApi;

/**
 * 第 2 階段補齊的項目：欄位限制、縣市清單、頭像顏色、新手設定、頭像檔頭與縮圖、規格路徑別名、通知分頁與未讀數、示範通知。
 * Stage 2 additions: field limits, the county list, avatar color, onboarding, avatar sniffing and resizing,
 * the spec's path aliases, notification paging and unread count, and demo notifications.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profileapi;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
class ProfileApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DevOutbox outbox;

    @MockitoBean
    private GoogleTokenVerifier google;

    @Value("${app.upload-dir}")
    private String uploadDir;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc, outbox);
    }

    private static MockHttpServletRequestBuilder putJson(String url, Object body, String token) {
        return put(url).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    /** 產生一張真的 PNG / A real PNG of the given size */
    static byte[] png(int width, int height) {
        try {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ===== 欄位限制 / Field limits =====

    @Test
    void nicknameIsAtMostTwelveCharacters() throws Exception {
        String token = api.registerAndLogin("nick@example.com", "nick20266", "nick_user");
        mvc.perform(putJson("/api/me", Map.of("displayName", "山".repeat(12)), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName", is("山".repeat(12))));
        mvc.perform(putJson("/api/me", Map.of("displayName", "山".repeat(13)), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")))
                .andExpect(jsonPath("$.fieldErrors[0].field", is("displayName")));
        // 前後空白不算 / Surrounding spaces don't count
        mvc.perform(putJson("/api/me", Map.of("displayName", "  " + "海".repeat(12) + "  "), token))
                .andExpect(status().isOk());
    }

    @Test
    void bioIsAtMostOneHundredFiftyCharacters() throws Exception {
        String token = api.registerAndLogin("bio@example.com", "bio202666", "bio_user");
        mvc.perform(putJson("/api/me", Map.of("bio", "字".repeat(150)), token)).andExpect(status().isOk());
        mvc.perform(putJson("/api/me", Map.of("bio", "字".repeat(151)), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field", is("bio")));
    }

    @Test
    void countyMustBeOneOfTwentyTwo() throws Exception {
        String token = api.registerAndLogin("county@example.com", "county2026", "county_user");
        // 「臺」統一成「台」/ 臺 is normalized to 台
        mvc.perform(putJson("/api/me", Map.of("region", "臺北市"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region", is("台北市")));
        mvc.perform(putJson("/api/me", Map.of("region", "東京都"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field", is("region")));
        // 空字串＝不公開 / Empty means not shown
        mvc.perform(putJson("/api/me", Map.of("region", ""), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region", nullValue()));
    }

    @Test
    void avatarColorIsZeroToFour() throws Exception {
        String token = api.registerAndLogin("color@example.com", "color2026", "color_user");
        mvc.perform(putJson("/api/me", Map.of("avatarColor", 3), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarColor", is(3)));
        mvc.perform(putJson("/api/me", Map.of("avatarColor", 5), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")));
    }

    // ===== 新手設定 / Onboarding =====

    @Test
    void skippedOnboardingGetsDefaultNickname() throws Exception {
        String token = api.registerAndLogin("skip@example.com", "skip20266", "skip_user");
        mvc.perform(postJson("/api/me/onboarding", Map.of()).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingCompleted", is(true)))
                .andExpect(jsonPath("$.displayName", matchesPattern("山友\\d{4}")));
        // 重複呼叫不報錯，也不會再換暱稱 / Calling again is fine and keeps the nickname
        MvcResult again = mvc.perform(postJson("/api/me/onboarding", Map.of()).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        String name = read(again, "$.displayName");
        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.displayName", is(name)));
    }

    @Test
    void onboardingAppliesOnlySentSteps() throws Exception {
        String token = api.registerAndLogin("onboard@example.com", "onboard2026", "onboard_user");
        mvc.perform(postJson("/api/me/onboarding", Map.of("nickname", "山林小徑", "avatarColor", 2,
                        "sports", List.of("HIKE", "RUN"))).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName", is("山林小徑")))
                .andExpect(jsonPath("$.avatarColor", is(2)))
                .andExpect(jsonPath("$.favoriteSports", hasSize(2)));
        mvc.perform(postJson("/api/me/onboarding", Map.of("sports", List.of("SKI")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("SPORT_INVALID")));
    }

    // ===== 頭像 / Avatar =====

    @Test
    void pngBecomesSquareJpeg() throws Exception {
        String token = api.registerAndLogin("square@example.com", "square2026", "square_user");
        // 檔名和 Content-Type 都說是 PNG，但檔頭才是依據 / Name and type claim PNG; the header decides
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", png(800, 600));
        MvcResult result = mvc.perform(multipart("/api/me/avatar").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl", matchesPattern("/uploads/avatars/\\d+-[0-9a-f-]{36}\\.jpg")))
                .andReturn();
        String url = read(result, "$.avatarUrl");
        String name = url.substring(url.lastIndexOf('/') + 1);
        Path saved = Path.of(uploadDir).toAbsolutePath().resolve("avatars").resolve(name);
        BufferedImage image = ImageIO.read(saved.toFile());
        assertEquals(512, image.getWidth());
        assertEquals(512, image.getHeight());

        // 規格的公開路徑讀得到，路徑穿越讀不到 / Readable at the spec's public path; traversal is refused
        byte[] body = mvc.perform(get("/api/files/avatars/" + name))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertEquals(512, ImageIO.read(new ByteArrayInputStream(body)).getWidth());
        mvc.perform(get("/api/files/avatars/..%2Fsecret.jpg")).andExpect(status().is4xxClientError());

        // 換新頭像後舊檔被刪 / The old file is deleted after a new upload
        mvc.perform(multipart("/api/me/avatar").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertFalse(Files.exists(saved));
    }

    @Test
    void textFileNamedJpgIsRejected() throws Exception {
        String token = api.registerAndLogin("fake@example.com", "fake20266", "fake_user");
        MockMultipartFile fake = new MockMultipartFile("file", "photo.jpg", "image/jpeg", "not a picture".getBytes());
        mvc.perform(multipart("/api/me/avatar").file(fake).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("FILE_TYPE_INVALID")));
    }

    @Test
    void webpIsKeptWithoutResizing() throws Exception {
        String token = api.registerAndLogin("webp@example.com", "webp20266", "webp_user");
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
        mvc.perform(multipart("/api/me/avatar").file(new MockMultipartFile("file", "a.bin", "application/octet-stream",
                        webp)).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl", matchesPattern(".*\\.webp")));
    }

    // ===== 規格路徑別名 / The spec's path aliases =====

    @Test
    void settingsAliasReplacesAllThree() throws Exception {
        String token = api.registerAndLogin("theme@example.com", "theme2026", "theme_user");
        mvc.perform(get("/api/me/settings").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme", is("SYSTEM")))
                .andExpect(jsonPath("$.language", is("ZH_TW")))
                .andExpect(jsonPath("$.distanceUnit", is("KM")));
        mvc.perform(putJson("/api/me/settings", Map.of("theme", "DARK", "language", "EN", "distanceUnit", "MI"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language", is("EN")));
        // 舊路徑看到同一份資料 / The older path sees the same data
        mvc.perform(get("/api/me/preferences").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.language", is("en")))
                .andExpect(jsonPath("$.theme", is("DARK")));
        // 整筆取代：少送一個就是驗證錯誤 / Full replace: a missing field is a validation error
        mvc.perform(putJson("/api/me/settings", Map.of("theme", "LIGHT", "language", "EN"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")));
    }

    @Test
    void logoutAllAliasSignsOutEveryDevice() throws Exception {
        String token = api.registerAndLogin("everywhere@example.com", "every2026", "every_user");
        String other = api.login("everywhere@example.com", "every2026", "Tablet");
        mvc.perform(post("/api/me/logout-all").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", bearer(other))).andExpect(status().isUnauthorized());
    }

    @Test
    void deleteAliasNeedsCurrentPassword() throws Exception {
        String token = api.registerAndLogin("drop@example.com", "drop20266", "drop_user");
        mvc.perform(delete("/api/me").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("password", "wrong-pass1"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("WRONG_PASSWORD")));
        mvc.perform(delete("/api/me").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("password", "drop20266"))))
                .andExpect(status().isNoContent());
        // 冷靜期內登入回 accountRestored / Logging in during the grace period restores the account
        mvc.perform(postJson("/api/auth/login", Map.of("account", "drop@example.com", "password", "drop20266")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountRestored", is(true)));
    }

    // ===== 通知 / Notifications =====

    @Test
    void demoSeedPagingAndUnreadCount() throws Exception {
        String token = api.registerAndLogin("bell@example.com", "bell20266", "bell_user");
        mvc.perform(post("/api/notifications/read-all").header("Authorization", bearer(token)));
        mvc.perform(post("/api/dev/notifications/seed").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created", is(6)));
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.count", is(3)));

        MvcResult first = mvc.perform(get("/api/notifications").param("page", "0").param("size", "5")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(5)))
                .andExpect(jsonPath("$.hasNext", is(true)))
                .andReturn();
        Integer total = read(first, "$.unreadCount");
        assertTrue(total >= 3);
        // 每頁最多 50 筆 / At most 50 a page
        mvc.perform(get("/api/notifications").param("size", "500").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.size", is(50)))
                .andExpect(jsonPath("$.hasNext", is(false)));

        mvc.perform(post("/api/notifications/read-all").header("Authorization", bearer(token)));
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.count", is(0)));
    }

    @Test
    void cannotReadSomeoneElsesNotification() throws Exception {
        String alice = api.registerAndLogin("alice@example.com", "alice2026", "alice_user");
        String bob = api.registerAndLogin("bob@example.com", "bob202666", "bob_user");
        mvc.perform(post("/api/dev/notifications/seed").header("Authorization", bearer(alice)));
        MvcResult list = mvc.perform(get("/api/notifications").header("Authorization", bearer(alice))).andReturn();
        Integer id = read(list, "$.items[0].id");
        mvc.perform(post("/api/notifications/" + id + "/read").header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());
    }

    @Test
    void meEndpointsNeedLogin() throws Exception {
        for (String url : List.of("/api/me", "/api/me/settings", "/api/me/privacy", "/api/me/notification-settings",
                "/api/notifications", "/api/notifications/unread-count")) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/me/onboarding")).andExpect(status().isUnauthorized());
    }
}

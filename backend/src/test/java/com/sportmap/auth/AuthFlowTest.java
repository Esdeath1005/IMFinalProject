package com.sportmap.auth;

import static com.sportmap.auth.TestApi.bearer;
import static com.sportmap.auth.TestApi.postJson;
import static com.sportmap.auth.TestApi.read;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 工作包 A：註冊、登入、鎖定、登出、遠端登出、重新驗證、兩步驟、Google、忘記密碼、改 Email。
 * Work package A flows end to end.
 */
// 用自己的記憶體資料庫，不和其他測試共用 / Own in-memory database, not shared with other test classes
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:authflow;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
class AuthFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DevOutbox outbox;

    @Autowired
    private TotpService totp;

    // 不連 Google，用假的 / Never call Google in tests
    @MockitoBean
    private GoogleTokenVerifier google;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc, outbox);
    }

    @Test
    void registerVerifyAndReadProfile() throws Exception {
        String token = api.registerAndLogin("newbie@example.com", "trail2026", "newbie");
        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username", is("newbie")))
                .andExpect(jsonPath("$.plan", is("FREE")));
    }

    @Test
    void weakPasswordAndDuplicateEmailAreRejected() throws Exception {
        mvc.perform(postJson("/api/auth/register",
                        Map.of("email", "weak@example.com", "password", "short", "displayName", "弱")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("PASSWORD_TOO_WEAK")));
        mvc.perform(postJson("/api/auth/register",
                        Map.of("email", "trail@example.com", "password", "abcd1234", "displayName", "重複")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("EMAIL_TAKEN")));
        mvc.perform(postJson("/api/auth/register",
                        Map.of("email", "dup-name@example.com", "password", "abcd1234", "displayName", "重複",
                                "username", "@Trail_Walker")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("USERNAME_TAKEN")));
    }

    @Test
    void protectedApisNeedToken() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code", is("UNAUTHENTICATED")));
        mvc.perform(get("/api/me").header("Authorization", "Bearer not-a-token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/places")).andExpect(status().isOk());
    }

    @Test
    void demoAccountLogsInWithEmailOrUsername() throws Exception {
        api.login("trail@example.com", "hiking2026", "Pixel 8");
        api.login("@trail_walker", "hiking2026", "Pixel 8");
    }

    @Test
    void fiveWrongPasswordsLockTheAccount() throws Exception {
        api.registerAndLogin("locked@example.com", "right2026", "lockme");
        for (int i = 0; i < 4; i++) {
            mvc.perform(postJson("/api/auth/login", Map.of("account", "locked@example.com", "password", "wrong2026")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code", is("INVALID_CREDENTIALS")));
        }
        mvc.perform(postJson("/api/auth/login", Map.of("account", "locked@example.com", "password", "wrong2026")))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code", is("ACCOUNT_LOCKED")));
        // 鎖定期間密碼對了也不行 / Even the right password fails while locked
        mvc.perform(postJson("/api/auth/login", Map.of("account", "locked@example.com", "password", "right2026")))
                .andExpect(status().isLocked());
    }

    @Test
    void logoutAndRemoteLogoutKillTokensImmediately() throws Exception {
        api.registerAndLogin("devices@example.com", "multi2026", "devices");
        String phone = api.login("devices@example.com", "multi2026", "Pixel 8");
        String tablet = api.login("devices@example.com", "multi2026", "Galaxy Tab");

        MvcResult list = mvc.perform(get("/api/me/sessions").header("Authorization", bearer(phone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andReturn();
        List<Integer> others = read(list, "$[?(@.deviceName == 'Galaxy Tab')].id");

        // 從手機遠端登出平板 / Sign the tablet out from the phone
        mvc.perform(delete("/api/me/sessions/" + others.get(0)).header("Authorization", bearer(phone)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/me").header("Authorization", bearer(tablet))).andExpect(status().isUnauthorized());

        // 登出所有裝置 / Sign out everywhere
        mvc.perform(post("/api/me/sessions/logout-all").header("Authorization", bearer(phone)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/me").header("Authorization", bearer(phone))).andExpect(status().isUnauthorized());

        // 一般登出 / Plain logout
        String again = api.login("devices@example.com", "multi2026", "Pixel 8");
        mvc.perform(post("/api/auth/logout").header("Authorization", bearer(again))).andExpect(status().isOk());
        mvc.perform(get("/api/me").header("Authorization", bearer(again))).andExpect(status().isUnauthorized());
    }

    @Test
    void newDeviceLoginCreatesSecurityNotification() throws Exception {
        api.registerAndLogin("alert@example.com", "alert2026", "alerted");
        String token = api.login("alert@example.com", "alert2026", "Unknown iPhone");
        mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].type", is("SECURITY")))
                .andExpect(jsonPath("$.items[0].title", is("新裝置登入通知")));
    }

    @Test
    void changePasswordNeedsReauth() throws Exception {
        String token = api.registerAndLogin("reauth@example.com", "first2026", "reauther");
        mvc.perform(put("/api/me/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(TestApi.json(Map.of("newPassword", "second2026"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", is("REAUTH_REQUIRED")));

        mvc.perform(postJson("/api/auth/reauth", Map.of("password", "nope2026")).header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code", is("REAUTH_FAILED")));

        String reauth = api.reauth(token, "first2026");
        mvc.perform(put("/api/me/password").header("Authorization", bearer(token)).header("X-Reauth-Token", reauth)
                        .contentType(MediaType.APPLICATION_JSON).content(TestApi.json(Map.of("newPassword", "second2026"))))
                .andExpect(status().isOk());

        mvc.perform(postJson("/api/auth/login", Map.of("account", "reauth@example.com", "password", "first2026")))
                .andExpect(status().isUnauthorized());
        api.login("reauth@example.com", "second2026", "Pixel 8");
    }

    @Test
    void totpTwoFactorAndRecoveryCode() throws Exception {
        String token = api.registerAndLogin("totp@example.com", "totp20266", "totpuser");
        String reauth = api.reauth(token, "totp20266");
        MvcResult setup = mvc.perform(post("/api/me/2fa/totp/setup").header("Authorization", bearer(token))
                        .header("X-Reauth-Token", reauth))
                .andExpect(status().isOk())
                .andReturn();
        String secret = read(setup, "$.secret");

        MvcResult enabled = mvc.perform(postJson("/api/me/2fa/totp/enable", Map.of("code", totp.currentCode(secret)))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryCodes", hasSize(10)))
                .andReturn();
        String recovery = TestApi.<List<String>>read(enabled, "$.recoveryCodes").get(0);

        // 密碼對了還要第二步 / Password alone is not enough now
        MvcResult challenge = mvc.perform(postJson("/api/auth/login",
                        Map.of("account", "totp@example.com", "password", "totp20266")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorRequired", is(true)))
                .andExpect(jsonPath("$.twoFactorMethod", is("TOTP")))
                .andReturn();
        String challengeToken = read(challenge, "$.challengeToken");

        mvc.perform(postJson("/api/auth/login/2fa", Map.of("challengeToken", challengeToken, "code", "000000")))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/auth/login/2fa",
                        Map.of("challengeToken", challengeToken, "code", totp.currentCode(secret))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());

        // 備用碼只能用一次 / A recovery code works once
        mvc.perform(postJson("/api/auth/login/2fa", Map.of("challengeToken", challengeToken, "code", recovery)))
                .andExpect(status().isOk());
        mvc.perform(postJson("/api/auth/login/2fa", Map.of("challengeToken", challengeToken, "code", recovery)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void smsTwoFactorIsSimulated() throws Exception {
        String token = api.registerAndLogin("sms@example.com", "sms202666", "smsuser");
        String reauth = api.reauth(token, "sms202666");
        mvc.perform(postJson("/api/me/phone", Map.of("phone", "0912-345-678"))
                        .header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated", is(true)));
        mvc.perform(postJson("/api/me/phone/confirm", Map.of("code", api.latestCode("0912345678")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/me/2fa/sms/setup").header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk());
        mvc.perform(postJson("/api/me/2fa/sms/enable", Map.of("code", api.latestCode("0912345678")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        MvcResult challenge = mvc.perform(postJson("/api/auth/login",
                        Map.of("account", "sms@example.com", "password", "sms202666")))
                .andExpect(jsonPath("$.twoFactorMethod", is("SMS")))
                .andExpect(jsonPath("$.maskedPhone", is("0912***678")))
                .andReturn();
        mvc.perform(postJson("/api/auth/login/2fa", Map.of("challengeToken", read(challenge, "$.challengeToken"),
                        "code", api.latestCode("0912345678"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    @Test
    void googleSignInCreatesThenReusesAccount() throws Exception {
        when(google.verify(anyString())).thenReturn(new GoogleTokenVerifier.GoogleIdentity(
                "google-sub-123", "hiker.g@gmail.com", true, "Google 山友", "https://example.com/a.png"));
        MvcResult first = mvc.perform(postJson("/api/auth/google", Map.of("idToken", "fake", "deviceName", "Pixel 8")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newUser", is(true)))
                .andExpect(jsonPath("$.user.emailVerified", is(true)))
                .andReturn();
        String token = read(first, "$.token");
        mvc.perform(postJson("/api/auth/google", Map.of("idToken", "fake", "deviceName", "Pixel 8")))
                .andExpect(jsonPath("$.newUser", is(false)));

        // 只有 Google 的帳號不能解除 Google / A Google-only account can't unlink Google
        String reauth = read(mvc.perform(postJson("/api/auth/reauth", Map.of("googleIdToken", "fake"))
                .header("Authorization", bearer(token))).andExpect(status().isOk()).andReturn(), "$.reauthToken");
        mvc.perform(delete("/api/me/linked-accounts/google").header("Authorization", bearer(token))
                        .header("X-Reauth-Token", reauth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("LAST_LOGIN_METHOD")));

        // Apple 模擬連結 / Simulated Apple link
        mvc.perform(postJson("/api/me/linked-accounts/apple", Map.of()).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.provider == 'APPLE')].simulated", hasSize(1)));
    }

    @Test
    void forgotAndResetPassword() throws Exception {
        String token = api.registerAndLogin("forgot@example.com", "old202666", "forgetful");
        mvc.perform(postJson("/api/auth/forgot-password", Map.of("email", "forgot@example.com")))
                .andExpect(status().isOk());
        mvc.perform(postJson("/api/auth/forgot-password", Map.of("email", "nobody@example.com")))
                .andExpect(status().isOk());
        mvc.perform(postJson("/api/auth/reset-password", Map.of("email", "forgot@example.com",
                        "code", api.latestCode("forgot@example.com"), "newPassword", "new202666")))
                .andExpect(status().isOk());
        // 舊 token 失效 / The old token stops working
        mvc.perform(get("/api/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
        api.login("forgot@example.com", "new202666", "Pixel 8");
    }

    @Test
    void changeEmailNeedsCodeFromNewAddress() throws Exception {
        String token = api.registerAndLogin("old-mail@example.com", "mail20266", "mailer");
        String reauth = api.reauth(token, "mail20266");
        mvc.perform(postJson("/api/me/email", Map.of("newEmail", "new-mail@example.com"))
                        .header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk());
        String code = api.latestCode("new-mail@example.com");
        mvc.perform(postJson("/api/me/email/confirm", Map.of("code", code)).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("new-mail@example.com")));
        api.login("new-mail@example.com", "mail20266", "Pixel 8");
    }

    @Test
    void totpMatchesRfc6238Vector() {
        // RFC 6238 附錄 B：密鑰 "12345678901234567890"，T=59 秒 → 94287082（取後 6 碼）
        String secret = TotpService.base32Encode("12345678901234567890".getBytes());
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", secret);
        assertEquals("287082", totp.codeAt(secret, 59 / 30));
        assertEquals("081804", totp.codeAt(secret, 1111111109L / 30));
        assertNotEquals(totp.newSecret(), totp.newSecret());
    }
}

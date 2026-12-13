package com.sportmap;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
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
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/**
 * 註冊、驗證、登入 API 測試（工作包 A）/ Sign-up, verify and sign-in API tests (work package A).
 * 每個測試用不同的 Email，彼此不互相影響 / Each test uses its own email so they do not interfere.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    @Autowired
    private MockMvc mockMvc;

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String register(String email, String password) throws Exception {
        String json = postJson("/api/auth/register", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.validMinutes", is(10)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.demoCode");
    }

    @Test
    void demoAccountCanSignIn() throws Exception {
        postJson("/api/auth/login", "{\"email\":\"Trail@Example.com \",\"password\":\"hiking2026\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.user.id", is(1)))
                .andExpect(jsonPath("$.user.displayName", is("山林小徑")))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void signUpVerifyThenUseTheToken() throws Exception {
        String code = register("new.hiker@example.com", "summit2026");

        // 還沒驗證不能登入 / Cannot sign in before verifying
        postJson("/api/auth/login", "{\"email\":\"new.hiker@example.com\",\"password\":\"summit2026\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", is("NOT_VERIFIED")));

        String json = postJson("/api/auth/verify", "{\"email\":\"new.hiker@example.com\",\"code\":\"" + code + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.emailVerified", is(true)))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.token");
        int id = JsonPath.read(json, "$.user.id");

        // 帶 token 就是新會員，不帶就是示範使用者 / With the token it is the new member, without it the demo user
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.id", is(id)))
                .andExpect(jsonPath("$.email", is("new.hiker@example.com")));
        mockMvc.perform(get("/api/me")).andExpect(jsonPath("$.id", is(1)));
        // 新會員還沒有行程 / The new member has no trips yet
        mockMvc.perform(get("/api/trips").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(0)));

        // 登出後 token 失效 / The token stops working after sign-out
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error", is("BAD_TOKEN")));

        // 驗證過之後可以用密碼登入 / After verifying, the password works
        postJson("/api/auth/login", "{\"email\":\"new.hiker@example.com\",\"password\":\"summit2026\"}")
                .andExpect(status().isOk());
    }

    @Test
    void badSignUpsAreRejected() throws Exception {
        postJson("/api/auth/register", "{\"email\":\"not-an-email\",\"password\":\"summit2026\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("BAD_EMAIL")));
        postJson("/api/auth/register", "{\"email\":\"short@example.com\",\"password\":\"abc123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("WEAK_PASSWORD")));
        postJson("/api/auth/register", "{\"email\":\"digits@example.com\",\"password\":\"12345678\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("WEAK_PASSWORD")));
        // 示範帳號已經註冊過 / The demo account already exists
        postJson("/api/auth/register", "{\"email\":\"trail@example.com\",\"password\":\"summit2026\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("EMAIL_TAKEN")));
    }

    @Test
    void wrongCodesCountDownAndResendWaits() throws Exception {
        String code = register("code.test@example.com", "summit2026");
        String wrong = code.equals("000000") ? "111111" : "000000";
        postJson("/api/auth/verify", "{\"email\":\"code.test@example.com\",\"code\":\"" + wrong + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("BAD_CODE")))
                .andExpect(jsonPath("$.attemptsLeft", is(4)));
        // 剛寄出不能馬上重寄 / Cannot resend right away
        postJson("/api/auth/resend", "{\"email\":\"code.test@example.com\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error", is("TOO_SOON")));
        // 正確的碼仍然有效 / The right code still works
        postJson("/api/auth/verify", "{\"email\":\"code.test@example.com\",\"code\":\"" + code + "\"}")
                .andExpect(status().isOk());
    }

    @Test
    void fiveWrongPasswordsLockTheAccount() throws Exception {
        String code = register("lock.test@example.com", "summit2026");
        postJson("/api/auth/verify", "{\"email\":\"lock.test@example.com\",\"code\":\"" + code + "\"}");

        for (int left = 4; left >= 1; left--) {
            postJson("/api/auth/login", "{\"email\":\"lock.test@example.com\",\"password\":\"wrong1234\"}")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.attemptsLeft", is(left)));
        }
        postJson("/api/auth/login", "{\"email\":\"lock.test@example.com\",\"password\":\"wrong1234\"}")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.error", is("LOCKED")))
                .andExpect(jsonPath("$.lockedUntil", notNullValue()));
        // 鎖定期間正確密碼也不行 / Even the right password is refused while locked
        postJson("/api/auth/login", "{\"email\":\"lock.test@example.com\",\"password\":\"summit2026\"}")
                .andExpect(status().isLocked());
    }

    @Test
    void madeUpTokensAreRefused() throws Exception {
        mockMvc.perform(get("/api/trips").header("Authorization", "Bearer made-up-token"))
                .andExpect(status().isUnauthorized());
        // 登入 API 不看舊 token / Sign-in ignores a stale token
        mockMvc.perform(post("/api/auth/login").header("Authorization", "Bearer made-up-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"trail@example.com\",\"password\":\"hiking2026\"}"))
                .andExpect(status().isOk());
    }
}

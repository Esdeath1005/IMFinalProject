package com.sportmap.auth;

import static com.sportmap.auth.TestApi.bearer;
import static com.sportmap.auth.TestApi.postJson;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 第 1 階段補齊的項目：後台 ADMIN 登入、auth_events 稽核紀錄、fieldErrors、驗證碼每小時上限、7 天冷靜期與取消刪除。
 * Items added in stage 1: ADMIN back-office login, the auth_events audit log, fieldErrors, the hourly code limit,
 * the 7-day deletion grace period and cancel-deletion.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:authhardening;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "app.admin.email=Admin@Example.com",
        "app.admin.password=adminpass2026"})
@AutoConfigureMockMvc
class AuthHardeningTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DevOutbox outbox;

    @Autowired
    private UserRepository users;

    @Autowired
    private AuthEventRepository events;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private GoogleTokenVerifier google;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(mvc, outbox);
    }

    // ===== 後台登入 / Back-office login =====

    @Test
    void adminSeededFromEnvironment() {
        User admin = users.findByEmail("admin@example.com").orElseThrow();
        assertEquals(User.Role.ADMIN, admin.getRole());
        assertTrue(admin.isEmailVerified());
    }

    @Test
    void adminPagesNeedLogin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/admin/login"));
        mvc.perform(get("/admin/places")).andExpect(status().is3xxRedirection());
        // 登入頁本身是公開的 / The login page itself is public
        mvc.perform(get("/admin/login")).andExpect(status().isOk());
    }

    @Test
    void adminFormLoginWorksAndUserGets403() throws Exception {
        mvc.perform(formLogin("/admin/login").userParameter("email").user("admin@example.com")
                        .password("adminpass2026"))
                .andExpect(redirectedUrl("/admin"));
        mvc.perform(formLogin("/admin/login").userParameter("email").user("admin@example.com").password("wrong-pass1"))
                .andExpect(redirectedUrl("/admin/login?error"));
        // 一般會員帳密對了也進不去 / A plain member is refused even with the right password
        mvc.perform(get("/admin").with(user("trail@example.com").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user("admin@example.com").roles("ADMIN"))).andExpect(status().isOk());
    }

    // ===== 錯誤格式 / Error format =====

    @Test
    void validationErrorsListFieldErrors() throws Exception {
        mvc.perform(postJson("/api/auth/register", Map.of("email", "not-an-email", "password", "abc12345",
                        "displayName", "測試")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field", is("email")));
    }

    @Test
    void unauthenticatedErrorUsesSharedFormat() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code", is("UNAUTHENTICATED")))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
        // 地點不用登入 / Places stay public
        mvc.perform(get("/api/places")).andExpect(status().isOk());
    }

    // ===== 稽核紀錄 / Audit log =====

    @Test
    void keyActionsWriteAuthEvents() throws Exception {
        String token = api.registerAndLogin("audit@example.com", "hiking2026", "audit_user");
        long id = users.findByEmail("audit@example.com").orElseThrow().getId();
        mvc.perform(postJson("/api/auth/login", Map.of("account", "audit@example.com", "password", "wrong-pass1")))
                .andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/auth/logout", Map.of()).header("Authorization", bearer(token)))
                .andExpect(status().is2xxSuccessful());

        List<AuthEvent.Type> types = events.findByUserIdOrderByIdAsc(id).stream().map(AuthEvent::getType).toList();
        assertEquals(List.of(AuthEvent.Type.REGISTER, AuthEvent.Type.VERIFY, AuthEvent.Type.LOGIN_SUCCESS,
                AuthEvent.Type.LOGIN_FAIL, AuthEvent.Type.LOGOUT), types);
    }

    @Test
    void unknownEmailLoginIsAuditedWithoutUser() throws Exception {
        mvc.perform(postJson("/api/auth/login", Map.of("account", "Nobody@Example.com", "password", "hiking2026")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code", is("INVALID_CREDENTIALS")));
        assertTrue(events.findAll().stream().anyMatch(e -> e.getUserId() == null
                && "nobody@example.com".equals(e.getEmail()) && e.getType() == AuthEvent.Type.LOGIN_FAIL));
    }

    // ===== 驗證碼每小時上限 / Hourly code limit =====

    @Test
    void atMostFiveCodesPerHour() throws Exception {
        String email = "hourly@example.com";
        mvc.perform(postJson("/api/auth/register", Map.of("email", email, "password", "hiking2026",
                "displayName", "測試者"))).andExpect(status().isOk());
        for (int sent = 1; sent < VerificationCodeService.MAX_PER_HOUR; sent++) {
            ageCodes(email, Duration.ofSeconds(61));
            mvc.perform(postJson("/api/auth/resend-code", Map.of("email", email, "purpose", "REGISTER")))
                    .andExpect(status().isOk());
        }
        ageCodes(email, Duration.ofSeconds(61));
        mvc.perform(postJson("/api/auth/resend-code", Map.of("email", email, "purpose", "REGISTER")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code", is("CODE_COOLDOWN")));
    }

    // 把這個 Email 的驗證碼往前推，模擬時間經過 / Push this email's codes back in time
    private void ageCodes(String email, Duration by) {
        jdbc.update("update verification_codes set created_at = dateadd('SECOND', ?, created_at) where target = ?",
                -by.toSeconds(), email);
    }

    // ===== 刪除帳號 / Account deletion =====

    @Test
    void deletionWaitsSevenDaysAndCanBeCancelled() throws Exception {
        String token = api.registerAndLogin("leaving@example.com", "hiking2026", "leaving_user");
        String reauth = api.reauth(token, "hiking2026");
        mvc.perform(postJson("/api/me/delete", Map.of("confirmUsername", "leaving_user"))
                        .header("Authorization", bearer(token)).header("X-Reauth-Token", reauth))
                .andExpect(status().isOk());
        User u = users.findByEmail("leaving@example.com").orElseThrow();
        assertEquals(User.Status.PENDING_DELETION, u.getStatus());
        Duration grace = Duration.between(Instant.now(), u.getDeletionScheduledAt());
        assertTrue(grace.compareTo(Duration.ofDays(7).minusMinutes(5)) > 0 && grace.compareTo(Duration.ofDays(7)) <= 0,
                "冷靜期應該是 7 天 / grace period should be 7 days, was " + grace);

        mvc.perform(postJson("/api/auth/cancel-deletion", Map.of("account", "leaving@example.com",
                        "password", "hiking2026", "deviceName", "Pixel 8")))
                .andExpect(status().isOk());
        assertEquals(User.Status.ACTIVE, users.findByEmail("leaving@example.com").orElseThrow().getStatus());
        List<AuthEvent.Type> types = events.findByUserIdOrderByIdAsc(u.getId()).stream().map(AuthEvent::getType)
                .toList();
        assertTrue(types.contains(AuthEvent.Type.DELETE_REQUEST) && types.contains(AuthEvent.Type.DELETE_CANCEL),
                types.toString());
    }
}

package com.sportmap.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;

/**
 * 測試用小工具：送 JSON、註冊並登入一個新帳號。
 * Test helpers: send JSON, register and sign in a fresh account.
 */
public final class TestApi {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MockMvc mvc;
    private final DevOutbox outbox;

    public TestApi(MockMvc mvc, DevOutbox outbox) {
        this.mvc = mvc;
        this.outbox = outbox;
    }

    public static String json(Object body) {
        try {
            return MAPPER.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static <T> T read(MvcResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** 帶 JSON 的 POST / POST with a JSON body */
    public static MockHttpServletRequestBuilder postJson(String url, Object body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }

    public String latestCode(String to) {
        return outbox.latestCode(to).orElseThrow(() -> new AssertionError("沒有寄給 " + to + " 的驗證碼"));
    }

    /** 註冊＋驗證，回傳登入 token / Register and verify; returns the login token */
    public String registerAndLogin(String email, String password, String username) throws Exception {
        mvc.perform(postJson("/api/auth/register",
                        Map.of("email", email, "password", password, "displayName", "測試者", "username", username)))
                .andExpect(status().isOk());
        MvcResult verified = mvc.perform(postJson("/api/auth/verify",
                        Map.of("email", email, "code", latestCode(email), "deviceName", "Pixel 8", "platform", "Android")))
                .andExpect(status().isOk())
                .andReturn();
        return read(verified, "$.token");
    }

    /** 用密碼登入，回傳 token / Log in with a password; returns the token */
    public String login(String account, String password, String deviceName) throws Exception {
        MvcResult result = mvc.perform(postJson("/api/auth/login",
                        Map.of("account", account, "password", password, "deviceName", deviceName, "platform", "Android")))
                .andExpect(status().isOk())
                .andReturn();
        return read(result, "$.token");
    }

    /** 取得 reauthToken / Get a reauthToken */
    public String reauth(String token, String password) throws Exception {
        MvcResult result = mvc.perform(postJson("/api/auth/reauth", Map.of("password", password))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return read(result, "$.reauthToken");
    }
}

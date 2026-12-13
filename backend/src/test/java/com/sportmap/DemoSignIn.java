package com.sportmap;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.Filter;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

/**
 * 測試用：以示範帳號 trail@example.com（使用者 1）登入，回傳每個請求都自動帶 token 的 MockMvc。
 * 要登入的 API（例如 /api/trips）測試時用這個，寫法和原本的 MockMvc 一樣。
 *
 * For tests: signs in as the demo account trail@example.com (user 1) and returns a MockMvc that sends the
 * token on every request. Use it for APIs that need a login (e.g. /api/trips); it is used like any MockMvc.
 */
public final class DemoSignIn {

    private DemoSignIn() {
    }

    public static MockMvc mockMvc(WebApplicationContext context) throws Exception {
        Filter[] filters = context.getBeansOfType(Filter.class).values().toArray(new Filter[0]);
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).addFilters(filters).build();
        String json = anonymous.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"trail@example.com\",\"password\":\"hiking2026\",\"deviceName\":\"test\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.token");
        return MockMvcBuilders.webAppContextSetup(context).addFilters(filters)
                .defaultRequest(get("/").header("Authorization", "Bearer " + token))
                .build();
    }
}

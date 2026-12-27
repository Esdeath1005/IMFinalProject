package com.sportmap;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.admin.AdminActionRepository;
import com.sportmap.admin.AdminPackService;

/**
 * 主題包管理（示範資料）：長條圖與完成率、上下架、改目標、錯誤輸入，以及寫進操作紀錄。
 * Theme-pack management (demo data): charts and rates, listing, goal edits, bad input and the action log.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminPacksTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AdminPackService service;
    @Autowired private AdminActionRepository actions;

    // 示範資料在記憶體裡，每個測試後回到原樣 / Demo data lives in memory; reset after each test
    @AfterEach
    void reset() {
        service.reset();
    }

    @Test
    void pageShowsChartsTableAndHardestTask() throws Exception {
        mockMvc.perform(get("/admin/packs").param("pack", "body"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("示範資料")))
                .andExpect(content().string(containsString("主題包管理")))
                .andExpect(content().string(containsString("體態鍛鍊：每個任務有幾人完成")))
                .andExpect(content().string(containsString("最少人完成的是「登山累積爬升」，58 人中只有 9 人（16%）")))
                .andExpect(content().string(containsString("<td>14%</td>")));
        // 不認得的代碼就顯示第一個 / An unknown code falls back to the first pack
        mockMvc.perform(get("/admin/packs").param("pack", "nope")).andExpect(status().isOk());
    }

    @Test
    void lowerAGoalAndItIsLogged() throws Exception {
        long before = actions.count();
        mockMvc.perform(post("/admin/packs/body/targets")
                        .param("target0", "3").param("target1", "1").param("target2", "500"))
                .andExpect(redirectedUrl("/admin/packs?pack=body&edit=true"));
        assertEquals(500, service.find("body").orElseThrow().getTasks().get(2).getTarget());
        assertEquals(before + 1, actions.count());
        mockMvc.perform(get("/admin"))
                .andExpect(content().string(containsString("調整主題包目標")))
                .andExpect(content().string(containsString("登山累積爬升 1000→500")));
    }

    @Test
    void goalsBelowOneAreRefused() throws Exception {
        long before = actions.count();
        mockMvc.perform(post("/admin/packs/body/targets")
                .param("target0", "0").param("target1", "1").param("target2", "abc"));
        assertEquals(3, service.find("body").orElseThrow().getTasks().get(0).getTarget());
        assertEquals(before, actions.count());
    }

    @Test
    void takeDownAndListAgain() throws Exception {
        mockMvc.perform(post("/admin/packs/date/listed").param("to", "false"))
                .andExpect(redirectedUrl("/admin/packs?pack=date"));
        assertFalse(service.find("date").orElseThrow().isListed());
        mockMvc.perform(get("/admin/packs")).andExpect(content().string(containsString("重新上架")));
        mockMvc.perform(post("/admin/packs/date/listed").param("to", "true"));
        assertTrue(service.find("date").orElseThrow().isListed());
        mockMvc.perform(post("/admin/packs/nope/listed").param("to", "true")).andExpect(status().isNotFound());
    }
}

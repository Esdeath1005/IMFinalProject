package com.sportmap;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * 遊戲化 API 測試（工作包 G）/ Gamification API tests (work package G).
 */
@SpringBootTest
@AutoConfigureMockMvc
class GamificationApiTest {

    @Autowired
    private org.springframework.web.context.WebApplicationContext context;
    // 統計、成就 API 要登入（第 1 份），以示範帳號（使用者 1）登入 / These APIs need a login (share 1); sign in as demo user 1
    private MockMvc mockMvc;

    @org.junit.jupiter.api.BeforeEach
    void signIn() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
    }

    @Test
    void badgesComeFromTheCheckins() throws Exception {
        mockMvc.perform(get("/api/achievements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(18)))
                .andExpect(jsonPath("$.badges", hasSize(18)))
                .andExpect(jsonPath("$.badges[0].code", is("FIRST_LIGHT")))
                .andExpect(jsonPath("$.badges[0].earned", is(true)))
                .andExpect(jsonPath("$.badges[0].unlockedAt", notNullValue()))
                .andExpect(jsonPath("$.badges[1].rarityLabel", is("稀有")));
    }

    @Test
    void stampBookHasAll22Counties() throws Exception {
        mockMvc.perform(get("/api/stamps"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(22)))
                .andExpect(jsonPath("$.stamps[0].label", is("基隆")))
                .andExpect(jsonPath("$.stamps[4].label", is("新竹市")))
                .andExpect(jsonPath("$.stamps[1].stamped", is(true)));   // 示範使用者住台北 / the demo user lives in Taipei
    }

    @Test
    void equippingTitles() throws Exception {
        String json = mockMvc.perform(get("/api/titles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(8)))
                .andExpect(jsonPath("$.equipped", notNullValue()))
                .andReturn().getResponse().getContentAsString();
        List<String> owned = JsonPath.read(json, "$.titles[?(@.owned == true)].code");
        String target = owned.get(owned.size() - 1);
        mockMvc.perform(put("/api/me/title").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + target + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titles[?(@.code == '" + target + "')].equipped", hasItem(true)));

        // 只能有一個使用中 / Only one can be equipped
        String after = mockMvc.perform(get("/api/titles")).andReturn().getResponse().getContentAsString();
        List<Object> equipped = JsonPath.read(after, "$.titles[?(@.equipped == true)]");
        org.junit.jupiter.api.Assertions.assertEquals(1, equipped.size());

        mockMvc.perform(put("/api/me/title").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"NO_SUCH\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/me/title").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void evaluatingTwiceUnlocksNothingNew() throws Exception {
        mockMvc.perform(post("/api/achievements/evaluate")).andExpect(status().isOk());
        mockMvc.perform(post("/api/achievements/evaluate"))
                .andExpect(jsonPath("$.badges", hasSize(0)))
                .andExpect(jsonPath("$.stamps", hasSize(0)))
                .andExpect(jsonPath("$.titles", hasSize(0)));
    }

    @Test
    void snowSeasonBadgeUnlocksWithAWinterSummitCheckin() throws Exception {
        // 合歡山主峰（地點 1，3417 m）在 2031 年 1 月打卡，雪季限定一定會解鎖（如果之前還沒拿到）
        // A check-in at Hehuan (place 1, 3417 m) in January 2031 unlocks the snow badge if not earned yet
        String json = mockMvc.perform(post("/api/stats/sample-checkins").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":1,\"checkedInAt\":\"2031-01-10T07:00:00\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(get("/api/achievements"))
                .andExpect(jsonPath("$.badges[?(@.code == 'SNOW_SEASON')].earned", hasItem(true)));
        // 拿到的徽章不會因為刪掉打卡而消失 / An earned badge stays after the check-in is deleted
        mockMvc.perform(delete("/api/stats/sample-checkins/" + JsonPath.read(json, "$.id")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/achievements"))
                .andExpect(jsonPath("$.badges[?(@.code == 'SNOW_SEASON')].earned", hasItem(true)));
    }
}

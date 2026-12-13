package com.sportmap;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.admin.AdminActionRepository;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.place.PlaceStatus;

/**
 * 管理後台地點管理：列表、搜尋、新增、編輯、上下架。
 * 每個測試結束都會回復資料庫（@Transactional），其他測試看到的還是 39 個地點。
 *
 * Admin place management: list, search, add, edit, take down and list again.
 * Each test is rolled back (@Transactional), so other tests still see the 39 seeded places.
 */
@SpringBootTest
@AutoConfigureMockMvc
// 後台要 ADMIN 登入（第 1 份）/ The back office needs an ADMIN login (share 1)
@WithMockUser(roles = "ADMIN")
@Transactional
class AdminPlacesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlaceRepository places;

    @Autowired
    private AdminActionRepository actions;

    private Place hehuan() {
        return places.findByName("合歡山主峰").get(0);
    }

    @Test
    void listShowsEveryPlaceAndTheMenu() throws Exception {
        mockMvc.perform(get("/admin/places"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("合歡山主峰")))
                .andExpect(content().string(containsString("杉原灣浮潛")))
                .andExpect(content().string(containsString("行程安全紀錄")))
                .andExpect(content().string(containsString("找到 <span>39</span> 個")));
    }

    @Test
    void searchAndFiltersNarrowTheList() throws Exception {
        mockMvc.perform(get("/admin/places").param("q", "秀林"))
                .andExpect(content().string(containsString("太魯閣峽谷")))
                .andExpect(content().string(not(containsString("合歡山主峰"))));
        mockMvc.perform(get("/admin/places").param("sport", "WATER").param("q", "屏東"))
                .andExpect(content().string(containsString("找到 <span>2</span> 個")));
    }

    @Test
    void hiddenPlaceLeavesTheAppButStaysInTheAdmin() throws Exception {
        long id = hehuan().getId();
        mockMvc.perform(post("/admin/places/" + id + "/status").with(csrf()).param("to", "HIDDEN").param("q", "合歡"))
                .andExpect(redirectedUrl("/admin/places?q=%E5%90%88%E6%AD%A1"));

        assertEquals(PlaceStatus.HIDDEN, places.findById(id).orElseThrow().getStatus());
        mockMvc.perform(get("/api/places")).andExpect(jsonPath("$", hasSize(38)));
        mockMvc.perform(get("/api/places").param("q", "合歡")).andExpect(jsonPath("$", hasSize(0)));
        // 舊行程還查得到詳情 / Old trips can still read the details
        mockMvc.perform(get("/api/places/" + id)).andExpect(jsonPath("$.status", is("HIDDEN")));
        mockMvc.perform(get("/admin/places").param("status", "HIDDEN"))
                .andExpect(content().string(containsString("合歡山主峰")))
                .andExpect(content().string(containsString("重新上架")));
        assertEquals("下架", actions.findTop10ByOrderByCreatedAtDescIdDesc().get(0).getActionName());

        mockMvc.perform(post("/admin/places/" + id + "/status").with(csrf()).param("to", "LISTED"));
        mockMvc.perform(get("/api/places")).andExpect(jsonPath("$", hasSize(39)));
    }

    @Test
    void addPendingPlaceThenApproveIt() throws Exception {
        mockMvc.perform(post("/admin/places").with(csrf())
                        .param("name", "外木山海泳區").param("county", "基隆市").param("township", "中山區")
                        .param("sportType", "WATER").param("status", "PENDING")
                        .param("latitude", "25.16").param("longitude", "121.71"))
                .andExpect(redirectedUrl("/admin/places"));
        Place added = places.findByName("外木山海泳區").get(0);
        assertEquals(PlaceStatus.PENDING, added.getStatus());
        assertNull(added.getElevationM());
        mockMvc.perform(get("/api/places")).andExpect(jsonPath("$", hasSize(39)));

        mockMvc.perform(post("/admin/places/" + added.getId() + "/status").with(csrf()).param("to", "LISTED"));
        mockMvc.perform(get("/api/places")).andExpect(jsonPath("$", hasSize(40)));
        assertEquals("審核通過並上架", actions.findTop10ByOrderByCreatedAtDescIdDesc().get(0).getActionName());
    }

    @Test
    void wrongInputIsShownWithErrors() throws Exception {
        mockMvc.perform(post("/admin/places").with(csrf())
                        .param("name", "合歡山主峰").param("county", "").param("sportType", "SKI")
                        .param("status", "LISTED").param("latitude", "30").param("longitude", "abc")
                        .param("elevationM", "-5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("已經有同名的地點")))
                .andExpect(content().string(containsString("請選縣市")))
                .andExpect(content().string(containsString("請選運動類型")))
                .andExpect(content().string(containsString("緯度要在台灣本島範圍")))
                .andExpect(content().string(containsString("請填經度數字")))
                .andExpect(content().string(containsString("海拔要是")));
        mockMvc.perform(get("/api/places")).andExpect(jsonPath("$", hasSize(39)));
    }

    @Test
    void editChangesDetailsButKeepsTheName() throws Exception {
        long id = hehuan().getId();
        mockMvc.perform(get("/admin/places/" + id + "/edit"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"3417\"")));
        mockMvc.perform(post("/admin/places/" + id).with(csrf())
                        .param("name", "改名測試").param("county", "南投縣").param("township", "仁愛鄉")
                        .param("sportType", "HIKE").param("status", "LISTED")
                        .param("latitude", "24.14").param("longitude", "121.27")
                        .param("elevationM", "3417").param("distanceKm", "2.5").param("climbM", "312")
                        .param("difficulty", "中級"))
                .andExpect(redirectedUrl("/admin/places"));
        mockMvc.perform(get("/api/places/" + id))
                .andExpect(jsonPath("$.name", is("合歡山主峰")))
                .andExpect(jsonPath("$.distanceKm", is(2.5)))
                .andExpect(jsonPath("$.difficulty", is("中級")));
    }

    @Test
    void unknownPlaceIs404() throws Exception {
        mockMvc.perform(get("/admin/places/9999/edit")).andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/places/9999/status").with(csrf()).param("to", "HIDDEN")).andExpect(status().isNotFound());
    }

    @Test
    void overviewCountsPlacesBySql() throws Exception {
        mockMvc.perform(post("/admin/places/" + hehuan().getId() + "/status").with(csrf()).param("to", "HIDDEN"));
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("上架中</p><p class=\"value\">38")))
                .andExpect(content().string(containsString("已下架</p><p class=\"value\">1")))
                .andExpect(content().string(containsString("地點管理")))
                .andExpect(content().string(containsString("合歡山主峰")));
    }
}

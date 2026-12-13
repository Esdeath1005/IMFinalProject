package com.sportmap.footprint;

import com.sportmap.common.CurrentUser;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.checkin.CheckInRequest;
import com.sportmap.checkin.CheckInService;
import com.sportmap.place.PlaceRepository;

/**
 * 日誌 API 的測試（記憶體資料庫）/ Journal API tests (in-memory database).
 */
@SpringBootTest
@AutoConfigureMockMvc
class JournalApiTest {

    @Autowired
    private org.springframework.web.context.WebApplicationContext context;
    // 打卡、日誌 API 要登入（第 1 份），以示範帳號（使用者 1）登入 / These APIs need a login (share 1); sign in as demo user 1
    private MockMvc mockMvc;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private CheckInRepository checkInRepository;

    @Autowired
    private JournalRepository journalRepository;

    @Autowired
    private PlaceRepository placeRepository;

    private long checkInId;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = com.sportmap.DemoSignIn.mockMvc(context);
        journalRepository.deleteAll();
        checkInRepository.deleteAll();
        long hehuan = placeRepository.findAll().stream()
                .filter(p -> p.getName().equals("合歡山主峰")).findFirst().orElseThrow().getId();
        checkInId = checkInService.create(CurrentUser.id(), new CheckInRequest(hehuan,
                CheckInMethod.PHOTO, 24.1405, 121.2703, null, LocalDateTime.of(2026, 1, 18, 6, 42))).getId();
    }

    @Test
    void newCheckInHasEmptyJournalWithCheckInInfo() throws Exception {
        mockMvc.perform(get("/api/checkins/{id}/journal", checkInId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placeName", is("合歡山主峰")))
                .andExpect(jsonPath("$.county", is("南投縣")))
                .andExpect(jsonPath("$.method", is("PHOTO")))
                .andExpect(jsonPath("$.checkedInAt", is("2026-01-18T06:42:00")))
                .andExpect(jsonPath("$.title", nullValue()))
                .andExpect(jsonPath("$.weather", nullValue()));
    }

    @Test
    void savedJournalIsReadBackAndShownOnTimeline() throws Exception {
        save("""
                {"title": "  雪季登頂  ", "note": "第一次遇到下雪！", "weather": "雪", "mood": "超開心", "difficulty": ""}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("雪季登頂")))
                .andExpect(jsonPath("$.difficulty", nullValue()));
        mockMvc.perform(get("/api/checkins/{id}/journal", checkInId))
                .andExpect(jsonPath("$.note", is("第一次遇到下雪！")))
                .andExpect(jsonPath("$.mood", is("超開心")));
        mockMvc.perform(get("/api/checkins"))
                .andExpect(jsonPath("$[0].journalTitle", is("雪季登頂")));
    }

    @Test
    void savingAgainUpdatesTheSameJournal() throws Exception {
        save("""
                {"title": "第一版"}
                """).andExpect(status().isOk());
        save("""
                {"title": "第二版", "note": "改過了"}
                """).andExpect(jsonPath("$.title", is("第二版")));
        org.junit.jupiter.api.Assertions.assertEquals(1, journalRepository.count());
    }

    @Test
    void missingCheckInAndTooLongTextAreRefused() throws Exception {
        mockMvc.perform(get("/api/checkins/{id}/journal", 99999)).andExpect(status().isNotFound());
        save("""
                {"title": "%s"}
                """.formatted("長".repeat(101))).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/checkins")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].journalTitle", nullValue()));
    }

    private ResultActions save(String json) throws Exception {
        return mockMvc.perform(put("/api/checkins/{id}/journal", checkInId)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}

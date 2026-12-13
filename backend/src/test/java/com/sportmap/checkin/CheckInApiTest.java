package com.sportmap.checkin;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.sportmap.place.PlaceRepository;

/**
 * 打卡 API 與防作弊規則的測試（記憶體資料庫，不用裝 MySQL）。
 * Tests for the check-in API and anti-cheat rules (in-memory database, no MySQL needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CheckInApiTest {

    @Autowired
    private org.springframework.web.context.WebApplicationContext context;
    // 打卡、日誌 API 要登入（第 1 份），以示範帳號（使用者 1）登入 / These APIs need a login (share 1); sign in as demo user 1
    private MockMvc mockMvc;

    @Autowired
    private CheckInRepository checkInRepository;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private com.sportmap.footprint.JournalRepository journalRepository;

    @Autowired
    private PlaceRepository placeRepository;

    private long hehuan;    // 合歡山主峰 24.14, 121.27
    private long qixing;    // 七星山 25.17, 121.55

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = com.sportmap.DemoSignIn.mockMvc(context);
        // 每個測試從沒有打卡開始 / Every test starts with no check-ins
        journalRepository.deleteAll();   // 日誌指向打卡，要先刪 / Journals point at check-ins, so delete them first
        checkInRepository.deleteAll();
        hehuan = placeId("合歡山主峰");
        qixing = placeId("七星山");
    }

    @Test
    void gpsNearPlaceIsVerified() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "GPS", "latitude": 24.1403, "longitude": 121.2702, "accuracyM": 8}
                """.formatted(hehuan))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.placeName", is("合歡山主峰")))
                .andExpect(jsonPath("$.sportType", is("HIKE")))
                .andExpect(jsonPath("$.verified", is(true)))
                .andExpect(jsonPath("$.distanceM", lessThanOrEqualTo(200)))
                .andExpect(jsonPath("$.visitNumber", is(1)));
    }

    @Test
    void gpsTooFarIsRejectedAndNotSaved() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "GPS", "latitude": 24.15, "longitude": 121.27, "accuracyM": 8}
                """.formatted(hehuan))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.reason", containsString("200 公尺內")))
                .andExpect(jsonPath("$.distanceM", greaterThan(200)));
        mockMvc.perform(get("/api/checkins")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void gpsWithPoorAccuracyIsRejected() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "GPS", "latitude": 24.1403, "longitude": 121.2702, "accuracyM": 150}
                """.formatted(hehuan))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.reason", containsString("精準度")));
    }

    @Test
    void impossibleSpeedIsRejected() throws Exception {
        // 先在合歡山打卡，馬上又在 130 公里外的七星山打卡 / Hehuan, then Qixing 130 km away right after
        checkIn("""
                {"placeId": %d, "method": "GPS", "latitude": 24.1403, "longitude": 121.2702, "accuracyM": 8}
                """.formatted(hehuan)).andExpect(status().isCreated());
        checkIn("""
                {"placeId": %d, "method": "GPS", "latitude": 25.1702, "longitude": 121.5501, "accuracyM": 8}
                """.formatted(qixing))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.reason", containsString("移動速度")));
    }

    @Test
    void photoUsesExifTimeAndIsVerified() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "PHOTO", "latitude": 24.1405, "longitude": 121.2703, "takenAt": "2026-01-18T06:42:00"}
                """.formatted(hehuan))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verified", is(true)))
                .andExpect(jsonPath("$.method", is("PHOTO")))
                .andExpect(jsonPath("$.checkedInAt", is("2026-01-18T06:42:00")));
    }

    @Test
    void photoFromTheFutureIsRejected() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "PHOTO", "latitude": 24.1405, "longitude": 121.2703, "takenAt": "2099-01-01T00:00:00"}
                """.formatted(hehuan))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void samePhotoCanOnlyBeUsedOnce() throws Exception {
        String photo = """
                {"placeId": %d, "method": "PHOTO", "latitude": 24.1405, "longitude": 121.2703, "takenAt": "2026-01-18T06:42:00"}
                """.formatted(hehuan);
        checkIn(photo).andExpect(status().isCreated());
        checkIn(photo)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.reason", containsString("已經打過卡")));
        // 稍微改座標也不行 / Nudging the position does not help
        checkIn(photo.replace("24.1405", "24.1406")).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/checkins")).andExpect(jsonPath("$", hasSize(1)));
        // 另一天拍的照片可以 / A photo from another day is fine
        checkIn(photo.replace("2026-01-18", "2026-01-19")).andExpect(status().isCreated());
    }

    @Test
    void photoUsedBySomeoneElseIsRejected() {
        java.time.LocalDateTime time = java.time.LocalDateTime.of(2026, 1, 18, 6, 42);
        CheckInRequest photo = new CheckInRequest(hehuan, CheckInMethod.PHOTO, 24.1405, 121.2703, null, time);
        checkInService.create(1, photo);
        org.junit.jupiter.api.Assertions.assertThrows(CheckInRejectedException.class,
                () -> checkInService.create(2, photo));
        // 同一秒、不同位置的另一張照片可以 / A different photo taken in the same second is fine
        checkInService.create(2, new CheckInRequest(hehuan, CheckInMethod.PHOTO, 24.1406, 121.2702, null, time));
    }

    @Test
    void manualIsSavedAsBackfill() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "MANUAL"}
                """.formatted(hehuan))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verified", is(false)))
                .andExpect(jsonPath("$.distanceM", nullValue()));
    }

    @Test
    void visitsAreCountedAndPlaceIsLitOnce() throws Exception {
        String body = """
                {"placeId": %d, "method": "MANUAL"}
                """.formatted(hehuan);
        checkIn(body).andExpect(jsonPath("$.visitNumber", is(1)));
        checkIn(body).andExpect(jsonPath("$.visitNumber", is(2)));
        mockMvc.perform(get("/api/checkins/lit-places"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0]", is((int) hehuan)));
    }

    @Test
    void listCanBeFilteredByYear() throws Exception {
        checkIn("""
                {"placeId": %d, "method": "MANUAL", "takenAt": "2025-05-01T10:00:00"}
                """.formatted(hehuan)).andExpect(status().isCreated());
        checkIn("""
                {"placeId": %d, "method": "MANUAL", "takenAt": "2026-03-01T10:00:00"}
                """.formatted(qixing)).andExpect(status().isCreated());
        mockMvc.perform(get("/api/checkins").param("year", "2025"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].placeName", is("合歡山主峰")));
        // 不指定年份：全部，新的在前 / No year: all of them, newest first
        mockMvc.perform(get("/api/checkins"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].placeName", is("七星山")));
    }

    @Test
    void badRequestsAreRefused() throws Exception {
        checkIn("""
                {"method": "GPS"}
                """).andExpect(status().isBadRequest());
        checkIn("""
                {"placeId": 99999, "method": "MANUAL"}
                """).andExpect(status().isNotFound());
    }

    @Test
    void haversineMatchesAKnownDistance() {
        // 台北 101 到台北車站直線約 5 公里 / Taipei 101 to Taipei Main Station is about 5 km in a straight line
        double d = CheckInService.distanceMeters(25.0340, 121.5645, 25.0478, 121.5170);
        org.junit.jupiter.api.Assertions.assertEquals(5000, d, 300);
    }

    // ===== 小工具 / Helpers =====

    private ResultActions checkIn(String json) throws Exception {
        return mockMvc.perform(post("/api/checkins").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long placeId(String name) {
        return placeRepository.findAll().stream()
                .filter(p -> p.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }
}

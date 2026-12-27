package com.sportmap;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.admin.AdminActionRepository;
import com.sportmap.admin.CheckInReview;
import com.sportmap.admin.CheckInReviewRepository;
import com.sportmap.admin.ReviewStatus;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 打卡審核：可疑打卡會被標記，通過、駁回（改補登）、復原都正確，並記進操作紀錄；地點列表顯示累積打卡。
 * Check-in review: suspicious check-ins are flagged; approve, reject (backfill) and undo work and are logged; the
 * place list shows total check-ins. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminCheckInsTest {

    private static final long USER = 1L;

    @Autowired private MockMvc mockMvc;
    @Autowired private PlaceRepository places;
    @Autowired private CheckInRepository checkIns;
    @Autowired private CheckInReviewRepository reviews;
    @Autowired private AdminActionRepository actions;

    private Place place(String name) {
        return places.findByName(name).get(0);
    }

    // 在地點座標上存一筆 GPS 打卡 / Save a GPS check-in at the place's position
    private CheckIn gps(Place p, double accuracy, int distance, LocalDateTime at) {
        return checkIns.save(new CheckIn(USER, p, CheckInMethod.GPS, true, p.getLatitude(), p.getLongitude(),
                accuracy, distance, 1, at, at));
    }

    private CheckInReview reviewOf(CheckIn c) {
        return reviews.findAll().stream().filter(r -> r.getCheckInId() == c.getId()).findFirst().orElseThrow();
    }

    // 其他測試留下的可疑打卡也會被掃到，所以只比增加了幾筆
    // Check-ins left by other tests are scanned too, so the tests only compare how many were added
    private long alreadyPending() throws Exception {
        mockMvc.perform(get("/admin/checkins")).andExpect(status().isOk());
        return reviews.count();
    }

    @Test
    void edgeCasesAreFlaggedAndNormalOnesAreNot() throws Exception {
        long before = alreadyPending();
        LocalDateTime t = LocalDateTime.of(2026, 12, 1, 8, 0);
        CheckIn normal = gps(place("七星山"), 10, 20, t);
        CheckIn blurry = gps(place("七星山"), 80, 20, t.plusDays(1));
        CheckIn far = gps(place("七星山"), 10, 180, t.plusDays(2));
        // 30 分鐘從七星山到合歡山（約 170 km）/ 30 minutes from 七星山 to 合歡山 (about 170 km)
        CheckIn fast = gps(place("合歡山主峰"), 10, 20, t.plusDays(2).plusMinutes(30));

        mockMvc.perform(get("/admin/checkins"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("定位精準度低")))
                .andExpect(content().string(containsString("距離接近門檻")))
                .andExpect(content().string(containsString("移動速度異常")))
                .andExpect(content().string(containsString(">" + (before + 3) + "</span> 筆待審核")));

        List<Long> flagged = reviews.findFlaggedCheckInIds();
        assertFalse(flagged.contains(normal.getId()));
        assertTrue(flagged.containsAll(List.of(blurry.getId(), far.getId(), fast.getId())));

        // 再打開一次不會重複標記 / Opening the page again flags nothing twice
        mockMvc.perform(get("/admin/checkins")).andExpect(status().isOk());
        assertEquals(before + 3, reviews.count());
    }

    @Test
    void rejectMakesABackfillAndUndoRestoresIt() throws Exception {
        long pending = alreadyPending();
        CheckIn c = gps(place("七星山"), 90, 20, LocalDateTime.of(2026, 12, 3, 9, 0));
        mockMvc.perform(get("/admin/checkins"));
        long id = reviewOf(c).getId();
        long before = actions.count();

        mockMvc.perform(post("/admin/checkins/" + id + "/decision").param("to", "REJECTED"))
                .andExpect(redirectedUrl("/admin/checkins"));
        assertFalse(checkIns.findById(c.getId()).orElseThrow().isVerified());
        assertEquals(ReviewStatus.REJECTED, reviews.findById(id).orElseThrow().getStatus());
        mockMvc.perform(get("/admin/checkins"))
                .andExpect(content().string(containsString("已駁回，改為補登")))
                .andExpect(content().string(containsString(">" + pending + "</span> 筆待審核")));

        mockMvc.perform(post("/admin/checkins/" + id + "/decision").param("to", "PENDING"));
        assertTrue(checkIns.findById(c.getId()).orElseThrow().isVerified());
        assertEquals(ReviewStatus.PENDING, reviews.findById(id).orElseThrow().getStatus());

        mockMvc.perform(post("/admin/checkins/" + id + "/decision").param("to", "APPROVED"));
        assertTrue(checkIns.findById(c.getId()).orElseThrow().isVerified());
        assertEquals(before + 3, actions.count());

        // 數據總覽的操作紀錄連到打卡審核 / The overview's action log links to the review page
        mockMvc.perform(get("/admin"))
                .andExpect(content().string(containsString("通過打卡")))
                .andExpect(content().string(containsString("href=\"/admin/checkins\"")));
    }

    @Test
    void photoUploadedLateAndManualCheckIns() throws Exception {
        Place p = place("墾丁南灣");
        LocalDateTime taken = LocalDateTime.of(2026, 11, 20, 10, 0);
        CheckIn photo = checkIns.save(new CheckIn(USER, p, CheckInMethod.PHOTO, true, p.getLatitude(), p.getLongitude(),
                null, 30, 1, taken, taken.plusDays(4)));
        // 補登沒有定位，本來就不列入排行榜，不審核 / Backfills have no position and never rank, so no review
        CheckIn manual = checkIns.save(new CheckIn(USER, p, CheckInMethod.MANUAL, false, null, null, null, null, 2,
                taken, taken));
        mockMvc.perform(get("/admin/checkins")).andExpect(content().string(containsString("照片拍攝時間比上傳早 4 天")));
        assertTrue(reviews.findFlaggedCheckInIds().contains(photo.getId()));
        assertFalse(reviews.findFlaggedCheckInIds().contains(manual.getId()));
    }

    @Test
    void unknownDecisionOrReviewIsRefused() throws Exception {
        mockMvc.perform(post("/admin/checkins/999999/decision").param("to", "APPROVED")).andExpect(status().isNotFound());
        CheckIn c = gps(place("七星山"), 90, 20, LocalDateTime.of(2026, 12, 4, 9, 0));
        mockMvc.perform(get("/admin/checkins"));
        mockMvc.perform(post("/admin/checkins/" + reviewOf(c).getId() + "/decision").param("to", "DELETE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void placeListShowsTotalCheckIns() throws Exception {
        Place p = place("砂卡礑步道");
        for (int i = 0; i < 3; i++) gps(p, 10, 20, LocalDateTime.of(2026, 10, 1 + i, 9, 0));
        mockMvc.perform(get("/admin/places").param("q", "砂卡礑"))
                .andExpect(content().string(containsString("<td>3</td>")))
                .andExpect(content().string(not(containsString("打卡功能完成後顯示"))));
    }
}

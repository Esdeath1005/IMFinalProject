package com.sportmap.wish;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sportmap.DemoSignIn;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.checkin.CheckInRequest;
import com.sportmap.checkin.CheckInService;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 願望清單 API 的測試。用自己的記憶體資料庫，不受其他測試清資料影響。
 * Wish list API tests, on their own in-memory database so other tests' clean-ups do not matter.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:wishes;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
class WishApiTest {

    private static final long ME = 1L;
    private static final long SOMEONE_ELSE = 2L;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private WishRepository wishRepository;

    @Autowired
    private CheckInRepository checkInRepository;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private WishDeletion wishDeletion;

    private MockMvc mockMvc;
    private Place hehuan;
    private Place qixing;
    private LocalDateTime now;
    private int thisYear;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = DemoSignIn.mockMvc(context);
        wishRepository.deleteAll();
        checkInRepository.deleteAll();
        hehuan = place("合歡山主峰");
        qixing = place("七星山");
        now = LocalDateTime.now(ZoneId.of("Asia/Taipei"));
        thisYear = now.getYear();
    }

    // ---------- 新增、修改、移除 / Add, change, remove ----------

    @Test
    void addedWishIsListedInItsYear() throws Exception {
        add(hehuan, thisYear + 1, 1, "  想看日出  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.placeName", is("合歡山主峰")))
                .andExpect(jsonPath("$.county", is("南投縣")))
                .andExpect(jsonPath("$.sport", is("HIKE")))
                .andExpect(jsonPath("$.targetMonth", is(1)))
                .andExpect(jsonPath("$.note", is("想看日出")))
                .andExpect(jsonPath("$.fulfilledAt", nullValue()))
                .andExpect(jsonPath("$.verified", nullValue()))
                .andExpect(jsonPath("$.overdue", is(false)));
        list(thisYear + 1).andExpect(jsonPath("$.total", is(1))).andExpect(jsonPath("$.ratePercent", is(0)));
        list(thisYear).andExpect(jsonPath("$.total", is(0))).andExpect(jsonPath("$.wishes", hasSize(0)));
    }

    @Test
    void yearDefaultsToThisYearAndMonthlessWishesComeLast() throws Exception {
        add(hehuan, thisYear, null, null).andExpect(status().isCreated());
        add(qixing, thisYear, 12, null).andExpect(status().isCreated());
        mockMvc.perform(get("/api/wishes")).andExpect(status().isOk())
                .andExpect(jsonPath("$.year", is(thisYear)))
                .andExpect(jsonPath("$.wishes[*].placeName", contains("七星山", "合歡山主峰")));
    }

    @Test
    void samePlaceTwiceInOneYearConflicts() throws Exception {
        add(hehuan, thisYear + 1, 1, null).andExpect(status().isCreated());
        add(hehuan, thisYear + 1, 5, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("WISH_EXISTS")))
                .andExpect(jsonPath("$.message", containsString("合歡山主峰")));
        // 不同年可以 / Another year is fine
        add(hehuan, thisYear + 2, 1, null).andExpect(status().isCreated());
    }

    @Test
    void badInputIsRefused() throws Exception {
        add(hehuan, thisYear + 1, 13, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")));
        add(hehuan, thisYear - 1, 6, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("WISH_IN_PAST")));
        add(hehuan, thisYear + 1, 1, "長".repeat(201)).andExpect(status().isBadRequest());
        send(post("/api/wishes"), "{\"targetYear\": %d}".formatted(thisYear + 1)).andExpect(status().isBadRequest());
        send(post("/api/wishes"), "{\"placeId\": 99999, \"targetYear\": %d}".formatted(thisYear + 1))
                .andExpect(status().isNotFound());
        assertEquals(0, wishRepository.count());
    }

    @Test
    void overdueWishCanMoveToNextYear() throws Exception {
        long id = wish(ME, hehuan, thisYear - 1, 8, now.minusYears(1)).getId();
        list(thisYear - 1).andExpect(jsonPath("$.wishes[0].overdue", is(true)));

        // 過期的願望可以只改備註 / An overdue wish can still change its note alone
        change(id, thisYear - 1, 8, "下次一定").andExpect(status().isOk()).andExpect(jsonPath("$.overdue", is(true)));

        change(id, thisYear + 1, 8, "下次一定").andExpect(status().isOk())
                .andExpect(jsonPath("$.targetYear", is(thisYear + 1)))
                .andExpect(jsonPath("$.overdue", is(false)));
        list(thisYear - 1).andExpect(jsonPath("$.total", is(0)));
    }

    @Test
    void movingOntoAnotherWishConflicts() throws Exception {
        long id = wish(ME, hehuan, thisYear, 12, now).getId();
        wish(ME, hehuan, thisYear + 1, 3, now);
        change(id, thisYear + 1, 12, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("WISH_EXISTS")));
        list(thisYear).andExpect(jsonPath("$.total", is(1)));
    }

    @Test
    void removedWishIsGone() throws Exception {
        long id = wish(ME, hehuan, thisYear, null, now).getId();
        mockMvc.perform(delete("/api/wishes/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/wishes/{id}", id)).andExpect(status().isNotFound());
        assertEquals(0, wishRepository.count());
    }

    // ---------- 自動實現 / Coming true ----------

    @Test
    void checkingInFulfillsTheWish() throws Exception {
        add(hehuan, thisYear, null, null).andExpect(status().isCreated());
        add(qixing, thisYear, null, null).andExpect(status().isCreated());
        // 真的走一次打卡規則 / Go through the real check-in rules
        CheckIn c = checkInService.create(ME, new CheckInRequest(hehuan.getId(), CheckInMethod.GPS,
                hehuan.getLatitude(), hehuan.getLongitude(), 5.0, null));

        list(thisYear)
                .andExpect(jsonPath("$.total", is(2)))
                .andExpect(jsonPath("$.fulfilled", is(1)))
                .andExpect(jsonPath("$.ratePercent", is(50)))
                .andExpect(jsonPath("$.wishes[0].placeName", is("合歡山主峰")))
                .andExpect(jsonPath("$.wishes[0].verified", is(true)))
                .andExpect(jsonPath("$.wishes[0].method", is("GPS")))
                .andExpect(jsonPath("$.wishes[0].fulfilledCheckInId", is(c.getId().intValue())))
                .andExpect(jsonPath("$.wishes[1].fulfilledAt", nullValue()));
        assertTrue(wishRepository.findByUserIdAndPlace_IdAndTargetYear(ME, hehuan.getId(), thisYear)
                .orElseThrow().isFulfilled(), "要存進資料庫 / Must be saved");
    }

    @Test
    void backfillFulfillsButIsNotVerified() throws Exception {
        wish(ME, hehuan, thisYear, null, now.minusDays(10));
        checkIn(ME, hehuan, CheckInMethod.MANUAL, now.minusDays(3), now);
        list(thisYear).andExpect(jsonPath("$.fulfilled", is(1)))
                .andExpect(jsonPath("$.wishes[0].verified", is(false)))
                .andExpect(jsonPath("$.wishes[0].method", is("MANUAL")));
    }

    @Test
    void sameDayBackfillCountsEvenThoughItIsStoredAsNoon() throws Exception {
        // 下午 3 點許願、當天去了、隔天才補登（存成當天中午）/ Wished at 15:00, went that day, backfilled the next day (stored as noon)
        LocalDateTime wished = now.minusDays(5).toLocalDate().atTime(15, 0);
        wish(ME, hehuan, thisYear, null, wished);
        checkIn(ME, hehuan, CheckInMethod.MANUAL, wished.toLocalDate().atTime(12, 0), wished.plusDays(1));
        list(thisYear).andExpect(jsonPath("$.fulfilled", is(1)));
    }

    @Test
    void visitsBeforeTheWishDoNotCount() throws Exception {
        wish(ME, hehuan, thisYear, null, now.minusDays(1));
        // 許願前就打過的卡 / Checked in before the wish
        checkIn(ME, hehuan, CheckInMethod.GPS, now.minusDays(30), now.minusDays(30));
        // 許願後才補登以前的造訪、上傳以前的照片 / An older visit backfilled, and an old photo uploaded, after the wish
        checkIn(ME, hehuan, CheckInMethod.MANUAL, now.minusDays(20), now);
        checkIn(ME, hehuan, CheckInMethod.PHOTO, now.minusDays(20), now);
        // 別人的打卡、別的地點 / Someone else's check-in, and another place
        checkIn(SOMEONE_ELSE, hehuan, CheckInMethod.GPS, now, now);
        checkIn(ME, qixing, CheckInMethod.GPS, now, now);
        list(thisYear).andExpect(jsonPath("$.total", is(1))).andExpect(jsonPath("$.fulfilled", is(0)));
    }

    @Test
    void theFirstVisitWinsAndStays() throws Exception {
        wish(ME, hehuan, thisYear, null, now.minusDays(10));
        CheckIn first = checkIn(ME, hehuan, CheckInMethod.GPS, now.minusDays(5), now.minusDays(5));
        checkIn(ME, hehuan, CheckInMethod.GPS, now.minusDays(1), now.minusDays(1));
        list(thisYear).andExpect(jsonPath("$.wishes[0].fulfilledCheckInId", is(first.getId().intValue())));
    }

    @Test
    void deletingTheCheckInReopensTheWish() throws Exception {
        wish(ME, hehuan, thisYear, null, now.minusDays(10));
        CheckIn c = checkIn(ME, hehuan, CheckInMethod.GPS, now, now);
        list(thisYear).andExpect(jsonPath("$.fulfilled", is(1)));
        checkInRepository.delete(c);
        list(thisYear).andExpect(jsonPath("$.fulfilled", is(0)))
                .andExpect(jsonPath("$.wishes[0].fulfilledAt", nullValue()));
    }

    @Test
    void fulfilledWishKeepsItsTimeButItsNoteCanChange() throws Exception {
        long id = wish(ME, hehuan, thisYear, null, now.minusDays(10)).getId();
        checkIn(ME, hehuan, CheckInMethod.GPS, now, now);
        change(id, thisYear + 1, null, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("WISH_FULFILLED")));
        change(id, thisYear, null, "去過了").andExpect(status().isOk()).andExpect(jsonPath("$.note", is("去過了")));
    }

    // ---------- 達成率與隱私 / Rate and privacy ----------

    @Test
    void ratesAreRoundedAndComparedWithLastYear() throws Exception {
        // 去年 3 個實現 2 個 = 67% / Last year: 2 of 3 = 67%
        LocalDateTime lastYear = now.minusYears(1);
        for (String name : new String[] {"合歡山主峰", "七星山", "玉山主峰"}) {
            wish(ME, place(name), thisYear - 1, null, lastYear);
        }
        checkIn(ME, hehuan, CheckInMethod.GPS, lastYear.plusHours(1), lastYear.plusHours(1));
        checkIn(ME, qixing, CheckInMethod.GPS, lastYear.plusHours(2), lastYear.plusHours(2));

        list(thisYear - 1).andExpect(jsonPath("$.ratePercent", is(67)))
                .andExpect(jsonPath("$.lastYearRatePercent", nullValue()));
        list(thisYear).andExpect(jsonPath("$.ratePercent", is(0)))
                .andExpect(jsonPath("$.lastYearRatePercent", is(67)));
    }

    @Test
    void otherPeoplesWishesAreInvisible() throws Exception {
        long id = wish(SOMEONE_ELSE, hehuan, thisYear, null, now).getId();
        list(thisYear).andExpect(jsonPath("$.total", is(0)));
        change(id, thisYear + 1, 1, "改別人的").andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/wishes/{id}", id)).andExpect(status().isNotFound());
        assertEquals(1, wishRepository.count());
    }

    @Test
    void signInIsRequired() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBeansOfType(jakarta.servlet.Filter.class).values()
                        .toArray(new jakarta.servlet.Filter[0])).build();
        anonymous.perform(get("/api/wishes")).andExpect(status().isUnauthorized());
    }

    @Test
    void deletingTheAccountDeletesOnlyItsWishes() {
        wish(ME, hehuan, thisYear, null, now);
        wish(SOMEONE_ELSE, hehuan, thisYear, null, now);
        wishDeletion.onAccountDeleted(ME);
        assertEquals(1, wishRepository.count());
        assertEquals(1, wishRepository.findByUserId(SOMEONE_ELSE).size());
    }

    // 直接給日期，不受今天是幾月影響 / Fixed dates, so the current month does not matter
    @Test
    void overdueFollowsTheMonthOrElseTheYear() {
        LocalDate december = LocalDate.of(2026, 12, 27);
        assertTrue(new Wish(ME, hehuan, 2026, 7, null, now).isOverdue(december));
        assertFalse(new Wish(ME, hehuan, 2026, 12, null, now).isOverdue(december), "這個月還沒過 / This month is not over");
        assertFalse(new Wish(ME, hehuan, 2026, null, null, now).isOverdue(december), "今年還沒過 / This year is not over");
        assertTrue(new Wish(ME, hehuan, 2025, null, null, now).isOverdue(december));
        assertFalse(new Wish(ME, hehuan, 2027, 1, null, now).isOverdue(december));
    }

    // ---------- 小工具 / Helpers ----------

    private Place place(String name) {
        return placeRepository.findByName(name).get(0);
    }

    private Wish wish(long userId, Place place, int year, Integer month, LocalDateTime createdAt) {
        return wishRepository.save(new Wish(userId, place, year, month, null, createdAt));
    }

    private CheckIn checkIn(long userId, Place place, CheckInMethod method, LocalDateTime visited, LocalDateTime sent) {
        return checkInRepository.save(new CheckIn(userId, place, method, method != CheckInMethod.MANUAL,
                null, null, null, null, 1, visited, sent));
    }

    private ResultActions list(int year) throws Exception {
        return mockMvc.perform(get("/api/wishes").param("year", String.valueOf(year))).andExpect(status().isOk());
    }

    private ResultActions add(Place place, int year, Integer month, String note) throws Exception {
        return send(post("/api/wishes"), "{\"placeId\": %d, \"targetYear\": %d, \"targetMonth\": %s, \"note\": %s}"
                .formatted(place.getId(), year, month, note == null ? null : "\"" + note + "\""));
    }

    private ResultActions change(long id, int year, Integer month, String note) throws Exception {
        return send(put("/api/wishes/{id}", id), "{\"targetYear\": %d, \"targetMonth\": %s, \"note\": %s}"
                .formatted(year, month, note == null ? null : "\"" + note + "\""));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String json) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}

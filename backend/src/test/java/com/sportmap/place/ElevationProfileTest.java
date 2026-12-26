package com.sportmap.place;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 爬升剖面圖的 API 與資料檔測試 / Tests for the elevation profile API and its data file.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ElevationProfileTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PlaceRepository places;
    @Autowired
    private ProfilePointRepository points;
    @Autowired
    private ProfileSeeder seeder;

    // 測試用的路線，不是資料檔的內容 / A route for the tests, not the data file's content
    private static final Map<String, List<ProfileSeeder.Line>> ROUTE = Map.of("玉山主峰", List.of(
            new ProfileSeeder.Line(0, 2600, "登山口", "測試來源"), new ProfileSeeder.Line(8.5, 3402, "排雲山莊", "測試來源"),
            new ProfileSeeder.Line(10.9, 3952, "山頂", "測試來源")));

    // 每個測試結束後換回資料檔的內容 / Back to the data file's content after each test
    @AfterEach
    void restore() throws Exception {
        seeder.run();
    }

    @Test
    void routeWithPointsShowsGradesAndSource() throws Exception {
        seeder.load(ROUTE);
        // 不用登入 / No sign-in needed
        mockMvc.perform(get("/api/places/2/elevation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points", hasSize(3)))
                .andExpect(jsonPath("$.points[1].name", is("排雲山莊")))
                .andExpect(jsonPath("$.points[1].elevationM", is(3402)))
                .andExpect(jsonPath("$.distanceKm", is(10.9)))
                .andExpect(jsonPath("$.climbM", is(1352)))
                .andExpect(jsonPath("$.averageGradePercent", is(12)))
                .andExpect(jsonPath("$.steepest.fromKm", is(8.5)))
                .andExpect(jsonPath("$.steepest.gradePercent", is(23)))
                .andExpect(jsonPath("$.source", is("測試來源")));
    }

    @Test
    void placesWithoutRouteDataReturnNoPoints() throws Exception {
        mockMvc.perform(get("/api/places/1/elevation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points", hasSize(0)))
                .andExpect(jsonPath("$.source", nullValue()))
                .andExpect(jsonPath("$.steepest", nullValue()));
        mockMvc.perform(get("/api/places/99999/elevation")).andExpect(status().isNotFound());
    }

    // 下坡不算爬升，也不會被當成最陡 / Descents add no climb and are never the steepest section
    @Test
    void descentsAreNotClimb() {
        ElevationView v = ElevationView.of(1L, List.of(
                new ProfilePoint(1L, 0, 0, 1000, null, "test"), new ProfilePoint(1L, 1, 1, 1200, null, "test"),
                new ProfilePoint(1L, 2, 2, 1100, null, "test"), new ProfilePoint(1L, 3, 3, 1150, null, "test")));
        assertEquals(250, v.climbM());
        assertEquals(new ElevationView.Section(0, 1, 20), v.steepest());
        assertEquals(5, v.averageGradePercent());
    }

    // 再匯入不會重複；資料庫被改過會換回來；檔案刪掉的路線也會從資料庫消失
    // Loading again adds nothing, changed rows are put back, and a route removed from the file disappears
    @Test
    void theTableFollowsTheRoutes() {
        seeder.load(ROUTE);
        points.deleteAllInBatch(points.findByPlaceIdOrderBySeq(2L).subList(1, 2));
        seeder.load(ROUTE);
        seeder.load(ROUTE);
        assertEquals(3, points.findByPlaceIdOrderBySeq(2L).size());
        seeder.load(Map.of());
        assertEquals(0, points.findByPlaceIdOrderBySeq(2L).size());
    }

    // 手改檔案改錯時只跳過那條路線，後端照樣能開 / A mistake in the hand-edited file skips that route only
    @Test
    void badLinesSkipOnlyTheirRoute() {
        List<String> problems = new ArrayList<>();
        Map<String, List<ProfileSeeder.Line>> routes = ProfileSeeder.parse(List.of("\uFEFF# 記事本加的 BOM / BOM added by Notepad",
                "玉山主峰\t0\t2600\t登山口\t出處", "玉山主峰    8.5    3402    排雲山莊    出處", "玉山主峰\t10.9\t3952\t\t出處",
                "雪山主峰\t0\t2140\t登山口\t出處", "雪山主峰\t十\t3886\t山頂\t出處",
                "七星山\t0\t800\t登山口\t出處", "七星山\t2.4\t1120\t\t出處", ""), problems);
        assertEquals(java.util.Set.of("七星山"), routes.keySet());
        assertEquals(2, routes.get("七星山").size());
        assertEquals(2, problems.size());
        assertTrue(problems.get(0).contains("第 3 行"), problems.get(0));
    }

    // 檔案的每條路線：地點存在、里程遞增、有出處、終點海拔和地點一致
    // Every route in the file: known place, ascending km, a source, and an end that matches the place's elevation
    @Test
    void everyRouteInTheFileIsConsistent() throws Exception {
        List<String> problems = new ArrayList<>();
        Map<String, List<ProfileSeeder.Line>> routes = ProfileSeeder.read(problems);
        assertEquals(List.of(), problems);
        for (Map.Entry<String, List<ProfileSeeder.Line>> route : routes.entrySet()) {
            String name = route.getKey();
            Place place = places.findAll().stream().filter(p -> p.getName().equals(name)).findFirst().orElse(null);
            assertNotNull(place, name);
            assertEquals(SportType.HIKE, place.getSportType(), name);
            List<ProfileSeeder.Line> lines = route.getValue();
            assertTrue(lines.size() >= 3, name);
            for (int i = 0; i < lines.size(); i++) {
                assertFalse(lines.get(i).source().isBlank(), name);
                assertTrue(i == 0 ? lines.get(i).km() == 0 : lines.get(i).km() > lines.get(i - 1).km(), name);
            }
            ProfileSeeder.Line summit = lines.get(lines.size() - 1);
            assertEquals(place.getElevationM(), summit.elevationM(), name);
            assertEquals(place.getDistanceKm(), summit.km(), 0.05, name);
        }
    }
}

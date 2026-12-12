package com.sportmap;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.sportmap.place.BaiyuePeak;
import com.sportmap.place.BaiyuePeakRepository;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 百岳參考資料測試 / Tests for the 100-peaks reference data.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BaiyueTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private BaiyuePeakRepository baiyueRepository;

    @Test
    void allHundredPeaksAreLoaded() throws Exception {
        mockMvc.perform(get("/api/places/baiyue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(100)))
                .andExpect(jsonPath("$[0].name", is("玉山")))
                .andExpect(jsonPath("$[0].heightM", is(3952)))
                .andExpect(jsonPath("$[0].group", is("五嶽-1")))
                .andExpect(jsonPath("$[99].rank", is(100)));
    }

    @Test
    void placeDetailShowsItsBaiyueRank() throws Exception {
        mockMvc.perform(get("/api/places/1")).andExpect(jsonPath("$.baiyueRank", is(37)));
    }

    // 地點的海拔要和百岳列表一致 / A place's elevation must match the 100-peaks list
    @Test
    void baiyuePlacesMatchTheListHeights() {
        int checked = 0;
        for (Place p : placeRepository.findAll()) {
            if (p.getBaiyueRank() != null) {
                BaiyuePeak peak = baiyueRepository.findById(p.getBaiyueRank()).orElse(null);
                assertNotNull(peak, p.getName());
                assertEquals(peak.getHeightM(), p.getElevationM(), p.getName());
                checked++;
            }
        }
        assertEquals(4, checked);
    }
}

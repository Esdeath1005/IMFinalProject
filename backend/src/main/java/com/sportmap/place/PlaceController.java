package com.sportmap.place;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 地點 API（工作包 C 的範例，其他工作包可以照這個寫法做）。
 * Place API. Work package C's example; other packages can follow the same pattern.
 *
 * GET /api/places            全部地點 / all places
 * GET /api/places?sport=HIKE 只看登山 / hiking only
 * GET /api/places?county=南投縣 只看某個縣市 / one county only
 * GET /api/places?q=山       名稱、縣市或鄉鎮含有「山」/ name, county or township contains the text
 *   三個參數可以一起用，例如 ?sport=HIKE&county=南投縣 / The parameters can be combined
 * GET /api/places/{id}       單一地點詳情，找不到回 404 / one place, 404 if not found
 * GET /api/places/{id}/elevation 登山口到山頂的沿途海拔 / elevations from the trailhead to the summit
 * GET /api/places/baiyue     台灣百岳 100 座 / Taiwan's 100 peaks
 * GET /api/places/counties   各縣市地點數 / place count per county
 */
@RestController
@RequestMapping("/api/places")
public class PlaceController {

    private final PlaceRepository placeRepository;
    private final BaiyuePeakRepository baiyueRepository;
    private final ProfilePointRepository profileRepository;

    public PlaceController(PlaceRepository placeRepository, BaiyuePeakRepository baiyueRepository,
                           ProfilePointRepository profileRepository) {
        this.placeRepository = placeRepository;
        this.baiyueRepository = baiyueRepository;
        this.profileRepository = profileRepository;
    }

    @GetMapping
    public List<Place> list(@RequestParam(required = false) SportType sport,
                            @RequestParam(required = false) String county,
                            @RequestParam(required = false) String q) {
        return placeRepository.search(sport, blankToNull(county), blankToNull(q));
    }

    /**
     * 各縣市有幾個地點（依地點數由多到少），給地圖的縣市完成度和管理後台用。
     * Place count per county, most first; used by the map's county progress and the admin pages.
     */
    @GetMapping("/counties")
    public List<CountyCount> counties() {
        return placeRepository.countByCounty();
    }

    /**
     * 台灣百岳 100 座（參考資料，依編號排序）/ Taiwan's 100 peaks (reference data, by rank).
     * 放在 /api/places 底下是因為它屬於地點資料庫 / Lives under /api/places because it is part of the place database.
     */
    @GetMapping("/baiyue")
    public List<BaiyuePeak> baiyue() {
        return baiyueRepository.findAllByOrderByRankAsc();
    }

    // 空白字串當成沒給 / Treat a blank string as not given
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @GetMapping("/{id}")
    public Place get(@PathVariable Long id) {
        return placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個地點 / Place not found"));
    }

    /**
     * 爬升剖面：沒有沿途海拔的地點回傳空的 points，找不到地點回 404。
     * Elevation profile: empty points when the place has no route data, 404 for an unknown place.
     */
    @GetMapping("/{id}/elevation")
    public ElevationView elevation(@PathVariable Long id) {
        return ElevationView.of(get(id).getId(), profileRepository.findByPlaceIdOrderBySeq(id));
    }
}

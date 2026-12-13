package com.sportmap.stats;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.common.CurrentUser;
import com.sportmap.gamification.GamificationService;
import com.sportmap.gamification.GamificationViews.UnlockedView;
import com.sportmap.place.PlaceRepository;

/**
 * 統計 API（工作包 F，畫面 7 統計儀表板）。
 * Statistics API (work package F, screen 7 dashboard).
 *
 * GET    /api/stats?range=week|month|year&date=2026-12-13  統計（date 不給就是今天）/ stats (date defaults to today)
 * POST   /api/stats/sample-checkins       【暫時】新增一筆示範打卡，回傳新解鎖的成就 / [temporary] add a sample check-in
 * DELETE /api/stats/sample-checkins/{id}  【暫時】刪掉一筆示範打卡 / [temporary] delete a sample check-in
 * 示範打卡的兩個 API 在第 3 份的打卡做好後跟 SampleCheckin 一起刪掉。
 * The two sample endpoints go away with SampleCheckin once share 3's check-ins exist.
 */
@RestController
public class StatsController {

    private final StatsService statsService;
    private final GamificationService gamificationService;
    private final SampleCheckinRepository sampleRepository;
    private final PlaceRepository placeRepository;

    public StatsController(StatsService statsService, GamificationService gamificationService,
                           SampleCheckinRepository sampleRepository, PlaceRepository placeRepository) {
        this.statsService = statsService;
        this.gamificationService = gamificationService;
        this.sampleRepository = sampleRepository;
        this.placeRepository = placeRepository;
    }

    @GetMapping("/api/stats")
    public StatsView stats(@RequestParam(defaultValue = "year") String range,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        try {
            return statsService.stats(CurrentUser.id(), range, date == null ? LocalDate.now() : date);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * 新增示範打卡的 body；只有 placeId 必填，其他沒給就用現在時間、已驗證、地點資料估算。
     * Body for a sample check-in; only placeId is required. Defaults: now, verified, estimated from the place.
     */
    public record SampleRequest(Long placeId, LocalDateTime checkedInAt, Boolean verified, Double distanceKm,
                                Integer climbM, Integer minutes) {
    }

    /** 新增的示範打卡 id，加上這次新解鎖的徽章、章、稱號 / The new sample check-in id plus what it unlocked */
    public record SampleResult(long id, UnlockedView unlocked) {
    }

    @PostMapping("/api/stats/sample-checkins")
    @ResponseStatus(HttpStatus.CREATED)
    public SampleResult addSample(@RequestBody SampleRequest request) {
        if (request == null || request.placeId() == null || !placeRepository.existsById(request.placeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "地點不存在 / unknown place");
        }
        long user = CurrentUser.id();
        SampleCheckin saved = sampleRepository.save(new SampleCheckin(user, request.placeId(),
                request.checkedInAt() == null ? LocalDateTime.now() : request.checkedInAt(),
                request.distanceKm(), request.climbM(), request.minutes(),
                request.verified() == null || request.verified()));
        return new SampleResult(saved.getId(), gamificationService.evaluate(user));
    }

    @DeleteMapping("/api/stats/sample-checkins/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSample(@PathVariable long id) {
        SampleCheckin c = sampleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到 / not found"));
        if (!c.getUserId().equals(CurrentUser.id())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到 / not found");
        }
        sampleRepository.delete(c);
    }
}

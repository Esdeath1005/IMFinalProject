package com.sportmap.checkin;

import com.sportmap.common.CurrentUser;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.footprint.Journal;
import com.sportmap.footprint.JournalRepository;

import jakarta.validation.Valid;

/**
 * 打卡 API（工作包 D）/ Check-in API (work package D).
 *
 * POST /api/checkins                 新增打卡，成功回 201，防作弊沒通過回 422 {"reason": ..., "distanceM": ...}
 *                                    Create a check-in: 201 on success, 422 {"reason", "distanceM"} when an anti-cheat check fails
 * GET  /api/checkins                 我的全部打卡（新的在前，附日誌標題）/ All my check-ins, newest first, with journal titles
 * GET  /api/checkins?year=2026       某一年的打卡 / Check-ins in one year
 * GET  /api/checkins/lit-places      已點亮的地點 id（地圖用）/ Ids of lit places, for the map
 */
@RestController
@RequestMapping("/api/checkins")
public class CheckInController {

    private final CheckInService checkInService;
    private final JournalRepository journalRepository;

    public CheckInController(CheckInService checkInService, JournalRepository journalRepository) {
        this.checkInService = checkInService;
        this.journalRepository = journalRepository;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckInView create(@Valid @RequestBody CheckInRequest request) {
        return CheckInView.of(checkInService.create(CurrentUser.id(), request));
    }

    @GetMapping
    public List<CheckInView> list(@RequestParam(required = false) Integer year) {
        List<CheckIn> checkIns = checkInService.list(CurrentUser.id(), year);
        // 一次查出這些打卡的日誌標題 / Look up all their journal titles in one query
        Map<Long, String> titles = new HashMap<>();
        for (Journal j : journalRepository.findByCheckIn_IdIn(checkIns.stream().map(CheckIn::getId).toList())) {
            titles.put(j.getCheckIn().getId(), j.getTitle());
        }
        return checkIns.stream().map(c -> CheckInView.of(c, titles.get(c.getId()))).toList();
    }

    @GetMapping("/lit-places")
    public List<Long> litPlaces() {
        return checkInService.litPlaceIds(CurrentUser.id());
    }

    // 防作弊沒通過：回 422 和原因，App 直接顯示 reason
    // Anti-cheat failure: answer 422 with the reason, which the app shows as is
    @ExceptionHandler(CheckInRejectedException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public Map<String, Object> rejected(CheckInRejectedException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", e.getMessage());
        body.put("distanceM", e.getDistanceM());
        return body;
    }
}

package com.sportmap.footprint;

import com.sportmap.common.CurrentUser;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.checkin.CheckInService;

import jakarta.validation.Valid;

/**
 * 日誌 API（工作包 E）/ Journal API (work package E).
 *
 * GET /api/checkins/{id}/journal   某次打卡的日誌（還沒寫時日誌欄位是 null）/ A check-in's journal (null fields until written)
 * PUT /api/checkins/{id}/journal   新增或更新日誌 / Create or update the journal
 *
 * 只能讀寫自己的打卡；別人的或不存在的一律回 404。
 * Only your own check-ins; anyone else's or a missing one answers 404.
 */
@RestController
@RequestMapping("/api/checkins/{checkInId}/journal")
public class JournalController {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final CheckInRepository checkInRepository;
    private final JournalRepository journalRepository;

    public JournalController(CheckInRepository checkInRepository, JournalRepository journalRepository) {
        this.checkInRepository = checkInRepository;
        this.journalRepository = journalRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public JournalView get(@PathVariable Long checkInId) {
        CheckIn checkIn = ownCheckIn(checkInId);
        return JournalView.of(checkIn, journalRepository.findByCheckIn_Id(checkInId).orElse(null));
    }

    @PutMapping
    @Transactional
    public JournalView save(@PathVariable Long checkInId, @Valid @RequestBody JournalRequest req) {
        CheckIn checkIn = ownCheckIn(checkInId);
        Journal journal = journalRepository.findByCheckIn_Id(checkInId).orElseGet(() -> new Journal(checkIn));
        journal.update(clean(req.title()), clean(req.note()), clean(req.weather()), clean(req.mood()),
                clean(req.difficulty()), LocalDateTime.now(TAIPEI));
        return JournalView.of(checkIn, journalRepository.save(journal));
    }

    // 登入完成前固定是示範使用者 / Fixed to the demo user until login exists
    private CheckIn ownCheckIn(Long checkInId) {
        return checkInRepository.findById(checkInId)
                .filter(c -> c.getUserId() == CurrentUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這次打卡 / Check-in not found"));
    }

    // 去掉前後空白，空字串存成 null / Trim; store blanks as null
    private static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}

package com.sportmap.event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.place.SportType;
import com.sportmap.social.CurrentMember;
import com.sportmap.social.Member;
import com.sportmap.social.Post;
import com.sportmap.social.PostRepository;
import com.sportmap.social.TimeLabels;

/**
 * 賽事日曆 API（畫面 29、30，功能 #24）。
 * Event calendar API (screens 29 and 30, feature #24).
 *
 * GET    /api/events?month=1&sport=RUN   賽事列表，兩個條件都可以不給 / list, both filters optional
 * GET    /api/events/{id}                賽事詳情 / detail
 * PUT    /api/events/{id}/bookmark       收藏與提醒 {"bookmarked":true,"remindDeadline":true,"remindDayBefore":true}
 * POST   /api/events/{id}/finish         完賽點亮 {"divisionId": 1} / finisher check-in
 * DELETE /api/events/{id}/finish         取消完賽（示範重來用）/ undo, for demo rehearsals
 */
@RestController
@RequestMapping("/api/events")
public class EventController {

    /** 賽事卡片 / Event card in the list */
    public record EventSummary(Long id, String date, String sportType, String name, String county,
                               String registration, boolean registrationOpen, boolean bookmarked) {
    }

    /** 組別 / Division */
    public record DivisionView(Long id, String name, String fee, String note) {
    }

    /** 詳情頁的一列 / One info row */
    public record InfoRow(String label, String value) {
    }

    /** 賽事詳情 / Event detail */
    public record EventDetail(Long id, String name, String sportType, String county, String dateLine,
                              List<InfoRow> rows, List<DivisionView> divisions, boolean bookmarked,
                              boolean remindDeadline, boolean remindDayBefore, boolean finished,
                              Long finishDivisionId, String finishText, String finisherBadge, String finisherNote) {
    }

    /** 收藏設定 / Bookmark settings sent by the app */
    public record BookmarkRequest(Boolean bookmarked, Boolean remindDeadline, Boolean remindDayBefore) {
    }

    /** 完賽點亮 / Finisher request */
    public record FinishRequest(Long divisionId) {
    }

    private final SportEventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventBookmarkRepository bookmarkRepository;
    private final EventFinishRepository finishRepository;
    private final PostRepository postRepository;
    private final CurrentMember currentMember;

    public EventController(SportEventRepository eventRepository, EventDivisionRepository divisionRepository,
                           EventBookmarkRepository bookmarkRepository, EventFinishRepository finishRepository,
                           PostRepository postRepository, CurrentMember currentMember) {
        this.eventRepository = eventRepository;
        this.divisionRepository = divisionRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.finishRepository = finishRepository;
        this.postRepository = postRepository;
        this.currentMember = currentMember;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<EventSummary> list(@RequestParam(required = false) Integer month,
                                   @RequestParam(required = false) SportType sport) {
        Member me = currentMember.get();
        LocalDate today = LocalDate.now();
        return eventRepository.search(month, sport).stream()
                .map(e -> new EventSummary(e.id, e.eventDate.toString(), e.sportType.name(), e.name, e.county,
                        registration(e, today), isOpen(e, today),
                        bookmarkRepository.findByEventAndMember(e, me).isPresent()))
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public EventDetail get(@PathVariable Long id) {
        return detail(find(id));
    }

    @PutMapping("/{id}/bookmark")
    @Transactional
    public EventDetail bookmark(@PathVariable Long id, @RequestBody BookmarkRequest r) {
        Member me = currentMember.get();
        SportEvent e = find(id);
        var existing = bookmarkRepository.findByEventAndMember(e, me);
        if (r.bookmarked() != null && !r.bookmarked()) {
            existing.ifPresent(bookmarkRepository::delete);
        } else {
            EventBookmark b = existing.orElseGet(() -> new EventBookmark(e, me));
            if (r.remindDeadline() != null) {
                b.remindDeadline = r.remindDeadline();
            }
            if (r.remindDayBefore() != null) {
                b.remindDayBefore = r.remindDayBefore();
            }
            bookmarkRepository.save(b);
        }
        return detail(e);
    }

    @PostMapping("/{id}/finish")
    @Transactional
    public EventDetail finish(@PathVariable Long id, @RequestBody FinishRequest r) {
        Member me = currentMember.get();
        SportEvent e = find(id);
        EventDivision division = divisionRepository.findById(r == null || r.divisionId() == null ? -1 : r.divisionId())
                .filter(d -> d.event.id.equals(e.id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "請選擇這場賽事的組別 / Pick a division of this event"));
        if (finishRepository.findByEventAndMember(e, me).isEmpty()) {
            // 示範：直接當成 GPS 在終點 200 m 內打卡成功 / Demo: treat it as a GPS check-in within 200 m of the finish
            finishRepository.save(new EventFinish(e, me, division, division.demoFinishTime, "GPS"));
            Post post = new Post(me, "完賽 " + e.name, "GPS 已驗證",
                    division.name + " 完賽，成績 " + division.demoFinishTime + "，拿到「" + e.finisherBadge + "」！",
                    "BADGE", LocalDateTime.now());
            post.badgeName = e.finisherBadge;
            post.badgeNote = "賽事限定 · 只有這一天拿得到";
            postRepository.save(post);
        }
        return detail(e);
    }

    @DeleteMapping("/{id}/finish")
    @Transactional
    public EventDetail unfinish(@PathVariable Long id) {
        SportEvent e = find(id);
        finishRepository.findByEventAndMember(e, currentMember.get()).ifPresent(finishRepository::delete);
        return detail(e);
    }

    private EventDetail detail(SportEvent e) {
        Member me = currentMember.get();
        LocalDate today = LocalDate.now();
        List<InfoRow> rows = new ArrayList<>();
        rows.add(new InfoRow("地點", e.county + " " + e.venue));
        rows.add(new InfoRow("報名期間", TimeLabels.monthDay(e.registrationOpens) + " 至 "
                + TimeLabels.monthDay(e.registrationCloses) + "（" + registration(e, today) + "）"));
        rows.add(new InfoRow("名額", String.format(Locale.US, "%,d 人 · 已報名約 %,d 人", e.quota, e.registered)));
        rows.add(new InfoRow("收藏人數", bookmarkRepository.countByEvent(e) + " 人"));
        rows.add(new InfoRow("主辦", e.organizer));

        List<DivisionView> divisions = divisionRepository.findByEventOrderBySortOrder(e).stream()
                .map(d -> new DivisionView(d.id, d.name, "報名費 NT$" + d.fee, d.note)).toList();
        var bookmark = bookmarkRepository.findByEventAndMember(e, me);
        var finish = finishRepository.findByEventAndMember(e, me);
        String dateLine = e.eventDate.getYear() + "/" + e.eventDate.getMonthValue() + "/" + e.eventDate.getDayOfMonth()
                + " " + TimeLabels.weekday(e.eventDate) + " " + e.startTime + " 開始";
        String finishText = finish.map(f -> "完賽！" + f.division.name + " " + f.finishTime + "，已獲得「"
                + e.finisherBadge + "」限定徽章，也發了一則動態給好友。").orElse(null);
        return new EventDetail(e.id, e.name, e.sportType.name(), e.county, dateLine, rows, divisions,
                bookmark.isPresent(), bookmark.map(b -> b.remindDeadline).orElse(true),
                bookmark.map(b -> b.remindDayBefore).orElse(true), finish.isPresent(),
                finish.map(f -> f.division.id).orElse(null), finishText, e.finisherBadge,
                "比賽當天在終點 200 m 內 GPS 打卡，或匯入 Strava／Garmin 紀錄且距離符合組別，就會點亮。");
    }

    private SportEvent find(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這場賽事 / Event not found"));
    }

    // 報名狀態文字（依今天日期算）/ Registration status text, relative to today
    static String registration(SportEvent e, LocalDate today) {
        if (today.isAfter(e.eventDate)) {
            return "已結束";
        }
        if (today.isAfter(e.registrationCloses)) {
            return "報名已截止";
        }
        if (today.isBefore(e.registrationOpens)) {
            return TimeLabels.monthDay(e.registrationOpens) + " 開放報名";
        }
        long left = ChronoUnit.DAYS.between(today, e.registrationCloses);
        return "報名至 " + TimeLabels.monthDay(e.registrationCloses) + (left <= 15 ? " · 剩 " + left + " 天" : "");
    }

    static boolean isOpen(SportEvent e, LocalDate today) {
        return !today.isBefore(e.registrationOpens) && !today.isAfter(e.registrationCloses);
    }
}

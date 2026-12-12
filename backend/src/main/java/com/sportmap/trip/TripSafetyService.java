package com.sportmap.trip;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 行程安全規則（功能 #22 安全分享與逾時提醒）。
 *
 * 規劃中 →（出發）→ 行進中 →（超過預計下山時間）→ 已逾時 →（再過 30 分鐘沒回應）→ 已通知聯絡人
 * 行進中、已逾時、已通知 都可以「回報平安」→ 已完成；行進中、已逾時可以「求救」→ 已通知；已逾時可以「延長」。
 * 每次逾時、通知、求救、平安都寫一筆 TripAlert，給管理後台和 App 通知用。
 *
 * Trip safety rules (feature #22). planned → (start) → active → (past return time) → overdue →
 * (no reply for 30 more minutes) → contact notified. Active, overdue and notified trips can report safe → done;
 * active and overdue can SOS → notified; overdue can extend. Every event writes a TripAlert for the admin page
 * and in-app alerts.
 */
@Service
public class TripSafetyService {

    /** 逾時後多久沒回應就通知聯絡人（分鐘）/ Minutes after overdue before the contact is notified */
    public static final int NOTIFY_AFTER_MINUTES = 30;
    /** 「還在路上」一次延長幾分鐘 / Minutes added by "still on the way" */
    public static final int EXTEND_MINUTES = 30;

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final TripRepository trips;
    private final TripAlertRepository alerts;

    public TripSafetyService(TripRepository trips, TripAlertRepository alerts) {
        this.trips = trips;
        this.alerts = alerts;
    }

    /**
     * 檢查所有進行中的行程，該逾時的逾時、該通知的通知。排程每分鐘呼叫一次，測試可以傳入任意時間。
     * Check every running trip: mark overdue ones and notify contacts when due. Called every minute by the
     * scheduler; tests can pass any time.
     */
    @Transactional
    public void check(LocalDateTime now) {
        for (Trip t : trips.findByStatusIn(List.of(TripStatus.ACTIVE, TripStatus.OVERDUE))) {
            checkOne(t, now);
        }
    }

    private void checkOne(Trip t, LocalDateTime now) {
        if (t.getStatus() == TripStatus.ACTIVE && now.isAfter(t.getReturnAt())) {
            t.markOverdue(now);
            // 先提醒本人 / Remind the owner first
            alerts.save(new TripAlert(t, TripAlert.Type.OVERDUE, "本人", null, t.getUserId(),
                    "「" + t.getTitle() + "」已超過預計下山時間 " + HHMM.format(t.getReturnAt())
                            + "，" + NOTIFY_AFTER_MINUTES + " 分鐘內沒回應會通知緊急聯絡人。", now));
        }
        if (t.getStatus() == TripStatus.OVERDUE
                && !now.isBefore(t.getReturnAt().plusMinutes(NOTIFY_AFTER_MINUTES))) {
            t.markNotified(now);
            notifyContact(t, TripAlert.Type.NOTIFIED, "「" + t.getTitle() + "」超過預計下山時間 "
                    + HHMM.format(t.getReturnAt()) + " 已 " + NOTIFY_AFTER_MINUTES + " 分鐘，仍未回報平安。", now);
        }
    }

    private void notifyContact(Trip t, TripAlert.Type type, String message, LocalDateTime now) {
        alerts.save(new TripAlert(t, type, t.getContactName(), t.getContactPhone(), t.getContactUserId(), message, now));
    }

    @Transactional
    public Trip start(Trip t, LocalDateTime now) {
        require(t, TripStatus.PLANNED);
        t.start(now);
        return trips.save(t);
    }

    @Transactional
    public Trip extend(Trip t, LocalDateTime now) {
        require(t, TripStatus.OVERDUE);
        t.extend(now, EXTEND_MINUTES);
        return trips.save(t);
    }

    @Transactional
    public Trip safe(Trip t, LocalDateTime now) {
        require(t, TripStatus.ACTIVE, TripStatus.OVERDUE, TripStatus.NOTIFIED);
        if (t.getStatus() == TripStatus.NOTIFIED) {
            // 已經通知過聯絡人，要再告訴他平安了 / The contact was alerted, so tell them it is fine now
            notifyContact(t, TripAlert.Type.SAFE, "「" + t.getTitle() + "」已回報平安。", now);
        }
        t.finish(now);
        return trips.save(t);
    }

    @Transactional
    public Trip sos(Trip t, LocalDateTime now) {
        require(t, TripStatus.ACTIVE, TripStatus.OVERDUE);
        t.markNotified(now);
        notifyContact(t, TripAlert.Type.SOS, "「" + t.getTitle() + "」按下緊急求救。", now);
        return trips.save(t);
    }

    /**
     * 示範用：把預計下山時間往前移，讓行程「現在就逾時」或「逾時已滿 30 分鐘」，再跑一次檢查。
     * 開會展示不用真的等。走的是和排程一樣的規則。
     *
     * Demo only: move the return time back so the trip is overdue now, or overdue for 30 minutes, then run the
     * check. Lets a meeting demo skip the wait while using the same rules as the scheduler.
     */
    @Transactional
    public Trip demoSkip(Trip t, LocalDateTime now) {
        if (t.getStatus() == TripStatus.ACTIVE) {
            t.moveReturnTo(now.minusMinutes(1));
        } else if (t.getStatus() == TripStatus.OVERDUE) {
            t.moveReturnTo(now.minusMinutes(NOTIFY_AFTER_MINUTES));
        } else {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有行進中或已逾時的行程能示範 / Only active or overdue trips");
        }
        checkOne(t, now);
        return trips.save(t);
    }

    private static void require(Trip t, TripStatus... allowed) {
        for (TripStatus s : allowed) {
            if (t.getStatus() == s) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                "行程目前是 " + t.getStatus() + "，不能這樣做 / Not allowed while the trip is " + t.getStatus());
    }
}

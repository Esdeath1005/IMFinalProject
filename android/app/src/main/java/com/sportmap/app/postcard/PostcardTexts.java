package com.sportmap.app.postcard;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 明信片的時間和文字。後端給的時間都是台灣時間、沒有時區。
 * Times and wording for postcards. The backend's times are Taiwan time without a zone.
 */
public final class PostcardTexts {

    /** 打卡後多久內能寄，和後端 PostcardService.SEND_WINDOW 一樣 / Same as the backend's SEND_WINDOW */
    static final Duration SEND_WINDOW = Duration.ofHours(2);

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    private PostcardTexts() {
    }

    static LocalDateTime now() {
        return LocalDateTime.now(TAIPEI);
    }

    /** 2026-12-28T09:20:00 或 2026-12-28 → 2026.12.28；讀不懂就是空字串 / Empty when it cannot be read */
    static String date(String iso) {
        try {
            return DATE.format(LocalDate.parse(iso.substring(0, 10)));
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** 還能寄多久；讀不懂打卡時間就是 null / Time left to send, or null when the check-in time cannot be read */
    static Duration timeLeft(String checkedInAt, LocalDateTime now) {
        try {
            return Duration.between(now, LocalDateTime.parse(checkedInAt).plus(SEND_WINDOW));
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String timeLeftLabel(Duration left) {
        if (left == null) {
            return "打卡後 2 小時內可以寄";
        }
        if (left.isNegative() || left.isZero()) {
            return "已超過寄送時間";
        }
        long minutes = left.toMinutes();
        if (minutes < 1) {
            return "還可以寄不到 1 分鐘";
        }
        return "還可以寄 " + (minutes >= 60 ? minutes / 60 + " 小時 " : "") + minutes % 60 + " 分";
    }

    /** 晴 3°C；沒有天氣就是空字串 / Empty without weather */
    static String weather(Postcard.Postmark m) {
        String s = m.weather == null ? "" : m.weather;
        return m.temperature == null ? s : (s.isEmpty() ? "" : s + " ") + m.temperature + "°C";
    }

    /** 合歡山主峰・3417m・2026.12.28・晴 3°C，沒有的就跳過 / Parts without data are skipped */
    static String postmark(Postcard.Postmark m) {
        StringBuilder s = new StringBuilder(m.place);
        if (m.elevationM != null) {
            s.append("・").append(m.elevationM).append("m");
        }
        String[] rest = {date(m.date), weather(m)};
        for (String part : rest) {
            if (!part.isEmpty()) {
                s.append("・").append(part);
            }
        }
        return s.toString();
    }

    /** 慢遞的寄件人：一年前的自己 / Who a slow postcard is from: "yourself a year ago" */
    static String pastSelf(Postcard p) {
        return past(p) + "的自己";
    }

    static String past(Postcard p) {
        try {
            Period gap = Period.between(LocalDate.parse(p.sentAt.substring(0, 10)), LocalDate.parse(p.deliveredAt.substring(0, 10)));
            if (gap.getYears() > 0) {
                return gap.getYears() == 1 ? "一年前" : gap.getYears() + " 年前";
            }
            if (gap.getMonths() > 0) {
                return gap.getMonths() == 6 ? "半年前" : gap.getMonths() + " 個月前";
            }
            return gap.getDays() > 0 ? gap.getDays() + " 天前" : "之前";
        } catch (RuntimeException e) {
            return "之前";
        }
    }

    static String arrival(String place, String deliverAt) {
        return deliverAt == null ? "下次回到" + place + "時送達" : "預計 " + date(deliverAt) + " 送達";
    }

    /** 「我的」頁那一列的狀態：1 封未讀・1 封運送中 / Status on the profile row: unread and in transit */
    public static String summary(List<Postcard> inbox) {
        int unread = 0;
        int waiting = 0;
        for (Postcard p : inbox) {
            if (p.inTransit()) {
                waiting++;
            } else if (p.openedAt == null) {
                unread++;
            }
        }
        return (unread > 0 ? unread + " 封未讀" : "") + (unread > 0 && waiting > 0 ? "・" : "")
                + (waiting > 0 ? waiting + " 封運送中" : "");
    }
}

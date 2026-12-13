package com.sportmap.social;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 把時間變成畫面上的中文字，例如「3 小時前」「12/20 週日 04:30」。
 * Turns times into the Chinese labels shown on screen, e.g. 3 小時前 or 12/20 週日 04:30.
 */
public final class TimeLabels {

    private static final String[] WEEKDAYS = {"週一", "週二", "週三", "週四", "週五", "週六", "週日"};
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private TimeLabels() {
    }

    /** 多久以前 / How long ago */
    public static String ago(LocalDateTime time, LocalDateTime now) {
        long minutes = Duration.between(time, now).toMinutes();
        if (minutes < 1) {
            return "剛剛";
        }
        if (minutes < 60) {
            return minutes + " 分鐘前";
        }
        if (minutes < 24 * 60) {
            return (minutes / 60) + " 小時前";
        }
        long days = Duration.between(time.toLocalDate().atStartOfDay(), now.toLocalDate().atStartOfDay()).toDays();
        if (days <= 1) {
            return "昨天";
        }
        if (days < 7) {
            return days + " 天前";
        }
        return monthDay(time.toLocalDate());
    }

    /** 例如 12/20 / Month and day such as 12/20 */
    public static String monthDay(LocalDate date) {
        return date.getMonthValue() + "/" + date.getDayOfMonth();
    }

    /** 例如 週日 / Weekday such as 週日 */
    public static String weekday(LocalDate date) {
        return WEEKDAYS[date.getDayOfWeek().getValue() - 1];
    }

    /** 例如 12/20 週日 04:30 / Date, weekday and time */
    public static String dateTime(LocalDateTime time) {
        return monthDay(time.toLocalDate()) + " " + weekday(time.toLocalDate()) + " " + time.format(HH_MM);
    }
}

package com.sportmap.postcard;

import java.time.LocalDateTime;

/**
 * 寄給未來的自己時，什麼時候送達 / When a postcard to your future self arrives.
 */
public enum DeliverAfter {
    ONE_MONTH("一個月前的你"),
    HALF_YEAR("半年前的你"),
    ONE_YEAR("一年前的你"),
    // 下次回到這裡時，沒有固定日期 / The next visit to the place; no fixed date
    NEXT_VISIT("上次來到這裡的你");

    private final String pastYou;

    DeliverAfter(String pastYou) {
        this.pastYou = pastYou;
    }

    /** 送達通知的開頭，例如「一年前的你」/ How the arrival notice starts */
    String pastYou() {
        return pastYou;
    }

    /** 預計送達時間；下次回到這裡是 null / Planned arrival, or null for the next visit */
    LocalDateTime arrival(LocalDateTime sentAt) {
        return switch (this) {
            case ONE_MONTH -> sentAt.plusMonths(1);
            case HALF_YEAR -> sentAt.plusMonths(6);
            case ONE_YEAR -> sentAt.plusYears(1);
            case NEXT_VISIT -> null;
        };
    }
}

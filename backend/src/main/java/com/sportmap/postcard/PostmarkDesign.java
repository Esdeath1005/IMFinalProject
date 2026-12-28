package com.sportmap.postcard;

import java.time.LocalDate;

/**
 * 郵戳的季節圖案 / The seasonal drawing on a postmark.
 */
public enum PostmarkDesign {
    SPRING, SUMMER, AUTUMN, WINTER,
    SNOW;  // 冬天而且海拔 3000 公尺以上 / Winter at 3,000 m or higher

    static final int SNOW_ELEVATION_M = 3000;

    static PostmarkDesign of(LocalDate date, Integer elevationM) {
        return switch (date.getMonthValue()) {
            case 3, 4, 5 -> SPRING;
            case 6, 7, 8 -> SUMMER;
            case 9, 10, 11 -> AUTUMN;
            default -> elevationM != null && elevationM >= SNOW_ELEVATION_M ? SNOW : WINTER;
        };
    }
}

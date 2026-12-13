package com.sportmap.footprint;

import java.time.LocalDateTime;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.place.SportType;

/**
 * 日誌畫面需要的全部資料：打卡資訊＋日誌內容（還沒寫時日誌欄位是 null）。
 * Everything the journal screen needs: the check-in plus the journal (journal fields are null until written).
 */
public record JournalView(
        Long checkInId,
        String placeName,
        String county,
        SportType sportType,
        CheckInMethod method,
        boolean verified,
        Integer distanceM,
        LocalDateTime checkedInAt,
        String title,
        String note,
        String weather,
        String mood,
        String difficulty) {

    static JournalView of(CheckIn c, Journal j) {
        return new JournalView(c.getId(), c.getPlace().getName(), c.getPlace().getCounty(), c.getPlace().getSportType(),
                c.getMethod(), c.isVerified(), c.getDistanceM(), c.getCheckedInAt(),
                j == null ? null : j.getTitle(), j == null ? null : j.getNote(),
                j == null ? null : j.getWeather(), j == null ? null : j.getMood(),
                j == null ? null : j.getDifficulty());
    }
}

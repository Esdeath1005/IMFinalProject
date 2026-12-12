package com.sportmap.trip;

import java.time.Duration;
import java.time.LocalDateTime;

import com.sportmap.place.Place;
import com.sportmap.place.SportType;

/**
 * 回傳給 App 的行程：行程欄位加上地點名稱、縣市和運動，App 才能直接顯示，不用再查一次地點。
 * A trip as sent to the app: the trip fields plus the place's name, county and sport, so the app
 * can show it without looking the place up again.
 */
public record TripView(
        Long id,
        Long placeId,
        String placeName,
        String county,
        SportType sportType,
        String title,
        LocalDateTime startAt,
        LocalDateTime returnAt,
        double distanceKm,
        int climbM,
        int restMinutes,
        Integer durationMinutes,
        String companions,
        int gearPacked,
        int gearTotal,
        String gearItems,
        String contactName,
        String contactPhone,
        Long contactUserId,
        TripStatus status,
        // 距離預計下山還有幾秒（已過就是負的），由後端算，App 不用管手機時區
        // Seconds until the planned return (negative once past), computed here so the phone's time zone does not matter
        long secondsUntilReturn,
        // 已逾時：再幾秒會通知聯絡人；其他狀態是 null / Overdue: seconds until the contact is notified; null otherwise
        Long secondsUntilNotify) {

    public static TripView of(Trip t, Place p, LocalDateTime now) {
        Long untilNotify = t.getStatus() == TripStatus.OVERDUE
                ? Math.max(0, Duration.between(now, t.getReturnAt().plusMinutes(TripSafetyService.NOTIFY_AFTER_MINUTES)).getSeconds())
                : null;
        return new TripView(t.getId(), t.getPlaceId(), p.getName(), p.getCounty(), p.getSportType(), t.getTitle(),
                t.getStartAt(), t.getReturnAt(), t.getDistanceKm(), t.getClimbM(), t.getRestMinutes(),
                t.getDurationMinutes(), t.getCompanions(), t.getGearPacked(), t.getGearTotal(),
                t.getGearItems(), t.getContactName(), t.getContactPhone(), t.getContactUserId(), t.getStatus(),
                Duration.between(now, t.getReturnAt()).getSeconds(), untilNotify);
    }
}

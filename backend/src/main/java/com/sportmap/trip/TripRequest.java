package com.sportmap.trip;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 新增行程時 App 送來的資料（POST /api/trips 的 JSON）。不合規定會回 400。
 * What the app sends to create a trip (the JSON body of POST /api/trips). Invalid data gets a 400.
 *
 * 登山、路跑、自行車要給 distanceKm（大於 0）；水上活動改給 durationMinutes（活動分鐘數）。
 * Hiking, running and cycling need distanceKm above 0; water sports give durationMinutes instead.
 */
public record TripRequest(
        @NotNull Long placeId,
        @NotBlank @Size(max = 60) String title,
        @NotNull LocalDateTime startAt,
        @Min(0) @Max(200) double distanceKm,
        @Min(0) @Max(5000) int climbM,
        @Min(0) @Max(600) int restMinutes,
        @Min(1) @Max(1440) Integer durationMinutes,
        @Size(max = 200) String companions,
        @Min(0) int gearPacked,
        @Min(0) int gearTotal,
        @Size(max = 20) String contactName,
        @Size(max = 20) String contactPhone,
        Long contactUserId,
        @Size(max = 100) String gearItems) {
}

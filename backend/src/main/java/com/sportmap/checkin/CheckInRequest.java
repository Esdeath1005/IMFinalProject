package com.sportmap.checkin;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * App 送來的打卡資料（POST /api/checkins 的 JSON）。
 * The check-in data the app sends (JSON body of POST /api/checkins).
 *
 * 範例 / Example:
 * {"placeId": 1, "method": "GPS", "latitude": 24.1403, "longitude": 121.2702, "accuracyM": 8}
 *
 * @param placeId   地點 id（必填）/ Place id (required)
 * @param method    GPS、PHOTO、MANUAL（必填）/ GPS, PHOTO or MANUAL (required)
 * @param latitude  緯度：GPS 是目前位置，PHOTO 是 EXIF 位置，MANUAL 不用填 / Latitude: current position, EXIF position, or empty for MANUAL
 * @param longitude 經度 / Longitude
 * @param accuracyM GPS 精準度（公尺），只有 GPS 需要 / GPS accuracy in meters, GPS only
 * @param takenAt   PHOTO 是 EXIF 拍攝時間（必填），MANUAL 是補登日期（可不填）/ EXIF time for PHOTO (required), backfill date for MANUAL (optional)
 */
public record CheckInRequest(
        @NotNull Long placeId,
        @NotNull CheckInMethod method,
        Double latitude,
        Double longitude,
        @PositiveOrZero Double accuracyM,
        LocalDateTime takenAt) {
}

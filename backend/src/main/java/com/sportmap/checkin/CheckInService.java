package com.sportmap.checkin;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 打卡與防作弊規則。驗證一律在後端做，不相信 App 自己回報的「通過」。
 * Check-in and anti-cheat rules. All checks run on the backend; the app's own "passed" is never trusted.
 *
 * 規則 / Rules:
 * - GPS：要有座標與精準度；精準度 ≤ 100 m、距離地點 ≤ 200 m、和上一次打卡相比移動速度 ≤ 300 km/h。
 *   GPS: needs a position and accuracy; accuracy ≤ 100 m, within 200 m of the place, speed since the last check-in ≤ 300 km/h.
 * - PHOTO：要有 EXIF 座標與拍攝時間；拍攝時間不能在未來、距離地點 ≤ 200 m、同一張照片只能用一次。
 *   PHOTO: needs the EXIF position and time; the time cannot be in the future, within 200 m of the place, each photo used once.
 * - MANUAL：一定存檔，但標成補登（verified = false）。
 *   MANUAL: always saved, but marked as a backfill (verified = false).
 */
@Service
public class CheckInService {

    // 登入功能（第 1 份）完成前，所有打卡都記在示範使用者 1
    // Until login (share 1) is ready, every check-in belongs to demo user 1
    public static final long DEMO_USER_ID = 1L;

    public static final int MAX_DISTANCE_M = 200;        // 與地點的最大距離 / Max distance to the place
    public static final double MAX_ACCURACY_M = 100;     // GPS 精準度上限 / Worst accepted GPS accuracy
    public static final double MAX_SPEED_KMH = 300;      // 兩次打卡間的合理速度上限 / Max plausible speed between check-ins

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");
    private static final double EARTH_RADIUS_M = 6_371_000;

    private final CheckInRepository checkInRepository;
    private final PlaceRepository placeRepository;

    public CheckInService(CheckInRepository checkInRepository, PlaceRepository placeRepository) {
        this.checkInRepository = checkInRepository;
        this.placeRepository = placeRepository;
    }

    // 新增一次打卡；沒通過防作弊時丟出 CheckInRejectedException
    // Create a check-in; throws CheckInRejectedException when an anti-cheat check fails
    @Transactional
    public CheckIn create(long userId, CheckInRequest req) {
        Place place = placeRepository.findById(req.placeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到地點 / Place not found"));
        LocalDateTime now = LocalDateTime.now(TAIPEI);

        boolean verified;
        Integer distanceM = null;
        LocalDateTime checkedInAt;
        Double lat = req.latitude();
        Double lng = req.longitude();

        switch (req.method()) {
            case GPS -> {
                requirePosition(req);
                if (req.accuracyM() == null) {
                    throw new CheckInRejectedException("缺少定位精準度", null);
                }
                if (req.accuracyM() > MAX_ACCURACY_M) {
                    throw new CheckInRejectedException("定位精準度不足，請到空曠處再試一次", null);
                }
                distanceM = distanceToPlace(place, lat, lng);
                checkSpeed(userId, lat, lng, now);
                verified = true;
                checkedInAt = now;
            }
            case PHOTO -> {
                requirePosition(req);
                if (req.takenAt() == null) {
                    throw new CheckInRejectedException("照片沒有拍攝時間", null);
                }
                if (req.takenAt().isAfter(now)) {
                    throw new CheckInRejectedException("照片拍攝時間不能在未來", null);
                }
                distanceM = distanceToPlace(place, lat, lng);
                checkPhotoNotUsed(userId, req);
                verified = true;
                checkedInAt = req.takenAt();
            }
            default -> {
                // 手動補登不存座標 / Manual backfills store no position
                if (req.takenAt() != null && req.takenAt().isAfter(now)) {
                    throw new CheckInRejectedException("補登日期不能在未來", null);
                }
                lat = null;
                lng = null;
                verified = false;
                checkedInAt = req.takenAt() != null ? req.takenAt() : now;
            }
        }

        int visitNumber = (int) checkInRepository.countByUserIdAndPlace_Id(userId, place.getId()) + 1;
        Double accuracy = req.method() == CheckInMethod.GPS ? req.accuracyM() : null;
        return checkInRepository.save(new CheckIn(userId, place, req.method(), verified,
                lat, lng, accuracy, distanceM, visitNumber, checkedInAt, now));
    }

    // 某使用者的打卡，year 是 null 時回傳全部 / A user's check-ins; all of them when year is null
    @Transactional(readOnly = true)
    public List<CheckIn> list(long userId, Integer year) {
        if (year == null) {
            return checkInRepository.findByUserIdOrderByCheckedInAtDesc(userId);
        }
        LocalDateTime from = LocalDateTime.of(year, 1, 1, 0, 0);
        return checkInRepository
                .findByUserIdAndCheckedInAtGreaterThanEqualAndCheckedInAtLessThanOrderByCheckedInAtDesc(
                        userId, from, from.plusYears(1));
    }

    @Transactional(readOnly = true)
    public List<Long> litPlaceIds(long userId) {
        return checkInRepository.findLitPlaceIds(userId);
    }

    private void requirePosition(CheckInRequest req) {
        if (req.latitude() == null || req.longitude() == null) {
            throw new CheckInRejectedException("缺少定位資料", null);
        }
    }

    // 算距離，超過 200 m 就擋下 / Compute the distance and reject beyond 200 m
    private int distanceToPlace(Place place, double lat, double lng) {
        int distance = (int) Math.round(distanceMeters(lat, lng, place.getLatitude(), place.getLongitude()));
        if (distance > MAX_DISTANCE_M) {
            throw new CheckInRejectedException("距離地點 " + distance + " 公尺，需在 " + MAX_DISTANCE_M + " 公尺內", distance);
        }
        return distance;
    }

    // 同一張照片只能打卡一次，自己重複用或拿別人用過的都擋下
    // Each photo counts once: reject reusing your own or one someone else already used
    private void checkPhotoNotUsed(long userId, CheckInRequest req) {
        if (checkInRepository.existsByUserIdAndMethodAndCheckedInAt(userId, CheckInMethod.PHOTO, req.takenAt())
                || checkInRepository.existsByMethodAndCheckedInAtAndLatitudeAndLongitude(
                        CheckInMethod.PHOTO, req.takenAt(), req.latitude(), req.longitude())) {
            throw new CheckInRejectedException("這張照片已經打過卡了，請換一張", null);
        }
    }

    // 和上一次有定位的打卡比，速度太快代表位置是假的
    // Compare with the last located check-in; an impossible speed means a faked position
    private void checkSpeed(long userId, double lat, double lng, LocalDateTime now) {
        checkInRepository.findFirstByUserIdAndMethodNotOrderByCheckedInAtDesc(userId, CheckInMethod.MANUAL)
                .filter(last -> last.getLatitude() != null && !last.getCheckedInAt().isAfter(now))
                .ifPresent(last -> {
                    double km = distanceMeters(lat, lng, last.getLatitude(), last.getLongitude()) / 1000;
                    // 至少算 1 秒，避免除以 0 / Count at least one second to avoid dividing by zero
                    double hours = Math.max(1, Duration.between(last.getCheckedInAt(), now).getSeconds()) / 3600.0;
                    if (km > 1 && km / hours > MAX_SPEED_KMH) {
                        throw new CheckInRejectedException("移動速度異常（距上次打卡 " + Math.round(km) + " 公里）", null);
                    }
                });
    }

    /**
     * 兩個經緯度之間的距離（公尺），Haversine 公式。
     * Distance in meters between two coordinates (haversine formula).
     */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(a));
    }
}

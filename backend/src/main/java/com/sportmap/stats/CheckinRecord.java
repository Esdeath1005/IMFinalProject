package com.sportmap.stats;

import java.time.LocalDateTime;

import com.sportmap.place.Place;
import com.sportmap.place.SportType;
import com.sportmap.trip.TripTimes;

/**
 * 統計與成就用到的「一次打卡」，已經把地點資料併進來。統計（F）和遊戲化（G）只讀這個格式，
 * 所以第 3 份的 checkins 資料表長什麼樣子都可以，只要轉成這個就好（見 CheckinSource）。
 *
 * One check-in as statistics (F) and gamification (G) see it, with the place's data merged in.
 * Share 3's checkins table can look however it likes; it only has to be converted to this (see CheckinSource).
 *
 * @param id          打卡 id / check-in id
 * @param userId      誰打的卡 / who checked in
 * @param placeId     地點 id（places.id）/ place id
 * @param placeName   地點名稱 / place name
 * @param sport       運動類型 / sport
 * @param county      縣市，和 places.county 一樣，例如「台北市」/ county as in places.county, e.g. 台北市
 * @param checkedInAt 開始運動的時間 / when the activity started
 * @param distanceKm  這次的距離（公里）/ distance of this activity in km
 * @param climbM      這次的爬升（公尺）/ climb of this activity in meters
 * @param minutes     這次的運動分鐘數 / activity minutes
 * @param verified    true＝已驗證，false＝補登 / true = verified, false = backfilled (補登)
 * @param elevationM  地點海拔，沒有是 null / place elevation, null if unknown
 * @param baiyueRank  百岳編號，不是百岳是 null / 100-peaks rank, null if not one
 */
public record CheckinRecord(long id, long userId, long placeId, String placeName, SportType sport, String county,
                            LocalDateTime checkedInAt, double distanceKm, int climbM, int minutes, boolean verified,
                            Integer elevationM, Integer baiyueRank) {

    // 水上活動沒填時間時的預設分鐘數 / Default minutes for a water activity without a duration
    static final int WATER_DEFAULT_MINUTES = 90;

    /**
     * 用地點資料補上打卡沒有的數字，第 3 份轉換打卡資料時也可以直接用：
     * 距離沒填 → 地點的路線長度（登山是單程，所以乘 2 算來回）；爬升沒填 → 地點的爬升（只有登山）；
     * 分鐘數沒填 → 用行程的公式 TripTimes.estimateMinutes 估算（和規劃行程同一套）。
     *
     * Fill numbers the check-in lacks from the place; share 3 can use this when converting check-ins:
     * no distance → the place's route length (hikes are one way, so doubled for the round trip);
     * no climb → the place's climb (hikes only); no minutes → TripTimes.estimateMinutes, the trip planner's formula.
     */
    public static CheckinRecord of(long id, long userId, Place place, LocalDateTime checkedInAt, Double distanceKm,
                                   Integer climbM, Integer minutes, boolean verified) {
        SportType sport = place.getSportType();
        double km;
        if (distanceKm != null) {
            km = distanceKm;
        } else if (place.getDistanceKm() != null) {
            km = sport == SportType.HIKE ? place.getDistanceKm() * 2 : place.getDistanceKm();
        } else {
            km = 0;
        }
        int climb;
        if (climbM != null) {
            climb = climbM;
        } else if (sport == SportType.HIKE && place.getClimbM() != null) {
            climb = place.getClimbM();
        } else {
            climb = 0;
        }
        int min;
        if (minutes != null) {
            min = minutes;
        } else if (sport == SportType.WATER) {
            min = WATER_DEFAULT_MINUTES;
        } else {
            min = TripTimes.estimateMinutes(sport, km, climb, null);
        }
        return new CheckinRecord(id, userId, place.getId(), place.getName(), sport, place.getCounty(), checkedInAt,
                km, climb, min, verified, place.getElevationM(), place.getBaiyueRank());
    }
}

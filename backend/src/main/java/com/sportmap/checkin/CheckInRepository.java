package com.sportmap.checkin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 打卡資料表的存取介面，Spring 會依方法名稱自動產生查詢。
 * Data access for check-ins; Spring builds each query from the method name.
 */
public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    // 某使用者全部打卡，新的在前 / All of a user's check-ins, newest first
    List<CheckIn> findByUserIdOrderByCheckedInAtDesc(Long userId);

    // 某使用者某段時間的打卡，新的在前 / A user's check-ins in a time range, newest first
    List<CheckIn> findByUserIdAndCheckedInAtGreaterThanEqualAndCheckedInAtLessThanOrderByCheckedInAtDesc(
            Long userId, LocalDateTime from, LocalDateTime to);

    // 某使用者在某地點打過幾次卡 / How many times a user checked in at a place
    long countByUserIdAndPlace_Id(Long userId, Long placeId);

    // 最近一次有定位的打卡（防作弊：檢查移動速度）/ Latest located check-in (anti-cheat speed check)
    Optional<CheckIn> findFirstByUserIdAndMethodNotOrderByCheckedInAtDesc(Long userId, CheckInMethod method);

    // 這位使用者用過同一個拍攝時間的照片 / This user already used a photo taken at the same time
    boolean existsByUserIdAndMethodAndCheckedInAt(Long userId, CheckInMethod method, LocalDateTime checkedInAt);

    // 任何人用過同時間、同座標的照片（別人傳來的同一張）/ Anyone used a photo with the same time and position (a shared photo)
    boolean existsByMethodAndCheckedInAtAndLatitudeAndLongitude(
            CheckInMethod method, LocalDateTime checkedInAt, Double latitude, Double longitude);

    // 已點亮的地點 id（打過卡的地點，補登也算）/ Ids of lit places (any check-in, backfills included)
    @Query("select distinct c.place.id from CheckIn c where c.userId = :userId")
    List<Long> findLitPlaceIds(@Param("userId") Long userId);
}

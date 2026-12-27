package com.sportmap.admin;

import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.sportmap.checkin.CheckIn;

/**
 * 後台讀寫打卡資料表用的查詢（只放在 admin 資料夾，不改第 3 份的 checkin 程式）。
 * Queries the back office runs on the check-ins table, kept in admin so share 3's checkin code is untouched.
 */
public interface AdminCheckInQueries extends Repository<CheckIn, Long> {

    /**
     * 每個地點的累積打卡數（補登也算），回傳 [地點 id, 次數]。
     * Check-ins per place (backfills included), as [place id, count] rows.
     */
    @Query("select c.place.id, count(c) from CheckIn c group by c.place.id")
    List<Object[]> countByPlace();

    /**
     * 有定位的打卡（GPS、照片），依使用者和時間排序，給可疑打卡偵測用。
     * Located check-ins (GPS and photo) ordered by user and time, for the suspicious check-in scan.
     */
    @Query("select c from CheckIn c join fetch c.place "
            + "where c.method <> com.sportmap.checkin.CheckInMethod.MANUAL order by c.userId, c.checkedInAt, c.id")
    List<CheckIn> findLocatedOrdered();

    @Query("select c from CheckIn c join fetch c.place where c.id in :ids")
    List<CheckIn> findAllByIds(@Param("ids") List<Long> ids);

    /**
     * 改打卡的驗證狀態：駁回改成補登（false），復原改回已驗證（true）。
     * Changes a check-in's verified flag: reject turns it into a backfill (false), undo restores it (true).
     */
    @Modifying(clearAutomatically = true)
    @Query("update CheckIn c set c.verified = :verified where c.id = :id")
    int setVerified(@Param("id") long id, @Param("verified") boolean verified);
}

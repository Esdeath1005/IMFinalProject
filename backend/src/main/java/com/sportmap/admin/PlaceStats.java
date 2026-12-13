package com.sportmap.admin;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.sportmap.place.Place;

/**
 * 數據總覽用的地點統計，全部用 SQL（JPQL group by）從 places 表算出來。
 * 放在 admin 是因為只有後台用；地點表本身屬於第 2 份（place 資料夾）。
 *
 * Place statistics for the admin overview, all computed with SQL (JPQL group by) from the places table.
 * Lives in admin because only the back office uses it; the places table itself belongs to share 2 (place).
 */
public interface PlaceStats extends Repository<Place, Long> {

    // 每種狀態有幾個地點（status 為 null 的舊資料會是 null 那一組）/ Places per status (old rows group under null)
    @Query("select p.status, count(p) from Place p group by p.status")
    List<Object[]> countByStatus();

    // 上架中的地點，每種運動有幾個 / Listed places per sport
    @Query("""
            select p.sportType, count(p) from Place p
            where p.status is null or p.status = com.sportmap.place.PlaceStatus.LISTED
            group by p.sportType
            """)
    List<Object[]> countListedBySport();

    // 有上架地點的縣市數 / Number of counties with at least one listed place
    @Query("""
            select count(distinct p.county) from Place p
            where p.status is null or p.status = com.sportmap.place.PlaceStatus.LISTED
            """)
    long countListedCounties();
}

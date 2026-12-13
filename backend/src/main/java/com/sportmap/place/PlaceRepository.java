package com.sportmap.place;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 地點資料表的存取介面，Spring 會自動產生實作。
 * Data access for places; Spring generates the implementation.
 */
public interface PlaceRepository extends JpaRepository<Place, Long> {

    // 依名稱查詢（給 PlaceSeeder 避免重複）/ Find by exact name (lets PlaceSeeder skip duplicates)
    List<Place> findByName(String name);

    /**
     * 搜尋地點：三個條件都可以不給（null 代表不限）。q 會比對名稱、縣市、鄉鎮的部分文字。
     * Search places; every condition is optional (null = any). q matches part of the name, county or township.
     * 只回傳上架中的地點（下架、待審核的不給 App）/ Only listed places (hidden and pending ones are not sent to the app).
     */
    @Query("""
            select p from Place p
            where (p.status is null or p.status = com.sportmap.place.PlaceStatus.LISTED)
              and (:sport is null or p.sportType = :sport)
              and (:county is null or p.county = :county)
              and (:q is null or p.name like concat('%', :q, '%')
                             or p.county like concat('%', :q, '%')
                             or p.township like concat('%', :q, '%'))
            order by p.id
            """)
    List<Place> search(@Param("sport") SportType sport, @Param("county") String county, @Param("q") String q);

    /**
     * 管理後台的搜尋：包含下架和待審核的地點，可以再依狀態篩選（status 為 null 代表不限）。
     * Admin search: includes hidden and pending places and can filter by status (null status = any).
     */
    @Query("""
            select p from Place p
            where (:sport is null or p.sportType = :sport)
              and (:status is null
                   or p.status = :status
                   or (p.status is null and :status = com.sportmap.place.PlaceStatus.LISTED))
              and (:q is null or p.name like concat('%', :q, '%')
                             or p.county like concat('%', :q, '%')
                             or p.township like concat('%', :q, '%'))
            order by p.id
            """)
    List<Place> adminSearch(@Param("sport") SportType sport, @Param("status") PlaceStatus status, @Param("q") String q);

    // 每個縣市上架中的地點數 / Number of listed places in each county
    @Query("""
            select new com.sportmap.place.CountyCount(p.county, count(p)) from Place p
            where p.status is null or p.status = com.sportmap.place.PlaceStatus.LISTED
            group by p.county order by count(p) desc, p.county
            """)
    List<CountyCount> countByCounty();
}

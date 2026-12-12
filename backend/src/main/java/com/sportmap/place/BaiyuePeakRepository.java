package com.sportmap.place;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 百岳資料表的存取介面 / Data access for the 100 peaks.
 */
public interface BaiyuePeakRepository extends JpaRepository<BaiyuePeak, Integer> {

    List<BaiyuePeak> findAllByOrderByRankAsc();
}

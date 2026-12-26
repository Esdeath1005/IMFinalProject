package com.sportmap.place;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 沿途海拔的資料庫存取 / Database access for points along hiking routes.
 */
public interface ProfilePointRepository extends JpaRepository<ProfilePoint, Long> {

    /** 某個地點的沿途海拔，從登山口開始 / A place's points from the trailhead up */
    List<ProfilePoint> findByPlaceIdOrderBySeq(Long placeId);
}

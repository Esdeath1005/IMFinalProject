package com.sportmap.gamification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 集章冊上的一個章（功能 #17）：某人第一次在某個縣市打卡。補登也算。對應資料表 stamps。
 * One stamp in the stamp book (feature #17): someone's first check-in in a county. Backfilled check-ins count too.
 * Maps to the stamps table.
 */
@Entity
@Table(name = "stamps")
public class Stamp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // 縣市全名，例如「台北市」/ Full county name, e.g. 台北市
    @Column(nullable = false, length = 20)
    private String county;

    // 蓋章的那次打卡在哪個地點 / Place of the check-in that earned the stamp
    private Long placeId;

    @Column(length = 100)
    private String placeName;

    @Column(nullable = false)
    private LocalDateTime stampedAt;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Stamp() {
    }

    public Stamp(Long userId, String county, Long placeId, String placeName, LocalDateTime stampedAt) {
        this.userId = userId;
        this.county = county;
        this.placeId = placeId;
        this.placeName = placeName;
        this.stampedAt = stampedAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getCounty() { return county; }
    public Long getPlaceId() { return placeId; }
    public String getPlaceName() { return placeName; }
    public LocalDateTime getStampedAt() { return stampedAt; }
}

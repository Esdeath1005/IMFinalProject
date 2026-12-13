package com.sportmap.stats;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 【暫時】示範打卡，讓統計和成就在第 3 份的 checkins 做好之前就能展示。之後整個刪掉（見 CheckinSource）。
 * 對應資料表 sample_checkins。
 *
 * [Temporary] Sample check-ins so statistics and achievements can be shown before share 3's checkins exist.
 * Delete it once they do (see CheckinSource). Maps to the sample_checkins table.
 */
@Entity
@Table(name = "sample_checkins")
public class SampleCheckin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 誰打的卡 / Who checked in
    @Column(nullable = false)
    private Long userId;

    // 哪個地點（places.id）/ Which place (places.id)
    @Column(nullable = false)
    private Long placeId;

    // 開始運動的時間 / When the activity started
    @Column(nullable = false)
    private LocalDateTime checkedInAt;

    // 距離、爬升、分鐘數；null 就用地點資料估算（CheckinRecord.of）/ null = estimated from the place (CheckinRecord.of)
    private Double distanceKm;
    private Integer climbM;
    private Integer minutes;

    // true＝已驗證，false＝補登 / true = verified, false = backfilled
    @Column(nullable = false)
    private boolean verified;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected SampleCheckin() {
    }

    public SampleCheckin(Long userId, Long placeId, LocalDateTime checkedInAt, Double distanceKm, Integer climbM,
                         Integer minutes, boolean verified) {
        this.userId = userId;
        this.placeId = placeId;
        this.checkedInAt = checkedInAt;
        this.distanceKm = distanceKm;
        this.climbM = climbM;
        this.minutes = minutes;
        this.verified = verified;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getPlaceId() { return placeId; }
    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public Double getDistanceKm() { return distanceKm; }
    public Integer getClimbM() { return climbM; }
    public Integer getMinutes() { return minutes; }
    public boolean isVerified() { return verified; }
}

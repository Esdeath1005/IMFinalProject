package com.sportmap.checkin;

import java.time.LocalDateTime;

import com.sportmap.place.Place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 一次打卡紀錄 / One check-in record.
 * 對應資料表 checkins；第 4 份（統計、成就）、第 5 份（排行榜）、第 6 份（匯入）都會讀這張表。
 * Maps to the checkins table; shares 4 (stats, badges), 5 (leaderboard) and 6 (imports) read it too.
 */
@Entity
@Table(name = "checkins")
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 打卡的使用者；登入功能（第 1 份）完成前固定是示範使用者 1
    // Who checked in; fixed to demo user 1 until login (share 1) is ready
    @Column(name = "user_id", nullable = false)
    private Long userId;

    // 打卡的地點 / The place checked in at
    @ManyToOne(optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    // 打卡方式 / Check-in method
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CheckInMethod method;

    // true = 已驗證（列入排行榜）、false = 補登 / true = verified (ranks), false = backfill
    @Column(nullable = false)
    private boolean verified;

    // 打卡位置（手動補登時是空的）/ Check-in position (empty for manual backfills)
    private Double latitude;
    private Double longitude;

    // GPS 定位精準度（公尺）/ GPS accuracy in meters
    @Column(name = "accuracy_m")
    private Double accuracyM;

    // 與地點的距離（公尺），由後端計算 / Distance to the place in meters, computed by the backend
    @Column(name = "distance_m")
    private Integer distanceM;

    // 第幾次造訪這個地點（完成畫面的「第 N 次造訪」）/ Visit number at this place ("visit N" on the done screen)
    @Column(name = "visit_number", nullable = false)
    private int visitNumber;

    // 打卡時間：GPS 是現在，照片是拍攝時間，手動是使用者填的日期
    // When it happened: now for GPS, the photo time for PHOTO, the chosen date for MANUAL
    @Column(name = "checked_in_at", nullable = false)
    private LocalDateTime checkedInAt;

    // 資料建立時間 / When the record was saved
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected CheckIn() {
    }

    public CheckIn(Long userId, Place place, CheckInMethod method, boolean verified,
                   Double latitude, Double longitude, Double accuracyM, Integer distanceM,
                   int visitNumber, LocalDateTime checkedInAt, LocalDateTime createdAt) {
        this.userId = userId;
        this.place = place;
        this.method = method;
        this.verified = verified;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyM = accuracyM;
        this.distanceM = distanceM;
        this.visitNumber = visitNumber;
        this.checkedInAt = checkedInAt;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Place getPlace() { return place; }
    public CheckInMethod getMethod() { return method; }
    public boolean isVerified() { return verified; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Double getAccuracyM() { return accuracyM; }
    public Integer getDistanceM() { return distanceM; }
    public int getVisitNumber() { return visitNumber; }
    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

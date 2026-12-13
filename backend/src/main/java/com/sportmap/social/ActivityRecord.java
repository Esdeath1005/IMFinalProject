package com.sportmap.social;

import java.time.LocalDateTime;

import com.sportmap.place.SportType;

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
 * 一筆運動紀錄（排行榜與團體挑戰的資料來源）。對應資料表 activity_records。
 * 第 3 份的 checkins 資料表完成後，排行榜改成讀 checkins，這張表就可以拿掉；欄位是照打卡規則設計的。
 *
 * One activity record, the source for the leaderboard and group challenges. Maps to activity_records.
 * Once share 3 finishes the checkins table, read checkins instead; the columns follow the check-in rules.
 */
@Entity
@Table(name = "activity_records")
public class ActivityRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    // 地點（對應 places.id）與冗餘的名稱、縣市，方便統計 / Place id plus copied name and county for statistics
    @Column(nullable = false)
    public Long placeId;

    @Column(nullable = false, length = 100)
    public String placeName;

    @Column(nullable = false, length = 20)
    public String county;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public SportType sportType;

    // 距離（公里）/ Distance in km
    @Column(nullable = false)
    public double distanceKm;

    // 什麼時候完成 / When it happened
    @Column(nullable = false)
    public LocalDateTime occurredAt;

    // 是否已驗證：GPS、照片、Strava／Garmin 匯入才算；手動補登是 false，不列入排行榜
    // Verified by GPS, photo or Strava/Garmin import; manual back-fill is false and never ranked
    @Column(nullable = false)
    public boolean verified;

    // 驗證方式：GPS、PHOTO、STRAVA、GARMIN、MANUAL / Verification method
    @Column(nullable = false, length = 10)
    public String method;

    // 示範資料（每次啟動會重新產生，日期跟著今天走）/ Seeded demo row, regenerated on every start
    @Column(nullable = false)
    public boolean seed;

    protected ActivityRecord() {
    }

    public ActivityRecord(Member member, Long placeId, String placeName, String county, SportType sportType,
                          double distanceKm, LocalDateTime occurredAt, boolean verified, String method, boolean seed) {
        this.member = member;
        this.placeId = placeId;
        this.placeName = placeName;
        this.county = county;
        this.sportType = sportType;
        this.distanceKm = distanceKm;
        this.occurredAt = occurredAt;
        this.verified = verified;
        this.method = method;
        this.seed = seed;
    }
}

package com.sportmap.trip;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.sportmap.place.SportType;

/**
 * 一個行程 / One trip.
 * 對應資料表 trips / Maps to the trips table.
 */
@Entity
@Table(name = "trips")
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 行程是誰的（登入完成前都是示範使用者 1）/ Owner (demo user 1 until sign-in exists)
    @Column(nullable = false)
    private Long userId;

    // 去哪個地點（places.id）/ Destination place (places.id)
    @Column(nullable = false)
    private Long placeId;

    // 行程名稱，例如「合歡山主峰 雪季二訪」/ Trip title
    @Column(nullable = false, length = 60)
    private String title;

    // 出發時間 / Start time
    @Column(nullable = false)
    private LocalDateTime startAt;

    // 來回距離（公里）與爬升（公尺）/ Round-trip distance in km and climb in meters
    private double distanceKm;
    private int climbM;

    // 預計休息分鐘數 / Planned rest in minutes
    private int restMinutes;

    // 水上活動自己填的活動時間（分鐘），其他運動是 null / Activity minutes entered for water sports, otherwise null
    private Integer durationMinutes;

    // 預計結束時間＝出發＋依運動估算的時間＋休息，由後端計算 / Planned return = start + estimate for the sport + rest
    @Column(nullable = false)
    private LocalDateTime returnAt;

    // 同行人名字，用「、」分隔 / Companion names separated by 、
    @Column(length = 200)
    private String companions;

    // 裝備：已準備幾項／共幾項 / Gear: items packed / total items
    private int gearPacked;
    private int gearTotal;
    // 勾了哪幾項（清單的索引，用逗號分隔，例如 "0,1,2,5"）/ Which items are packed (list indexes, e.g. "0,1,2,5")
    @Column(length = 100)
    private String gearItems;

    // 緊急聯絡人（存在行程裡）/ Emergency contact, stored with the trip
    @Column(length = 20)
    private String contactName;
    @Column(length = 20)
    private String contactPhone;
    // 聯絡人如果是 App 好友，就是他的使用者 id，逾時會收到 App 通知；不是好友就是 null
    // The contact's user id when they are an app friend (they get an in-app alert); null otherwise
    private Long contactUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TripStatus status = TripStatus.PLANNED;

    // 狀態改變的時間 / When the status changed
    private LocalDateTime startedAt;
    private LocalDateTime overdueAt;
    private LocalDateTime notifiedAt;
    private LocalDateTime finishedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Trip() {
    }

    public Trip(Long userId, Long placeId, SportType sport, String title, LocalDateTime startAt, double distanceKm,
                int climbM, int restMinutes, Integer durationMinutes, String companions, int gearPacked, int gearTotal) {
        this.userId = userId;
        this.placeId = placeId;
        this.title = title;
        this.startAt = startAt;
        this.distanceKm = distanceKm;
        this.climbM = climbM;
        this.restMinutes = restMinutes;
        this.durationMinutes = durationMinutes;
        this.companions = companions;
        this.gearPacked = gearPacked;
        this.gearTotal = gearTotal;
        this.returnAt = startAt.plusMinutes(TripTimes.estimateMinutes(sport, distanceKm, climbM, durationMinutes) + restMinutes);
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getPlaceId() { return placeId; }
    public String getTitle() { return title; }
    public LocalDateTime getStartAt() { return startAt; }
    public double getDistanceKm() { return distanceKm; }
    public int getClimbM() { return climbM; }
    public int getRestMinutes() { return restMinutes; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public LocalDateTime getReturnAt() { return returnAt; }
    public String getCompanions() { return companions; }
    public int getGearPacked() { return gearPacked; }
    public int getGearTotal() { return gearTotal; }
    public String getGearItems() { return gearItems; }

    public Trip withGearItems(String gearItems) {
        this.gearItems = gearItems;
        return this;
    }

    /**
     * 修改還沒出發的行程，重算預計下山時間。規則（只能改規劃中的）在 TripController。
     * Change a trip that has not started, recomputing the return time. TripController checks it is still planned.
     */
    void updatePlan(Long placeId, SportType sport, String title, LocalDateTime startAt, double distanceKm, int climbM,
                    int restMinutes, Integer durationMinutes, String companions, int gearPacked, int gearTotal) {
        this.placeId = placeId;
        this.title = title;
        this.startAt = startAt;
        this.distanceKm = distanceKm;
        this.climbM = climbM;
        this.restMinutes = restMinutes;
        this.durationMinutes = durationMinutes;
        this.companions = companions;
        this.gearPacked = gearPacked;
        this.gearTotal = gearTotal;
        this.returnAt = startAt.plusMinutes(TripTimes.estimateMinutes(sport, distanceKm, climbM, durationMinutes) + restMinutes);
    }
    public TripStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public String getContactName() { return contactName; }
    public String getContactPhone() { return contactPhone; }
    public Long getContactUserId() { return contactUserId; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getOverdueAt() { return overdueAt; }
    public LocalDateTime getNotifiedAt() { return notifiedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }

    public void setStatus(TripStatus status) { this.status = status; }

    public Trip withContact(String name, String phone, Long userId) {
        this.contactName = name;
        this.contactPhone = phone;
        this.contactUserId = userId;
        return this;
    }

    // ===== 狀態變化，規則寫在 TripSafetyService / Status changes; the rules live in TripSafetyService =====

    /** 出發：出發時間改成現在，預計下山時間跟著平移 / Start now; the planned return moves by the same amount */
    void start(LocalDateTime now) {
        long plannedMinutes = java.time.Duration.between(startAt, returnAt).toMinutes();
        this.startAt = now;
        this.returnAt = now.plusMinutes(plannedMinutes);
        this.startedAt = now;
        this.status = TripStatus.ACTIVE;
    }

    void markOverdue(LocalDateTime now) {
        this.overdueAt = now;
        this.status = TripStatus.OVERDUE;
    }

    void markNotified(LocalDateTime now) {
        this.notifiedAt = now;
        this.status = TripStatus.NOTIFIED;
    }

    /** 延長：預計下山時間改成現在＋分鐘數，回到行進中 / Extend: return at now + minutes, back to active */
    void extend(LocalDateTime now, int minutes) {
        this.returnAt = now.plusMinutes(minutes);
        this.overdueAt = null;
        this.status = TripStatus.ACTIVE;
    }

    void finish(LocalDateTime now) {
        this.finishedAt = now;
        this.status = TripStatus.DONE;
    }

    /** 示範用：把預計下山時間改到指定時間 / Demo only: move the planned return time */
    void moveReturnTo(LocalDateTime when) {
        this.returnAt = when;
    }
}

package com.sportmap.wish;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sportmap.checkin.CheckIn;
import com.sportmap.place.Place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 一個願望：想在某年（某月）去某個地點。同一個人、同一年、同一個地點只能有一個。
 * One wish: a place to visit in a year (and month). One per user, place and year.
 */
@Entity
@Table(name = "wishes", uniqueConstraints = @UniqueConstraint(
        name = "uk_wishes_user_place_year", columnNames = {"user_id", "place_id", "target_year"}))
public class Wish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @Column(name = "target_year", nullable = false)
    private int targetYear;

    // 1～12；null = 還沒排月份 / 1-12; null = no month chosen yet
    @Column(name = "target_month")
    private Integer targetMonth;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // 實現的時間（那次打卡的時間）；null = 還沒去 / When fulfilled (that check-in's time); null = not visited yet
    @Column(name = "fulfilled_at")
    private LocalDateTime fulfilledAt;

    // 讓願望實現的那次打卡；只存 id，打卡被刪掉時願望會變回還沒去
    // The check-in that fulfilled it; only the id is stored, so a deleted check-in reopens the wish
    @Column(name = "fulfilled_check_in_id")
    private Long fulfilledCheckInId;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Wish() {
    }

    public Wish(Long userId, Place place, int targetYear, Integer targetMonth, String note, LocalDateTime createdAt) {
        this.userId = userId;
        this.place = place;
        this.targetYear = targetYear;
        this.targetMonth = targetMonth;
        this.note = note;
        this.createdAt = createdAt;
    }

    public void update(int targetYear, Integer targetMonth, String note) {
        this.targetYear = targetYear;
        this.targetMonth = targetMonth;
        this.note = note;
    }

    public void fulfill(CheckIn checkIn) {
        this.fulfilledAt = checkIn.getCheckedInAt();
        this.fulfilledCheckInId = checkIn.getId();
    }

    public void reopen() {
        this.fulfilledAt = null;
        this.fulfilledCheckInId = null;
    }

    public boolean isFulfilled() {
        return fulfilledCheckInId != null;
    }

    /**
     * 時間過了還沒去：有排月份看月份，沒排月份看年份。
     * Past its time without a visit: judged by the month when set, otherwise by the year.
     */
    public boolean isOverdue(LocalDate today) {
        return !isFulfilled() && isPast(targetYear, targetMonth, today);
    }

    /** 這個年月已經過去了嗎（這個月本身不算）/ Whether the year and month are over (the current month is not) */
    static boolean isPast(int year, Integer month, LocalDate today) {
        return year < today.getYear()
                || (year == today.getYear() && month != null && month < today.getMonthValue());
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Place getPlace() { return place; }
    public int getTargetYear() { return targetYear; }
    public Integer getTargetMonth() { return targetMonth; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getFulfilledAt() { return fulfilledAt; }
    public Long getFulfilledCheckInId() { return fulfilledCheckInId; }
}

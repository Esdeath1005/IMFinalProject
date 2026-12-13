package com.sportmap.footprint;

import java.time.LocalDateTime;

import com.sportmap.checkin.CheckIn;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * 一篇日誌，每次打卡最多一篇 / A journal; at most one per check-in.
 * 對應資料表 journals / Maps to the journals table.
 */
@Entity
@Table(name = "journals")
public class Journal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 這篇日誌屬於哪次打卡 / The check-in this journal belongs to
    @OneToOne(optional = false)
    @JoinColumn(name = "checkin_id", nullable = false, unique = true)
    private CheckIn checkIn;

    // 標題、心得（沒寫是 null）/ Title and note (null when empty)
    @Column(length = 100)
    private String title;

    @Column(length = 2000)
    private String note;

    // 標籤：天氣、心情、難度感受（沒選是 null）/ Tags: weather, mood, difficulty (null when not chosen)
    @Column(length = 20)
    private String weather;

    @Column(length = 20)
    private String mood;

    @Column(length = 20)
    private String difficulty;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Journal() {
    }

    public Journal(CheckIn checkIn) {
        this.checkIn = checkIn;
    }

    // 用新內容覆蓋 / Replace the contents
    public void update(String title, String note, String weather, String mood, String difficulty, LocalDateTime now) {
        this.title = title;
        this.note = note;
        this.weather = weather;
        this.mood = mood;
        this.difficulty = difficulty;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public CheckIn getCheckIn() { return checkIn; }
    public String getTitle() { return title; }
    public String getNote() { return note; }
    public String getWeather() { return weather; }
    public String getMood() { return mood; }
    public String getDifficulty() { return difficulty; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}

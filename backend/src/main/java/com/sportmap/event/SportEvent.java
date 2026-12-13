package com.sportmap.event;

import java.time.LocalDate;
import java.time.LocalTime;

import com.sportmap.place.SportType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 一場賽事。資料表叫 sport_events，避開 MySQL 的 EVENT 關鍵字。
 * 目前的賽事都是示範用的虛構活動，畫面上會標「示範資料」。
 *
 * One sports event. The table is sport_events to stay clear of MySQL's EVENT keyword.
 * All seeded events are made up for the demo and are labeled 示範資料 on screen.
 */
@Entity
@Table(name = "sport_events")
public class SportEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 60)
    public String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public SportType sportType;

    @Column(nullable = false, length = 20)
    public String county;

    // 比賽日與起跑時間 / Race day and start time
    @Column(nullable = false)
    public LocalDate eventDate;

    @Column(nullable = false)
    public LocalTime startTime;

    // 地點說明 / Venue description
    @Column(nullable = false, length = 100)
    public String venue;

    // 報名開始與截止日 / Registration window
    @Column(nullable = false)
    public LocalDate registrationOpens;

    @Column(nullable = false)
    public LocalDate registrationCloses;

    // 名額與已報名人數 / Quota and number registered
    @Column(nullable = false)
    public int quota;

    @Column(nullable = false)
    public int registered;

    @Column(nullable = false, length = 60)
    public String organizer;

    // 完賽點亮的徽章名稱 / Finisher badge name
    @Column(nullable = false, length = 40)
    public String finisherBadge;

    protected SportEvent() {
    }

    public SportEvent(String name, SportType sportType, String county, LocalDate eventDate, LocalTime startTime,
                      String venue, LocalDate registrationOpens, LocalDate registrationCloses, int quota,
                      int registered, String finisherBadge) {
        this.name = name;
        this.sportType = sportType;
        this.county = county;
        this.eventDate = eventDate;
        this.startTime = startTime;
        this.venue = venue;
        this.registrationOpens = registrationOpens;
        this.registrationCloses = registrationCloses;
        this.quota = quota;
        this.registered = registered;
        this.organizer = "示範用賽事，非真實活動";
        this.finisherBadge = finisherBadge;
    }
}

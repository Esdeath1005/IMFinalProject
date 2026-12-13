package com.sportmap.event;

import java.time.LocalDateTime;

import com.sportmap.social.Member;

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
 * 完賽點亮紀錄（一人一場一次）。對應資料表 event_finishes。
 * A finisher record, once per member per event. Maps to event_finishes.
 */
@Entity
@Table(name = "event_finishes", uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "member_id"}))
public class EventFinish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id")
    public SportEvent event;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    @ManyToOne(optional = false)
    @JoinColumn(name = "division_id")
    public EventDivision division;

    // 完賽成績，例如 1:52:08 / Finish time
    @Column(nullable = false, length = 10)
    public String finishTime;

    // 驗證方式：GPS（終點 200 m 內）或 STRAVA、GARMIN 匯入 / Verification method
    @Column(nullable = false, length = 10)
    public String method;

    @Column(nullable = false)
    public LocalDateTime finishedAt;

    protected EventFinish() {
    }

    public EventFinish(SportEvent event, Member member, EventDivision division, String finishTime, String method) {
        this.event = event;
        this.member = member;
        this.division = division;
        this.finishTime = finishTime;
        this.method = method;
        this.finishedAt = LocalDateTime.now();
    }
}

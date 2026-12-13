package com.sportmap.event;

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
 * 收藏的賽事與提醒設定。對應資料表 event_bookmarks。
 * A bookmarked event and its reminder settings. Maps to event_bookmarks.
 */
@Entity
@Table(name = "event_bookmarks", uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "member_id"}))
public class EventBookmark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id")
    public SportEvent event;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    // 報名截止前 3 天提醒 / Remind 3 days before registration closes
    @Column(nullable = false)
    public boolean remindDeadline = true;

    // 賽前一天提醒（含天氣）/ Remind the day before the race, with weather
    @Column(nullable = false)
    public boolean remindDayBefore = true;

    protected EventBookmark() {
    }

    public EventBookmark(SportEvent event, Member member) {
        this.event = event;
        this.member = member;
    }
}

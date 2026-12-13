package com.sportmap.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 賽事組別，例如 21K、10K。對應資料表 event_divisions。
 * An event division such as 21K or 10K. Maps to event_divisions.
 */
@Entity
@Table(name = "event_divisions")
public class EventDivision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id")
    public SportEvent event;

    // 組別名稱 / Division name
    @Column(nullable = false, length = 20)
    public String name;

    // 報名費（新台幣）/ Entry fee in NTD
    @Column(nullable = false)
    public int fee;

    // 說明，例如「關門時間 3 小時 30 分」/ Note such as the cut-off time
    @Column(nullable = false, length = 40)
    public String note;

    // 示範完賽成績 / Demo finish time shown after finishing
    @Column(nullable = false, length = 10)
    public String demoFinishTime;

    // 排序 / Display order
    @Column(nullable = false)
    public int sortOrder;

    protected EventDivision() {
    }

    public EventDivision(SportEvent event, String name, int fee, String note, String demoFinishTime, int sortOrder) {
        this.event = event;
        this.name = name;
        this.fee = fee;
        this.note = note;
        this.demoFinishTime = demoFinishTime;
        this.sortOrder = sortOrder;
    }
}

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
 * 揪團。資料表叫 group_ups，因為 groups 是 MySQL 8 的保留字。
 * A group-up. The table is group_ups because "groups" is a reserved word in MySQL 8.
 */
@Entity
@Table(name = "group_ups")
public class GroupUp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public SportType sportType;

    @Column(nullable = false, length = 60)
    public String title;

    // 集合時間 / Meeting time
    @Column(nullable = false)
    public LocalDateTime startAt;

    // 結束說明，例如「約 09:00 下山」/ End note
    @Column(length = 40)
    public String endNote;

    @Column(nullable = false, length = 60)
    public String meetingPoint;

    // 難度，例如「新手友善」/ Level label
    @Column(nullable = false, length = 20)
    public String level;

    // 難度補充，例如「爬升約 450 m」/ Level detail
    @Column(length = 40)
    public String levelNote;

    // 路線說明 / Route description
    @Column(length = 100)
    public String route;

    // 打卡地點名稱（可點亮地圖）/ Check-in place name
    @Column(length = 100)
    public String placeName;

    // 注意事項／說明 / Notes from the host
    @Column(length = 300)
    public String description;

    // 誰可以看到：好友、我的社團、所有人 / Visibility
    @Column(nullable = false, length = 10)
    public String scope;

    @Column(nullable = false)
    public int maxMembers;

    // 標的主題包代碼（例如 friends），可以不標 / Theme pack code such as friends; optional
    @Column(name = "pack_code", length = 15)
    public String packCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "host_id")
    public Member host;

    @Column(nullable = false)
    public LocalDateTime createdAt;

    protected GroupUp() {
    }

    public GroupUp(SportType sportType, String title, LocalDateTime startAt, String meetingPoint, String level,
                   int maxMembers, Member host, String scope) {
        this.sportType = sportType;
        this.title = title;
        this.startAt = startAt;
        this.meetingPoint = meetingPoint;
        this.level = level;
        this.maxMembers = maxMembers;
        this.host = host;
        this.scope = scope;
        this.createdAt = LocalDateTime.now();
    }
}

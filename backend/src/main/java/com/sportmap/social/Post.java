package com.sportmap.social;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 一則動態。對應資料表 posts。
 * One feed post. Maps to the posts table.
 */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "author_id")
    public Member author;

    // 動作，例如「點亮了 玉山主峰」，一般貼文是空的 / Action such as 點亮了 玉山主峰; empty for a plain post
    @Column(nullable = false, length = 100)
    public String action;

    // 時間後面的說明，例如「GPS 已驗證」/ Note after the time, e.g. GPS 已驗證
    @Column(length = 30)
    public String note;

    // 內文 / Body text
    @Column(nullable = false, length = 500)
    public String body;

    // 附件：NONE、PHOTO_PEAK、PHOTO_SEA、BADGE、GROUP / Attachment type
    @Column(nullable = false, length = 12)
    public String attachment;

    // 徽章附件的名稱與說明 / Badge attachment title and note
    @Column(length = 30)
    public String badgeName;

    @Column(length = 50)
    public String badgeNote;

    // 揪團附件 / Group-up attachment
    @ManyToOne
    @JoinColumn(name = "group_up_id")
    public GroupUp groupUp;

    @Column(nullable = false)
    public LocalDateTime createdAt;

    // 示範打卡產生的動態，「重設示範資料」時會刪掉 / Created by a demo check-in; removed by the demo reset
    @Column(nullable = false)
    public boolean demo;

    protected Post() {
    }

    public Post(Member author, String action, String note, String body, String attachment, LocalDateTime createdAt) {
        this.author = author;
        this.action = action;
        this.note = note;
        this.body = body;
        this.attachment = attachment;
        this.createdAt = createdAt;
    }
}

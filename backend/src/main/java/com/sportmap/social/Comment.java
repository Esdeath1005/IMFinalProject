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
 * 留言，可以留在動態或揪團上（兩者擇一）。對應資料表 comments。
 * A comment on either a post or a group-up (exactly one of them). Maps to the comments table.
 */
@Entity
@Table(name = "comments")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne
    @JoinColumn(name = "post_id")
    public Post post;

    @ManyToOne
    @JoinColumn(name = "group_up_id")
    public GroupUp groupUp;

    @ManyToOne(optional = false)
    @JoinColumn(name = "author_id")
    public Member author;

    @Column(nullable = false, length = 300)
    public String body;

    @Column(nullable = false)
    public LocalDateTime createdAt;

    protected Comment() {
    }

    public Comment(Post post, GroupUp groupUp, Member author, String body, LocalDateTime createdAt) {
        this.post = post;
        this.groupUp = groupUp;
        this.author = author;
        this.body = body;
        this.createdAt = createdAt;
    }
}

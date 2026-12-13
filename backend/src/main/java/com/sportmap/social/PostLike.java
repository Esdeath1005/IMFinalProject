package com.sportmap.social;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 動態的「加油」（按讚），一人一則只能一次。對應資料表 likes。
 * A cheer (like) on a post, once per member. Maps to the likes table.
 */
@Entity
@Table(name = "likes", uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "member_id"}))
public class PostLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "post_id")
    public Post post;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    protected PostLike() {
    }

    public PostLike(Post post, Member member) {
        this.post = post;
        this.member = member;
    }
}

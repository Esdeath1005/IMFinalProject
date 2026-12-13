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
 * 好友關係（單向一筆：member 的好友是 friend）。對應資料表 friendships。
 * A friendship row: friend is in member's friend circle. Maps to the friendships table.
 */
@Entity
@Table(name = "friendships", uniqueConstraints = @UniqueConstraint(columnNames = {"member_id", "friend_id"}))
public class Friendship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    @ManyToOne(optional = false)
    @JoinColumn(name = "friend_id")
    public Member friend;

    protected Friendship() {
    }

    public Friendship(Member member, Member friend) {
        this.member = member;
        this.friend = friend;
    }
}

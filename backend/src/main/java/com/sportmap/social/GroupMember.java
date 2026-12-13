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
import jakarta.persistence.UniqueConstraint;

/**
 * 揪團的報名成員（發起人也算一位）。對應資料表 group_members。
 * A member signed up for a group-up (the host counts too). Maps to group_members.
 */
@Entity
@Table(name = "group_members", uniqueConstraints = @UniqueConstraint(columnNames = {"group_up_id", "member_id"}))
public class GroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "group_up_id")
    public GroupUp groupUp;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    @Column(nullable = false)
    public LocalDateTime joinedAt;

    protected GroupMember() {
    }

    public GroupMember(GroupUp groupUp, Member member) {
        this.groupUp = groupUp;
        this.member = member;
        this.joinedAt = LocalDateTime.now();
    }
}

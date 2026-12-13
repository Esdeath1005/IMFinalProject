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
 * 參加團體挑戰的成員。對應資料表 challenge_members。
 * A member taking part in a group challenge. Maps to challenge_members.
 */
@Entity
@Table(name = "challenge_members", uniqueConstraints = @UniqueConstraint(columnNames = {"challenge_id", "member_id"}))
public class ChallengeMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "challenge_id")
    public Challenge challenge;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id")
    public Member member;

    protected ChallengeMember() {
    }

    public ChallengeMember(Challenge challenge, Member member) {
        this.challenge = challenge;
        this.member = member;
    }
}

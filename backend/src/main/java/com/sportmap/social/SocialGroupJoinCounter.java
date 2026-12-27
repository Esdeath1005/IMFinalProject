package com.sportmap.social;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.goal.GroupJoinCounter;

/**
 * 主題包任務「參加幾次揪團」（GROUP_JOIN）的計算，給第 1 份用。
 * 規格：報名了，而且集合時間已經過了才算；since 之後的集合才算。
 *
 * Counts "group-ups joined" (GROUP_JOIN) for share 1's theme-pack tasks: signed up, and the meeting time has
 * passed; only meetings after `since` count.
 */
@Component
public class SocialGroupJoinCounter implements GroupJoinCounter {

    // 和主題包的開始時間用同一個時區 / Same time zone as the packs' start times
    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final MemberRepository memberRepository;
    private final GroupMemberRepository groupMemberRepository;

    public SocialGroupJoinCounter(MemberRepository memberRepository, GroupMemberRepository groupMemberRepository) {
        this.memberRepository = memberRepository;
        this.groupMemberRepository = groupMemberRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public int joinedSince(long userId, LocalDateTime since) {
        return memberRepository.findByUserId(userId)
                .map(m -> (int) groupMemberRepository.countJoined(m,
                        since == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : since, LocalDateTime.now(TAIPEI)))
                .orElse(0);
    }
}

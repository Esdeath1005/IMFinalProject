package com.sportmap.social;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 主題包任務「參加幾次揪團」（GROUP_JOIN）的計算，給第 1 份用。
 * 規格：報名了，而且集合時間已經過了才算；since 之後的集合才算。
 *
 * 第 1 份在 goal/ 定義介面 GroupJoinCounter 之後，這個類別加上「implements GroupJoinCounter」就接上了，
 * 方法名稱和參數已經照規格寫好。
 *
 * Counts "group-ups joined" (GROUP_JOIN) for share 1's theme-pack tasks: signed up, and the meeting time has
 * passed; only meetings after `since` count. Once share 1 adds the goal/GroupJoinCounter interface, add
 * "implements GroupJoinCounter" here; the method already matches the spec.
 */
@Component
public class SocialGroupJoinCounter {

    private final MemberRepository memberRepository;
    private final GroupMemberRepository groupMemberRepository;

    public SocialGroupJoinCounter(MemberRepository memberRepository, GroupMemberRepository groupMemberRepository) {
        this.memberRepository = memberRepository;
        this.groupMemberRepository = groupMemberRepository;
    }

    @Transactional(readOnly = true)
    public int joinedSince(long userId, LocalDateTime since) {
        return memberRepository.findByUserId(userId)
                .map(m -> (int) groupMemberRepository.countJoined(m,
                        since == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : since, LocalDateTime.now()))
                .orElse(0);
    }
}

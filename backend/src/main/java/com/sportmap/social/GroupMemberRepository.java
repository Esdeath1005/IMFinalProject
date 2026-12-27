package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 揪團成員存取 / Data access for group-up members.
 */
public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    List<GroupMember> findByGroupUpOrderByJoinedAtAscIdAsc(GroupUp groupUp);

    long countByGroupUp(GroupUp groupUp);

    Optional<GroupMember> findByGroupUpAndMember(GroupUp groupUp, Member member);

    // 參加過幾次揪團：報名了、而且集合時間在 [from, to) 之間 / Group-ups joined whose meeting time is in [from, to)
    @Query("""
            select count(gm) from GroupMember gm
            where gm.member = :member and gm.groupUp.startAt >= :from and gm.groupUp.startAt < :to
            """)
    long countJoined(@Param("member") Member member, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}

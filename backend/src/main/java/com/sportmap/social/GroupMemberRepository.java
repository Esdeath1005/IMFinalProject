package com.sportmap.social;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 揪團成員存取 / Data access for group-up members.
 */
public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    List<GroupMember> findByGroupUpOrderByJoinedAtAscIdAsc(GroupUp groupUp);

    long countByGroupUp(GroupUp groupUp);

    Optional<GroupMember> findByGroupUpAndMember(GroupUp groupUp, Member member);
}

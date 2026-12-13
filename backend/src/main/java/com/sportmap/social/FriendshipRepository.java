package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 好友關係存取 / Data access for friendships.
 */
public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    List<Friendship> findByMember(Member member);

    List<Friendship> findByFriend(Member friend);

    boolean existsByMemberAndFriend(Member member, Member friend);
}

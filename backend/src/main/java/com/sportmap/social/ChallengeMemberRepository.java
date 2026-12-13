package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 挑戰成員存取 / Data access for challenge members.
 */
public interface ChallengeMemberRepository extends JpaRepository<ChallengeMember, Long> {

    List<ChallengeMember> findByChallenge(Challenge challenge);

    boolean existsByChallengeAndMember(Challenge challenge, Member member);

    long countByChallenge(Challenge challenge);
}

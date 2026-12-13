package com.sportmap.social;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 加油（按讚）存取 / Data access for cheers (likes).
 */
public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    long countByPost(Post post);

    Optional<PostLike> findByPostAndMember(Post post, Member member);

    void deleteByPost(Post post);
}

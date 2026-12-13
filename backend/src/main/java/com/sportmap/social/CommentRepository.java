package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 留言存取（動態與揪團共用）/ Data access for comments on posts and group-ups.
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByPostOrderByCreatedAtAscIdAsc(Post post);

    List<Comment> findByGroupUpOrderByCreatedAtAscIdAsc(GroupUp groupUp);

    long countByPost(Post post);

    void deleteByPost(Post post);
}

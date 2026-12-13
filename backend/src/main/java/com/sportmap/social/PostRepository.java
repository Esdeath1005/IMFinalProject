package com.sportmap.social;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 動態存取 / Data access for posts.
 */
public interface PostRepository extends JpaRepository<Post, Long> {

    // 最新的在最上面 / Newest first
    List<Post> findAllByOrderByCreatedAtDescIdDesc();

    // 示範打卡產生的動態 / Posts created by demo check-ins
    List<Post> findByDemoTrue();
}

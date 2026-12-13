package com.sportmap.profile;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 封鎖名單 / Block list.
 */
public interface BlockedUserRepository extends JpaRepository<BlockedUser, Long> {

    List<BlockedUser> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<BlockedUser> findByUserIdAndBlockedUserId(Long userId, Long blockedUserId);

    boolean existsByUserIdAndBlockedUserId(Long userId, Long blockedUserId);

    void deleteByUserId(Long userId);

    void deleteByBlockedUserId(Long blockedUserId);
}

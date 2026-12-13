package com.sportmap.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 查使用者 / User queries.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    // 到期要真正刪除的帳號 / Accounts whose deletion date has passed
    List<User> findByStatusAndDeletionScheduledAtBefore(User.Status status, Instant time);
}

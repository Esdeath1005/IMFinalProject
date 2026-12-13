package com.sportmap.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 會員資料存取 / Member data access.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);
}

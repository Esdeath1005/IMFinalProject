package com.sportmap.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 登入 token。App 拿到的是隨機字串，資料庫只存它的 SHA-256，資料庫外洩也不能直接拿來登入。
 * 登出就刪掉這一列。
 *
 * A sign-in token. The app holds a random string; the database keeps only its SHA-256, so a leaked
 * database cannot be used to sign in. Signing out deletes the row.
 * 對應資料表 auth_tokens / Maps to the auth_tokens table.
 */
@Entity
@Table(name = "auth_tokens")
public class AuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    protected AuthToken() {
    }

    public AuthToken(String tokenHash, Long userId, LocalDateTime now, int validDays) {
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.createdAt = now;
        this.expiresAt = now.plusDays(validDays);
    }

    public Long getUserId() { return userId; }
    public LocalDateTime getExpiresAt() { return expiresAt; }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}

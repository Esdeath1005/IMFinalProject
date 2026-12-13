package com.sportmap.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 一個會員帳號 / One member account.
 * 對應資料表 users；密碼只存 BCrypt 雜湊，不存明碼。
 * Maps to the users table; only the BCrypt hash of the password is stored, never the password itself.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 登入用 Email，一律存小寫 / Sign-in email, always stored in lower case
    @Column(nullable = false, unique = true, length = 120)
    private String email;

    // BCrypt 雜湊 / BCrypt hash
    @Column(nullable = false, length = 100)
    private String passwordHash;

    // 顯示名稱，新手設定時填；沒填就是 null / Display name set during onboarding; null until then
    @Column(length = 30)
    private String displayName;

    // Email 驗證過才能登入 / Only verified emails can sign in
    @Column(nullable = false)
    private boolean emailVerified;

    // 連續輸錯密碼次數與鎖定到何時 / Consecutive wrong passwords and lock-out end time
    @Column(nullable = false)
    private int failedLogins;
    private LocalDateTime lockedUntil;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected User() {
    }

    public User(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public boolean isEmailVerified() { return emailVerified; }
    public int getFailedLogins() { return failedLogins; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public void markEmailVerified() { this.emailVerified = true; }

    /** 現在是否被鎖定 / Whether the account is locked right now */
    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** 記一次密碼錯誤；到上限就鎖定 / Count one wrong password; lock once the limit is reached */
    void recordFailedLogin(LocalDateTime now, int maxFails, int lockMinutes) {
        failedLogins++;
        if (failedLogins >= maxFails) {
            lockedUntil = now.plusMinutes(lockMinutes);
            failedLogins = 0;
        }
    }

    /** 登入成功，清掉錯誤次數與鎖定 / Successful sign-in clears the count and the lock */
    void recordSuccessfulLogin() {
        failedLogins = 0;
        lockedUntil = null;
    }
}

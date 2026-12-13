package com.sportmap.auth;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * 一次登入＝一台裝置。登出或遠端登出時填 revokedAt，該裝置的 token 立刻失效。
 * One login on one device. Logging out (locally or remotely) sets revokedAt and the token stops working at once.
 * 對應資料表 user_sessions / Maps to user_sessions.
 */
@Entity
@Table(name = "user_sessions", indexes = @Index(name = "idx_sessions_user", columnList = "userId"))
public class UserSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // 裝置名稱，例如「Pixel 8」/ Device name, e.g. Pixel 8
    @Column(nullable = false, length = 60)
    private String deviceName;

    // 平台，例如 Android / Platform, e.g. Android
    @Column(length = 20)
    private String platform;

    @Column(length = 45)
    private String ip;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastActiveAt;

    private Instant revokedAt;

    // 為什麼失效：LOGOUT、REMOTE_LOGOUT、PASSWORD_CHANGED… / Why it ended
    @Column(length = 30)
    private String revokeReason;

    protected UserSession() {
    }

    public UserSession(Long userId, String deviceName, String platform, String ip) {
        this.userId = userId;
        this.deviceName = deviceName;
        this.platform = platform;
        this.ip = ip;
        this.createdAt = Instant.now();
        this.lastActiveAt = this.createdAt;
    }

    public boolean isActive() {
        return revokedAt == null;
    }

    public void revoke(String reason) {
        if (revokedAt == null) {
            revokedAt = Instant.now();
            revokeReason = reason;
        }
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getPlatform() {
        return platform;
    }

    public String getIp() {
        return ip;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastActiveAt() {
        return lastActiveAt;
    }

    public void setLastActiveAt(Instant lastActiveAt) {
        this.lastActiveAt = lastActiveAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public String getRevokeReason() {
        return revokeReason;
    }
}

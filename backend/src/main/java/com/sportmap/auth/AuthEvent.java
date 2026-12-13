package com.sportmap.auth;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * 帳號稽核紀錄（資料表 auth_events），給第 6 份的管理後台看。刪除帳號時保留，Email 已匿名化。
 * Account audit log (table auth_events) for share 6's back office. Kept when an account is deleted.
 *
 * 和 login_history 的差別：login_history 是給使用者自己看的「登入紀錄」；這張表給管理員看，事件種類更多。
 * Unlike login_history (the user's own sign-in list), this table is for administrators and covers more events.
 */
@Entity
@Table(name = "auth_events", indexes = {
        @Index(name = "idx_auth_events_user", columnList = "user_id, created_at"),
        @Index(name = "idx_auth_events_created", columnList = "created_at")})
public class AuthEvent {

    /** 事件種類（規格第 3 節，另加 DEACTIVATE 給「暫時停用」）/ Event types (spec section 3, plus DEACTIVATE) */
    public enum Type {
        REGISTER, VERIFY, LOGIN_SUCCESS, LOGIN_FAIL, LOCKED, LOGOUT, LOGOUT_ALL, PASSWORD_CHANGE, PASSWORD_RESET,
        DELETE_REQUEST, DELETE_CANCEL, DELETED, DEACTIVATE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Email 不存在時（例如打錯帳號）是 null / Null when no account matched
    @Column(name = "user_id")
    private Long userId;

    @Column(length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 20)
    private Type type;

    @Column(length = 45)
    private String ip;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuthEvent() {
    }

    public AuthEvent(Long userId, String email, Type type, String ip, String userAgent, Instant createdAt) {
        this.userId = userId;
        this.email = email;
        this.type = type;
        this.ip = ip;
        this.userAgent = userAgent == null || userAgent.length() <= 255 ? userAgent : userAgent.substring(0, 255);
        this.createdAt = createdAt;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Type getType() {
        return type;
    }

    public String getIp() {
        return ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

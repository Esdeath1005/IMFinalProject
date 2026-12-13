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
 * 登入紀錄（成功與失敗都記）。對應資料表 login_history。
 * Login history, successes and failures. Maps to login_history.
 */
@Entity
@Table(name = "login_history", indexes = @Index(name = "idx_login_history_user", columnList = "userId,createdAt"))
public class LoginHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(length = 60)
    private String deviceName;

    @Column(length = 20)
    private String platform;

    @Column(length = 45)
    private String ip;

    // 登入方式：PASSWORD、GOOGLE、TOTP、SMS、RECOVERY_CODE、EMAIL_CODE / How the user signed in
    @Column(nullable = false, length = 20)
    private String method;

    @Column(nullable = false)
    private boolean success;

    // 失敗原因：WRONG_PASSWORD、WRONG_2FA_CODE、LOCKED… / Why it failed
    @Column(length = 30)
    private String failureReason;

    // 第一次從這台裝置登入（會寄異常登入通知）/ First login from this device (triggers an alert)
    @Column(nullable = false)
    private boolean newDevice;

    protected LoginHistory() {
    }

    public LoginHistory(Long userId, String deviceName, String platform, String ip, String method,
                        boolean success, String failureReason, boolean newDevice) {
        this.userId = userId;
        this.createdAt = Instant.now();
        this.deviceName = deviceName;
        this.platform = platform;
        this.ip = ip;
        this.method = method;
        this.success = success;
        this.failureReason = failureReason;
        this.newDevice = newDevice;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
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

    public String getMethod() {
        return method;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public boolean isNewDevice() {
        return newDevice;
    }
}

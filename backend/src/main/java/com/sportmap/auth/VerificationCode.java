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
import jakarta.persistence.Table;

/**
 * 寄出去的 6 位數驗證碼（只存雜湊）。對應資料表 verification_codes。
 * A 6-digit code sent by email or SMS; only its hash is stored. Maps to verification_codes.
 */
@Entity
@Table(name = "verification_codes", indexes = @Index(name = "idx_codes_target", columnList = "purpose,target"))
public class VerificationCode {

    /** 驗證碼用途 / What the code is for */
    public enum Purpose {
        REGISTER,        // 註冊驗證 Email / Verify email at sign-up
        RESET_PASSWORD,  // 忘記密碼 / Forgot password
        CHANGE_EMAIL,    // 改 Email，寄到新信箱 / Change email, sent to the new address
        CHANGE_PHONE,    // 改手機（模擬簡訊）/ Change phone (simulated SMS)
        ENABLE_SMS_2FA,  // 開啟簡訊兩步驟驗證 / Turn on SMS 2FA
        LOGIN_SMS        // 登入時的簡訊驗證碼 / SMS code at login
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Purpose purpose;

    // 收件的 Email 或手機 / Email address or phone number it was sent to
    @Column(nullable = false, length = 254)
    private String target;

    private Long userId;

    // SHA-256 雜湊 / SHA-256 hash
    @Column(nullable = false, length = 64)
    private String codeHash;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    // 輸錯幾次（超過 5 次作廢）/ Wrong attempts; void after 5
    @Column(nullable = false)
    private int attempts;

    private Instant consumedAt;

    protected VerificationCode() {
    }

    public VerificationCode(Purpose purpose, String target, Long userId, String codeHash, Instant expiresAt) {
        this.purpose = purpose;
        this.target = target;
        this.userId = userId;
        this.codeHash = codeHash;
        this.createdAt = Instant.now();
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public Purpose getPurpose() {
        return purpose;
    }

    public String getTarget() {
        return target;
    }

    public Long getUserId() {
        return userId;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public void setConsumedAt(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }
}

package com.sportmap.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 註冊時寄出的 6 位數 Email 驗證碼。只存雜湊；每個帳號只保留最新的一組。
 * The 6-digit email code sent at sign-up. Only its hash is stored; each account keeps only the latest one.
 * 對應資料表 email_codes / Maps to the email_codes table.
 */
@Entity
@Table(name = "email_codes")
public class EmailCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    // 驗證碼的 SHA-256 / SHA-256 of the code
    @Column(nullable = false, length = 64)
    private String codeHash;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    // 輸錯幾次（太多次要重寄）/ Wrong tries so far (too many means a new code is needed)
    @Column(nullable = false)
    private int wrongTries;

    protected EmailCode() {
    }

    public EmailCode(Long userId) {
        this.userId = userId;
    }

    public Long getUserId() { return userId; }
    public String getCodeHash() { return codeHash; }
    public LocalDateTime getSentAt() { return sentAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public int getWrongTries() { return wrongTries; }

    /** 換成新的驗證碼 / Replace with a new code */
    void renew(String codeHash, LocalDateTime now, int validMinutes) {
        this.codeHash = codeHash;
        this.sentAt = now;
        this.expiresAt = now.plusMinutes(validMinutes);
        this.wrongTries = 0;
    }

    void recordWrongTry() {
        wrongTries++;
    }
}

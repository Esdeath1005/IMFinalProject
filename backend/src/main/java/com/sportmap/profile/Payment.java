package com.sportmap.profile;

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
 * 付款紀錄（模擬金流）。刪除帳號時保留（會計紀錄），但不含個資。對應資料表 payments。
 * Payment record (mock gateway). Kept when an account is deleted, as an accounting record without personal data.
 */
@Entity
@Table(name = "payments", indexes = @Index(name = "idx_payments_user", columnList = "userId,createdAt"))
public class Payment {

    /** 付款結果 / Payment result */
    public enum Status {
        SUCCEEDED, FAILED, REFUNDED
    }

    /** 付款種類 / Payment kind */
    public enum Kind {
        NEW,       // 第一次訂閱或換方案 / First subscription or plan change
        RENEWAL    // 自動續訂 / Automatic renewal
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    @Column(nullable = false)
    private int amountTwd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(length = 12)
    private String cardBrand;

    @Column(length = 4)
    private String cardLast4;

    // 模擬金流的交易編號 / Transaction number from the mock gateway
    @Column(nullable = false, length = 40)
    private String transactionId;

    @Column(length = 100)
    private String failureReason;

    @Column(nullable = false)
    private Instant createdAt;

    protected Payment() {
    }

    public Payment(Long userId, Plan plan, Kind kind, MockPaymentGateway.Result result) {
        this.userId = userId;
        this.plan = plan;
        this.kind = kind;
        this.amountTwd = plan.priceTwd();
        this.status = result.success() ? Status.SUCCEEDED : Status.FAILED;
        this.cardBrand = result.cardBrand();
        this.cardLast4 = result.cardLast4();
        this.transactionId = result.transactionId();
        this.failureReason = result.failureReason();
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Plan getPlan() {
        return plan;
    }

    public Kind getKind() {
        return kind;
    }

    public int getAmountTwd() {
        return amountTwd;
    }

    public Status getStatus() {
        return status;
    }

    public String getCardBrand() {
        return cardBrand;
    }

    public String getCardLast4() {
        return cardLast4;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

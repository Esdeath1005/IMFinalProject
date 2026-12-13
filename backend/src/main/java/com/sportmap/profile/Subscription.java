package com.sportmap.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 使用者的訂閱（每人最多一筆，換方案就更新這筆）。對應資料表 subscriptions。
 * A user's subscription; at most one row per user, updated on plan changes. Maps to subscriptions.
 */
@Entity
@Table(name = "subscriptions")
public class Subscription {

    /** 訂閱狀態 / Subscription status */
    public enum Status {
        ACTIVE,    // 使用中，到期自動續訂 / Active, renews automatically
        CANCELED,  // 已取消續訂，到期前仍是 Pro / Renewal canceled; Pro until the period ends
        EXPIRED,   // 已到期，回到免費 / Ended, back to free
        PAST_DUE   // 續訂扣款失敗 / Renewal payment failed
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(nullable = false)
    private boolean autoRenew;

    @Column(nullable = false)
    private Instant currentPeriodStart;

    @Column(nullable = false)
    private Instant currentPeriodEnd;

    private Instant canceledAt;

    // 扣款卡片只存品牌與末四碼 / Only the card brand and last four digits are stored
    @Column(length = 12)
    private String cardBrand;

    @Column(length = 4)
    private String cardLast4;

    @Column(nullable = false)
    private Instant createdAt;

    protected Subscription() {
    }

    public Subscription(Long userId) {
        this.userId = userId;
        this.createdAt = Instant.now();
    }

    /** 現在是否享有 Pro（取消續訂但還沒到期也算）/ Whether Pro applies now, including canceled-but-unexpired */
    public boolean isProNow() {
        return plan != null && plan.isPro()
                && (status == Status.ACTIVE || status == Status.CANCELED)
                && currentPeriodEnd != null && currentPeriodEnd.isAfter(Instant.now());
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

    public void setPlan(Plan plan) {
        this.plan = plan;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public boolean isAutoRenew() {
        return autoRenew;
    }

    public void setAutoRenew(boolean autoRenew) {
        this.autoRenew = autoRenew;
    }

    public Instant getCurrentPeriodStart() {
        return currentPeriodStart;
    }

    public void setCurrentPeriodStart(Instant currentPeriodStart) {
        this.currentPeriodStart = currentPeriodStart;
    }

    public Instant getCurrentPeriodEnd() {
        return currentPeriodEnd;
    }

    public void setCurrentPeriodEnd(Instant currentPeriodEnd) {
        this.currentPeriodEnd = currentPeriodEnd;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public void setCanceledAt(Instant canceledAt) {
        this.canceledAt = canceledAt;
    }

    public String getCardBrand() {
        return cardBrand;
    }

    public void setCardBrand(String cardBrand) {
        this.cardBrand = cardBrand;
    }

    public String getCardLast4() {
        return cardLast4;
    }

    public void setCardLast4(String cardLast4) {
        this.cardLast4 = cardLast4;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

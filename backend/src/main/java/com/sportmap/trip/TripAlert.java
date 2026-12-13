package com.sportmap.trip;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 一筆安全事件紀錄：逾時提醒、通知緊急聯絡人、求救、回報平安。管理後台會列出全部，
 * 收件人是 App 使用者（recipientUserId 不是 null）時，他的 App 通知也會看到。
 *
 * One safety event: overdue reminder, contact notified, SOS, or back safely. The admin page lists all of
 * them; when the recipient is an app user (recipientUserId not null) it also shows in their in-app alerts.
 */
@Entity
@Table(name = "trip_alerts")
public class TripAlert {

    public enum Type {
        OVERDUE,   // 超過預計下山時間，提醒本人 / Past the return time; reminds the trip owner
        NOTIFIED,  // 逾時 30 分鐘沒回應，通知緊急聯絡人 / No reply 30 minutes later; contact notified
        SOS,       // 本人按下求救 / The owner pressed SOS
        SAFE       // 通知過聯絡人後回報平安 / Back safely after the contact was notified
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long tripId;

    // 行程是誰的 / Trip owner
    @Column(nullable = false)
    private Long ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Type type;

    // 通知誰 / Who is told
    @Column(length = 20)
    private String recipientName;
    @Column(length = 20)
    private String recipientPhone;
    // 收件人是 App 使用者時的 id，會出現在他的 App 通知 / Recipient's user id when they use the app
    private Long recipientUserId;

    @Column(nullable = false, length = 200)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected TripAlert() {
    }

    public TripAlert(Trip trip, Type type, String recipientName, String recipientPhone, Long recipientUserId,
                     String message, LocalDateTime createdAt) {
        this.tripId = trip.getId();
        this.ownerUserId = trip.getUserId();
        this.type = type;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.recipientUserId = recipientUserId;
        this.message = message;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getTripId() { return tripId; }
    public Long getOwnerUserId() { return ownerUserId; }
    public Type getType() { return type; }
    public String getRecipientName() { return recipientName; }
    public String getRecipientPhone() { return recipientPhone; }
    public Long getRecipientUserId() { return recipientUserId; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    /** 送達方式，給後台顯示 / How it was delivered, for the admin page */
    public String getChannel() {
        return recipientUserId != null ? "App 通知" : "僅後台紀錄（對方不是 App 好友）";
    }
}

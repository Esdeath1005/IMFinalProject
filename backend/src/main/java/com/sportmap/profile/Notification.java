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
 * 通知中心的一則通知。對應資料表 notifications。
 * One notification in the notification center. Maps to notifications.
 */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_user", columnList = "userId,createdAt"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 1000)
    private String body;

    // 點了要打開的畫面，例如 sportmap://achievements / Screen to open when tapped
    @Column(length = 200)
    private String link;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;

    // 依設定與勿擾時段，這則是否該跳推播 / Whether it should pop up as a push, given settings and quiet hours
    @Column(nullable = false)
    private boolean pushAllowed;

    @Column(nullable = false)
    private boolean emailSent;

    protected Notification() {
    }

    public Notification(Long userId, NotificationType type, String title, String body, String link) {
        this.userId = userId;
        this.type = type;
        this.title = title.length() > 100 ? title.substring(0, 100) : title;
        this.body = body != null && body.length() > 1000 ? body.substring(0, 1000) : body;
        this.link = link;
        this.createdAt = Instant.now();
    }

    // 只給開發用的示範通知把時間往前調 / Only for dev demo notifications that need an earlier time
    void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public String getLink() {
        return link;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public void setReadAt(Instant readAt) {
        this.readAt = readAt;
    }

    public boolean isPushAllowed() {
        return pushAllowed;
    }

    public void setPushAllowed(boolean pushAllowed) {
        this.pushAllowed = pushAllowed;
    }

    public boolean isEmailSent() {
        return emailSent;
    }

    public void setEmailSent(boolean emailSent) {
        this.emailSent = emailSent;
    }
}

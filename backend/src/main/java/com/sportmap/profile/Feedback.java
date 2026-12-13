package com.sportmap.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 回報問題與意見回饋。管理後台（第 6 份）可以列出來處理。對應資料表 feedback。
 * Bug reports and suggestions; the admin pages (share 6) can list them. Maps to feedback.
 */
@Entity
@Table(name = "feedback")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // BUG、SUGGESTION、OTHER
    @Column(nullable = false, length = 12)
    private String category;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(length = 20)
    private String appVersion;

    @Column(length = 60)
    private String deviceModel;

    // NEW、IN_PROGRESS、DONE（後台更新）/ Updated by the admin pages
    @Column(nullable = false, length = 12)
    private String status = "NEW";

    @Column(nullable = false)
    private Instant createdAt;

    protected Feedback() {
    }

    public Feedback(Long userId, String category, String message, String appVersion, String deviceModel) {
        this.userId = userId;
        this.category = category;
        this.message = message;
        this.appVersion = appVersion;
        this.deviceModel = deviceModel;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getCategory() {
        return category;
    }

    public String getMessage() {
        return message;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public String getDeviceModel() {
        return deviceModel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

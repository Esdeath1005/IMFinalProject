package com.sportmap.admin;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 管理員操作紀錄（誰在什麼時候對哪個地點做了什麼），顯示在數據總覽。
 * One admin action (who did what to which target, and when), listed on the overview page.
 * 對應資料表 admin_actions / Maps to the admin_actions table.
 */
@Entity
@Table(name = "admin_actions")
public class AdminAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 做這件事的管理員（登入做好前是 CurrentUser.id()）/ The admin who did it (CurrentUser.id() until sign-in exists)
    @Column(nullable = false)
    private long adminUserId;

    // 動作，例如「新增地點」「下架」/ What was done, e.g. 新增地點 (add place), 下架 (take down)
    @Column(nullable = false, length = 20)
    private String actionName;

    // 對象類型（目前只有 PLACE，之後打卡、使用者也記在這）/ Target type (only PLACE for now; check-ins and users later)
    @Column(nullable = false, length = 20)
    private String targetType;

    @Column(nullable = false)
    private long targetId;

    // 給人看的說明，例如地點名稱 / Human-readable detail, such as the place name
    @Column(length = 200)
    private String detail;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected AdminAction() {
    }

    public AdminAction(long adminUserId, String actionName, String targetType, long targetId, String detail,
                       LocalDateTime createdAt) {
        this.adminUserId = adminUserId;
        this.actionName = actionName;
        this.targetType = targetType;
        this.targetId = targetId;
        this.detail = detail;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public long getAdminUserId() { return adminUserId; }
    public String getActionName() { return actionName; }
    public String getTargetType() { return targetType; }
    public long getTargetId() { return targetId; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

package com.sportmap.profile;

/**
 * 通知類型，每種可以分別開關推播與 Email（帳號安全不能關）。
 * Notification types; push and email can be switched per type (account security cannot be turned off).
 *
 * 其他工作包發通知 / How other packages send one:
 * notificationService.notify(userId, NotificationType.BADGE_UNLOCK, "解鎖徽章「百岳初登」", "…", "sportmap://achievements");
 */
public enum NotificationType {

    FRIEND_ACTIVITY("好友動態", true, false, true),   // 第 5 份：好友打卡、發文 / Share 5: friends' check-ins and posts
    LIKE_COMMENT("按讚與留言", true, false, true),     // 第 5 份 / Share 5
    BADGE_UNLOCK("徽章解鎖", true, false, true),       // 第 4 份 / Share 4
    EVENT_REMINDER("賽事提醒", true, true, true),      // 第 5 份：收藏的賽事快到了 / Share 5: bookmarked events
    SYSTEM("系統公告", true, false, true),             // 歡迎、訂閱、版本公告 / Welcome, subscription, announcements
    SECURITY("帳號安全", true, true, false);           // 新裝置登入、改密碼…一律通知 / Always delivered

    private final String label;
    private final boolean defaultPush;
    private final boolean defaultEmail;
    private final boolean configurable;

    NotificationType(String label, boolean defaultPush, boolean defaultEmail, boolean configurable) {
        this.label = label;
        this.defaultPush = defaultPush;
        this.defaultEmail = defaultEmail;
        this.configurable = configurable;
    }

    public String label() {
        return label;
    }

    public boolean defaultPush() {
        return defaultPush;
    }

    public boolean defaultEmail() {
        return defaultEmail;
    }

    /** 使用者能不能關掉 / Whether the user may switch it off */
    public boolean configurable() {
        return configurable;
    }
}

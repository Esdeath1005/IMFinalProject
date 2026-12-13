package com.sportmap.profile;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthPrincipal;

/**
 * 開發與展示用：POST /api/dev/notifications/seed 替目前登入的使用者建立一組示範通知，
 * 內容和 App 的 NotificationsActivity 示範資料相同。只在 app.demo-tools=true（預設開；正式展示可設 DEMO_TOOLS=false）時存在。
 * Dev and demo only: POST /api/dev/notifications/seed creates the same demo notifications as the app's
 * NotificationsActivity for the signed-in user. Exists only when app.demo-tools=true (on by default).
 *
 * 直接寫進資料表，不經過 NotificationService，所以不會寄信。
 * Written straight to the table, bypassing NotificationService, so no email goes out.
 */
@RestController
@ConditionalOnProperty(name = "app.demo-tools", havingValue = "true")
public class DevNotificationController {

    // 類型、標題、內容、幾分鐘前、未讀 / Type, title, body, minutes ago, unread
    private static final Object[][] DEMO = {
            {NotificationType.SYSTEM, "外部匯入", "Strava 匯入 1 筆新活動「週六晨騎」，有 2 個地點等你確認", 10, true},
            {NotificationType.LIKE_COMMENT, "日誌加油", "阿哲、小美 和另外 10 人為你的日誌「合歡山主峰 雪季登頂」加油", 60, true},
            {NotificationType.FRIEND_ACTIVITY, "揪團報名", "大熊 報名了你的揪團「合歡山雪季看星星」（3 / 8 人）", 180, true},
            {NotificationType.EVENT_REMINDER, "揪團提醒", "揪團提醒：「12/14 七星山日出團」週日 04:30 在小油坑停車場集合", 60 * 24, false},
            {NotificationType.BADGE_UNLOCK, "季節限定", "季節限定開始！12/1–2/28 在合歡山打卡可得「雪季限定」徽章", 60 * 24 * 3, false},
            {NotificationType.SYSTEM, "團體挑戰", "團體挑戰「12 月合力點亮 30 個地點」已完成 60%", 60 * 24 * 4, false},
    };

    private final NotificationRepository notifications;

    public DevNotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/api/dev/notifications/seed")
    @Transactional
    public Map<String, Object> seed(@AuthenticationPrincipal AuthPrincipal me) {
        Instant now = Instant.now();
        List<Notification> created = new ArrayList<>();
        for (Object[] d : DEMO) {
            Notification n = new Notification(me.userId(), (NotificationType) d[0], (String) d[1], (String) d[2], null);
            n.setCreatedAt(now.minus(Duration.ofMinutes((int) d[3])));
            if (!(boolean) d[4]) {
                n.setReadAt(now);
            }
            created.add(n);
        }
        notifications.saveAll(created);
        return Map.of("created", created.size());
    }
}

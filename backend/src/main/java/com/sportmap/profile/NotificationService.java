package com.sportmap.profile;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.MailService;
import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.common.ApiException;

/**
 * 發通知：存進通知中心，再依使用者的開關與勿擾時段決定要不要推播、寄 Email。
 * Sends notifications: stores them in the notification center, then applies the user's switches and quiet hours
 * to decide on push and email.
 *
 * 推播（FCM）還沒接：App 讀 GET /api/notifications，pushAllowed=true 的可以在手機跳出本機通知。
 * Real push (FCM) is not wired yet: the app polls GET /api/notifications and may show a local
 * notification for items with pushAllowed=true.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final NotificationPreferenceRepository preferences;
    private final UserPreferencesRepository userPreferences;
    private final UserRepository users;
    private final MailService mail;

    public NotificationService(NotificationRepository notifications, NotificationPreferenceRepository preferences,
                               UserPreferencesRepository userPreferences, UserRepository users, MailService mail) {
        this.notifications = notifications;
        this.preferences = preferences;
        this.userPreferences = userPreferences;
        this.users = users;
        this.mail = mail;
    }

    /**
     * 發一則通知（其他工作包也用這個）。寄信失敗不會讓呼叫者失敗。
     * Sends one notification (other packages use this too). A mail failure never fails the caller.
     */
    @Transactional
    public Notification notify(long userId, NotificationType type, String title, String body, String link) {
        Notification n = new Notification(userId, type, title, body, link);
        NotificationPreference pref = preferences.findByUserIdAndType(userId, type)
                .orElseGet(() -> new NotificationPreference(userId, type));
        boolean push = !type.configurable() || pref.isPushEnabled();
        boolean email = !type.configurable() || pref.isEmailEnabled();

        UserPreferences prefs = userPreferences.findById(userId).orElseGet(() -> new UserPreferences(userId));
        if (push && type != NotificationType.SECURITY) {
            LocalTime local = LocalTime.now(zoneOf(prefs.getTimeZone()));
            push = !prefs.isQuietAt(local);
        }
        n.setPushAllowed(push);

        User user = users.findById(userId).orElse(null);
        if (email && user != null && user.isEmailVerified() && user.getStatus() != User.Status.DELETED) {
            try {
                mail.sendEmail(user.getEmail(), "運動地圖｜" + title, body == null ? title : body);
                n.setEmailSent(true);
            } catch (ApiException e) {
                log.warn("通知信寄送失敗 / Notification email failed for user {}: {}", userId, e.getMessage());
            }
        }
        return notifications.save(n);
    }

    @Transactional(readOnly = true)
    public List<Notification> list(long userId, boolean unreadOnly, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), clampSize(size));
        return unreadOnly
                ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(userId, pageable)
                : notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId, pageable);
    }

    /** 每頁 1～50 筆（規格第 4 節）/ Page size clamped to 1–50 (spec section 4) */
    public static int clampSize(int size) {
        return Math.max(1, Math.min(size, 50));
    }

    /** 這一頁之後還有沒有 / Whether another page follows this one */
    @Transactional(readOnly = true)
    public boolean hasNext(long userId, boolean unreadOnly, int page, int size) {
        long total = unreadOnly ? notifications.countByUserIdAndReadAtIsNull(userId) : notifications.countByUserId(userId);
        return (long) (Math.max(0, page) + 1) * clampSize(size) < total;
    }

    @Transactional(readOnly = true)
    public long unreadCount(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(long userId, long id) {
        Notification n = notifications.findById(id)
                .filter(x -> x.getUserId() == userId)
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "找不到這則通知"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
            notifications.save(n);
        }
    }

    @Transactional
    public int markAllRead(long userId) {
        List<Notification> unread = notifications.findByUserIdAndReadAtIsNull(userId);
        Instant now = Instant.now();
        unread.forEach(n -> n.setReadAt(now));
        notifications.saveAll(unread);
        return unread.size();
    }

    static ZoneId zoneOf(String id) {
        try {
            return ZoneId.of(id);
        } catch (RuntimeException e) {
            return ZoneId.of("Asia/Taipei");
        }
    }
}

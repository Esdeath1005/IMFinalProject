package com.sportmap.profile;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.sportmap.auth.AuthEvent;
import com.sportmap.auth.AuthEventRepository;
import com.sportmap.auth.AuthEvents;
import com.sportmap.auth.AuthPrincipal;
import com.sportmap.auth.AuthService;
import com.sportmap.auth.LinkedAccountRepository;
import com.sportmap.auth.LoginHistoryRepository;
import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.auth.UserSessionRepository;
import com.sportmap.auth.UsernameRules;
import com.sportmap.auth.VerificationCodeRepository;
import com.sportmap.common.ApiException;
import com.sportmap.profile.ProfileDtos.AccountStatusResponse;

/**
 * 帳號管理：暫時停用、申請刪除（7 天冷靜期，規格第 2 節）、到期真正刪除。
 * Account management: deactivate, request deletion with a 7-day grace period (spec section 2), and the final deletion.
 *
 * 反悔方式：7 天內再登入就自動取消（AuthService 處理）。
 * To change your mind, just log in again within 7 days (handled by AuthService).
 */
@Service
public class AccountManagementService {

    public static final Duration GRACE_PERIOD = Duration.ofDays(7);

    private static final Logger log = LoggerFactory.getLogger(AccountManagementService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(ZoneId.of("Asia/Taipei"));

    private final UserRepository users;
    private final AuthService auth;
    private final UserSessionRepository sessions;
    private final LoginHistoryRepository history;
    private final LinkedAccountRepository linked;
    private final VerificationCodeRepository codes;
    private final PrivacySettingsRepository privacySettings;
    private final PrivacyZoneRepository zones;
    private final BlockedUserRepository blocks;
    private final NotificationPreferenceRepository notificationPrefs;
    private final UserPreferencesRepository preferences;
    private final NotificationRepository notificationRepo;
    private final SubscriptionRepository subscriptionRepo;
    private final SubscriptionService subscriptions;
    private final NotificationService notifications;
    private final ProfileService profiles;
    private final ObjectProvider<AccountDeletionListener> listeners;
    private final TransactionTemplate tx;
    private final AuthEventRepository authEventRepo;
    private final AuthEvents authEvents;
    private final PasswordEncoder passwordEncoder;

    public AccountManagementService(UserRepository users, AuthService auth, UserSessionRepository sessions,
                                    LoginHistoryRepository history, LinkedAccountRepository linked,
                                    VerificationCodeRepository codes, PrivacySettingsRepository privacySettings,
                                    PrivacyZoneRepository zones, BlockedUserRepository blocks,
                                    NotificationPreferenceRepository notificationPrefs,
                                    UserPreferencesRepository preferences, NotificationRepository notificationRepo,
                                    SubscriptionRepository subscriptionRepo, SubscriptionService subscriptions,
                                    NotificationService notifications, ProfileService profiles,
                                    ObjectProvider<AccountDeletionListener> listeners,
                                    PlatformTransactionManager transactionManager,
                                    AuthEventRepository authEventRepo, AuthEvents authEvents,
                                    PasswordEncoder passwordEncoder) {
        this.users = users;
        this.auth = auth;
        this.sessions = sessions;
        this.history = history;
        this.linked = linked;
        this.codes = codes;
        this.privacySettings = privacySettings;
        this.zones = zones;
        this.blocks = blocks;
        this.notificationPrefs = notificationPrefs;
        this.preferences = preferences;
        this.notificationRepo = notificationRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.subscriptions = subscriptions;
        this.notifications = notifications;
        this.profiles = profiles;
        this.listeners = listeners;
        this.tx = new TransactionTemplate(transactionManager);
        this.authEventRepo = authEventRepo;
        this.authEvents = authEvents;
        this.passwordEncoder = passwordEncoder;
    }

    /** 暫時停用：個人頁對別人隱藏、所有裝置登出，再登入就恢復 / Deactivate: hidden, signed out; log in to restore */
    @Transactional
    public AccountStatusResponse deactivate(AuthPrincipal me) {
        User u = profiles.requireActive(me.userId());
        u.setStatus(User.Status.DEACTIVATED);
        u.setDeactivatedAt(Instant.now());
        users.save(u);
        auth.revokeAllSessions(u.getId(), null, "DEACTIVATED");
        notifications.notify(u.getId(), NotificationType.SECURITY, "帳號已暫時停用",
                "你的個人頁、足跡和排行榜名次已對其他人隱藏。想回來時直接登入就會恢復。", null);
        return new AccountStatusResponse(u.getStatus().name(), "帳號已暫時停用，再次登入即可恢復", null);
    }

    /**
     * 申請刪除帳號：二次確認要輸入自己的 @ID，7 天後真正刪除，期間登入就取消。
     * Request deletion: confirm by typing your @username; deleted after 7 days unless you log in again.
     */
    @Transactional
    public AccountStatusResponse requestDeletion(AuthPrincipal me, String confirmUsername) {
        User u = profiles.requireActive(me.userId());
        if (!u.getUsername().equals(UsernameRules.normalize(confirmUsername))) {
            throw ApiException.badRequest("CONFIRMATION_MISMATCH", "輸入的使用者名稱不正確，請輸入 @" + u.getUsername());
        }
        return startDeletion(u);
    }

    /**
     * 規格的 DELETE /api/me：輸入目前密碼就申請刪除（不用 reauth、不用輸入 @ID）。密碼錯回 WRONG_PASSWORD。
     * The spec's DELETE /api/me: the current password is enough (no reauth or @username). Wrong password →
     * WRONG_PASSWORD.
     */
    @Transactional
    public AccountStatusResponse requestDeletionWithPassword(AuthPrincipal me, String password) {
        User u = profiles.requireActive(me.userId());
        if (!u.hasPassword() || !passwordEncoder.matches(password, u.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "目前密碼不正確");
        }
        return startDeletion(u);
    }

    private AccountStatusResponse startDeletion(User u) {
        Instant when = Instant.now().plus(GRACE_PERIOD);
        u.setStatus(User.Status.PENDING_DELETION);
        u.setDeletionScheduledAt(when);
        users.save(u);
        auth.revokeAllSessions(u.getId(), null, "DELETION_REQUESTED");
        subscriptions.stopRenewal(u.getId());
        notifications.notify(u.getId(), NotificationType.SECURITY, "已收到刪除帳號申請",
                "帳號 @" + u.getUsername() + " 將在 " + DATE.format(when) + " 永久刪除，所有足跡、照片、徽章都無法復原。\n"
                        + "如果改變心意，在這之前重新登入就會自動取消。", null);
        return new AccountStatusResponse(u.getStatus().name(),
                "帳號將在 7 天後永久刪除，期間重新登入即可取消", when);
    }

    /**
     * 刪除所有到期的帳號（每天排程，也可以用 /api/demo 快轉）。
     * Deletes every account past its date (daily job, or the demo fast-forward).
     */
    public int purgeDue(Instant now) {
        List<User> due = users.findByStatusAndDeletionScheduledAtBefore(User.Status.PENDING_DELETION, now);
        int done = 0;
        for (User u : due) {
            try {
                // 每個帳號各自一個交易，一個失敗不影響其他 / One transaction per account
                tx.executeWithoutResult(status -> purge(u.getId()));
                done++;
            } catch (RuntimeException e) {
                log.error("刪除帳號 {} 失敗 / Failed to purge account {}", u.getId(), u.getId(), e);
            }
        }
        return done;
    }

    /**
     * 真正刪除：通知其他工作包刪資料、刪本工作包的資料，使用者那列匿名化（保留 id 讓付款紀錄等外鍵不會壞）。
     * Final deletion: other packages delete their data, ours is removed, and the user row is anonymized
     * (the id stays so references such as payment records remain valid).
     */
    @Transactional
    public void purge(long userId) {
        User u = users.findById(userId).orElseThrow();
        listeners.orderedStream().forEach(l -> l.onAccountDeleted(userId));
        sessions.deleteByUserId(userId);
        history.deleteByUserId(userId);
        linked.deleteByUserId(userId);
        codes.deleteByUserId(userId);
        if (privacySettings.existsById(userId)) {
            privacySettings.deleteById(userId);
        }
        zones.deleteByUserId(userId);
        blocks.deleteByUserId(userId);
        blocks.deleteByBlockedUserId(userId);
        notificationPrefs.deleteByUserId(userId);
        if (preferences.existsById(userId)) {
            preferences.deleteById(userId);
        }
        notificationRepo.deleteByUserId(userId);
        subscriptionRepo.deleteByUserId(userId);
        profiles.deleteLocalAvatar(u.getAvatarUrl());

        u.setEmail("deleted-" + userId + "@deleted.invalid");
        u.setUsername("deleted_" + userId);
        u.setDisplayName("已刪除的使用者");
        u.setEmailVerified(false);
        u.setPhone(null);
        u.setPhoneVerified(false);
        u.setPasswordHash(null);
        u.setAvatarUrl(null);
        u.setBio(null);
        u.setRegion(null);
        u.setBirthday(null);
        u.setGender(null);
        u.setFavoriteSports(null);
        u.setTwoFactorMethod(User.TwoFactorMethod.NONE);
        u.setTotpSecret(null);
        u.setPendingTotpSecret(null);
        u.setRecoveryCodeHashes(null);
        u.setPendingEmail(null);
        u.setPendingPhone(null);
        u.setStatus(User.Status.DELETED);
        users.save(u);
        // 稽核紀錄保留，但 Email 改成匿名 / Audit rows stay, with the email anonymized
        authEventRepo.anonymizeEmail(userId, u.getEmail());
        authEvents.record(AuthEvent.Type.DELETED, userId, u.getEmail());
        log.info("帳號 {} 已永久刪除 / Account {} purged", userId, userId);
    }
}

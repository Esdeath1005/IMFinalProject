package com.sportmap.app.profile;

import java.util.List;
import java.util.Map;

/**
 * 個人資料與設定 API 回傳的資料（欄位名稱要和後端 JSON 一樣，時間是 ISO 字串）。
 * Response shapes of the profile and settings API; field names match the backend JSON, times are ISO strings.
 */
public final class ProfileModels {

    private ProfileModels() {
    }

    public static class Profile {
        public long id;
        public String email;
        public String phone;
        public String username;
        public String displayName;
        public String avatarUrl;
        public String bio;
        public String region;
        public String birthday;        // yyyy-MM-dd
        public String gender;          // MALE、FEMALE、OTHER、UNDISCLOSED
        public List<String> favoriteSports;
        public boolean onboardingCompleted;
        public String plan;            // FREE、PRO_MONTHLY、PRO_YEARLY
    }

    public static class UsernameCheck {
        public String username;
        public boolean available;
        public String reason;
    }

    /** 別人看到的個人頁 / A profile as others see it */
    public static class PublicProfile {
        public String username;
        public String displayName;
        public String avatarUrl;
        public String bio;
        public String region;
        public List<String> favoriteSports;
        public String relationship;    // SELF、FRIEND、STRANGER
        public boolean profileVisible;
        public Map<String, Boolean> sections;
        public boolean canSendFriendRequest;
        public boolean showOnLeaderboard;
    }

    // ===== 帳號與安全 / Account and security =====

    public static class SecurityOverview {
        public boolean hasPassword;
        public String email;
        public boolean emailVerified;
        public String phone;
        public boolean phoneVerified;
        public String twoFactorMethod;  // NONE、TOTP、SMS
        public int recoveryCodesLeft;
        public long activeSessions;
    }

    public static class PendingCode {
        public String sentTo;
        public long codeExpiresInSeconds;
        public long resendAfterSeconds;
        public boolean simulated;
    }

    public static class LinkedAccount {
        public String provider;        // GOOGLE、APPLE、FACEBOOK
        public boolean linked;
        public String email;
        public String linkedAt;
        public boolean simulated;
    }

    public static class TotpSetup {
        public String secret;
        public String otpauthUri;
    }

    public static class RecoveryCodes {
        public String twoFactorMethod;
        public List<String> recoveryCodes;
    }

    public static class DeviceSession {
        public long id;
        public String deviceName;
        public String platform;
        public String ip;
        public String createdAt;
        public String lastActiveAt;
        public boolean current;
    }

    public static class LoginRecord {
        public String at;
        public String deviceName;
        public String platform;
        public String ip;
        public String method;
        public boolean success;
        public String failureReason;
        public boolean newDevice;
    }

    // ===== 隱私 / Privacy =====

    public static class Privacy {
        public String profileVisibility;
        public String footprintVisibility;
        public String photosVisibility;
        public String statsVisibility;
        public String badgesVisibility;
        public String friendRequestPolicy;
        public String leaderboardAudience;
        public boolean searchable;
        public boolean shareLiveLocationInGroups;
        public Map<String, String> effective;
    }

    public static class Zone {
        public long id;
        public String label;
        public double latitude;
        public double longitude;
        public int radiusM;
    }

    public static class ZoneList {
        public int limit;
        public List<Zone> zones;
    }

    public static class Blocked {
        public long userId;
        public String username;
        public String displayName;
        public String avatarUrl;
        public String blockedAt;
    }

    // ===== 通知 / Notifications =====

    public static class Notification {
        public long id;
        public String type;
        public String typeLabel;
        public String title;
        public String body;
        public String link;
        public String createdAt;
        public boolean read;
        public boolean pushAllowed;
    }

    public static class NotificationPage {
        public long unreadCount;
        public List<Notification> items;
    }

    public static class Channel {
        public String type;
        public String label;
        public boolean push;
        public boolean email;
        public boolean configurable;
    }

    public static class QuietHours {
        public boolean enabled;
        public String start;           // "22:00:00"
        public String end;
    }

    public static class NotificationSettings {
        public List<Channel> channels;
        public QuietHours quietHours;
    }

    // ===== 偏好 / Preferences =====

    public static class Preferences {
        public String language;
        public String distanceUnit;
        public String timeZone;
        public String theme;
        public String mapStyle;
        public List<String> defaultLayers;
        public String photoQuality;
        public boolean autoBackup;
        public boolean wifiOnlyUpload;
    }

    // ===== 訂閱 / Subscription =====

    public static class Entitlements {
        public int privacyZoneLimit;
        public boolean originalPhotoUpload;
        public int offlineMapCounties;
        public boolean advancedStats;
        public boolean yearReviewExport;
        public boolean proBadgeFrame;
    }

    public static class Plan {
        public String code;
        public String name;
        public int priceTwd;
        public String billingPeriod;   // MONTH、YEAR、null
        public List<String> features;
        public Entitlements entitlements;
    }

    public static class Subscription {
        public String plan;
        public String planName;
        public String status;          // NONE、ACTIVE、CANCELED、EXPIRED、PAST_DUE
        public boolean autoRenew;
        public String currentPeriodEnd;
        public String nextBillingAt;
        public String cardBrand;
        public String cardLast4;
        public Entitlements entitlements;
    }

    public static class Payment {
        public long id;
        public String plan;
        public String planName;
        public String kind;            // NEW、RENEWAL
        public int amountTwd;
        public String status;          // SUCCEEDED、FAILED、REFUNDED
        public String cardBrand;
        public String cardLast4;
        public String transactionId;
        public String failureReason;
        public String createdAt;
    }

    // ===== 帳號管理 / Account management =====

    public static class AccountStatus {
        public String status;
        public String message;
        public String deletionScheduledAt;
    }
}

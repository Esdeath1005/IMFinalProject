package com.sportmap.profile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Period;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 工作包 B 的請求與回應格式。更新類的請求：欄位是 null 代表「不改」，App 只送有變動的欄位即可（即時儲存）。
 * Request and response shapes for work package B. In update requests a null field means "leave unchanged",
 * so the app can send only the field that changed (save-as-you-go).
 */
public final class ProfileDtos {

    private ProfileDtos() {
    }

    // ===== 個人資料 / Profile =====

    public record ProfileView(long id, String email, String phone, String username, String displayName,
                              String avatarUrl, String bio, String region, LocalDate birthday, String gender,
                              List<String> favoriteSports, boolean onboardingCompleted, String plan,
                              Instant createdAt, Instant updatedAt, Integer avatarColor) {
    }

    /**
     * 只改有送的欄位。gender：MALE、FEMALE、OTHER、UNDISCLOSED；clearBirthday=true 清掉生日。
     * 暱稱 1～12 字、自我介紹最多 150 字（去頭尾空白後、一個中文字算一字，在 ProfileService 檢查）；
     * region 是居住縣市，只能是 22 縣市之一，空字串＝不公開；avatarColor 0～4。
     * Only fields that are sent change. Nickname 1–12 and bio up to 150 characters (trimmed, counted per character,
     * checked in ProfileService); region must be one of the 22 counties (empty = not shown); avatarColor 0–4.
     */
    public record ProfileUpdate(
            String displayName,
            String bio,
            String region,
            LocalDate birthday,
            Boolean clearBirthday,
            String gender,
            List<String> favoriteSports,
            Boolean onboardingCompleted,
            @Min(value = 0, message = "頭像顏色是 0～4") @Max(value = 4, message = "頭像顏色是 0～4") Integer avatarColor) {
    }

    /**
     * 新手設定：每個欄位都可以省略（使用者跳過那一步）；省略暱稱時用「山友＋4 位數字」。
     * Onboarding: every field may be left out (the step was skipped); a missing nickname becomes 山友 + 4 digits.
     */
    public record OnboardingRequest(
            String nickname,
            @Min(value = 0, message = "頭像顏色是 0～4") @Max(value = 4, message = "頭像顏色是 0～4") Integer avatarColor,
            List<String> sports) {
    }

    public record UsernameRequest(@NotBlank(message = "請輸入使用者名稱") String username) {
    }

    public record UsernameCheck(String username, boolean available, String reason) {
    }

    /**
     * 別人看到的個人頁。sections 告訴 App 哪些區塊可以顯示，內容由各工作包的 API 提供。
     * A profile as others see it. sections says which blocks may be shown; their content comes from other packages.
     * relationship：SELF、FRIEND、STRANGER
     */
    public record PublicProfile(String username, String displayName, String avatarUrl, String bio, String region,
                                List<String> favoriteSports, String relationship, boolean profileVisible,
                                Map<String, Boolean> sections, boolean canSendFriendRequest,
                                boolean showOnLeaderboard) {
    }

    // ===== 隱私 / Privacy =====

    /** effective：套用個人頁上限後，各區塊實際的公開範圍 / effective: section visibility after the profile cap */
    public record PrivacyView(String profileVisibility, String footprintVisibility, String photosVisibility,
                              String statsVisibility, String badgesVisibility, String friendRequestPolicy,
                              String leaderboardAudience, boolean searchable, boolean shareLiveLocationInGroups,
                              Map<String, String> effective, Instant updatedAt) {
    }

    /** 公開範圍：PUBLIC、FRIENDS、PRIVATE；加好友：EVERYONE、FRIENDS_OF_FRIENDS、NOBODY；排行榜：EVERYONE、FRIENDS、NOBODY */
    public record PrivacyUpdate(String profileVisibility, String footprintVisibility, String photosVisibility,
                                String statsVisibility, String badgesVisibility, String friendRequestPolicy,
                                String leaderboardAudience, Boolean searchable, Boolean shareLiveLocationInGroups) {
    }

    public record ZoneView(long id, String label, double latitude, double longitude, int radiusM, Instant createdAt) {
    }

    /** radiusM 預設 500，可設 200～1600 / radiusM defaults to 500, range 200–1600 */
    public record ZoneRequest(
            @NotBlank(message = "請輸入名稱") @Size(max = 20, message = "名稱最多 20 字") String label,
            @NotNull(message = "請選位置") Double latitude,
            @NotNull(message = "請選位置") Double longitude,
            Integer radiusM) {
    }

    /** limit：目前方案能設幾個 / limit: how many the current plan allows */
    public record ZoneList(int limit, List<ZoneView> zones) {
    }

    public record BlockRequest(@NotBlank(message = "請輸入要封鎖的 @ID") String username) {
    }

    public record BlockedView(long userId, String username, String displayName, String avatarUrl, Instant blockedAt) {
    }

    // ===== 偏好設定 / Preferences =====

    public record PreferencesView(String language, String distanceUnit, String timeZone, String theme,
                                  String mapStyle, List<String> defaultLayers, String photoQuality,
                                  boolean autoBackup, boolean wifiOnlyUpload, Instant updatedAt) {
    }

    /**
     * language：zh-TW、en；distanceUnit：KM、MI；theme：SYSTEM、LIGHT、DARK；mapStyle：STANDARD、TERRAIN、MINIMAL；
     * defaultLayers：PLACES、CHECKINS、FRIENDS、EVENTS、HEATMAP；photoQuality：ORIGINAL（Pro）、COMPRESSED
     */
    /**
     * 規格第 4 節的 /api/me/settings（/api/me/preferences 的精簡版）：theme SYSTEM／LIGHT／DARK、language ZH_TW／EN、
     * distanceUnit KM／MI。PUT 是整筆取代，三個都要送。
     * The spec's /api/me/settings, a slim view of /api/me/preferences. PUT replaces all three, so all are required.
     */
    public record AppSettings(
            @NotBlank(message = "請選外觀") String theme,
            @NotBlank(message = "請選語言") String language,
            @NotBlank(message = "請選距離單位") String distanceUnit) {
    }

    /** 規格的 DELETE /api/me：輸入目前密碼 / The spec's DELETE /api/me body: the current password */
    public record DeleteWithPasswordRequest(@NotBlank(message = "請輸入密碼") String password) {
    }

    public record PreferencesUpdate(String language, String distanceUnit, String timeZone, String theme,
                                    String mapStyle, List<String> defaultLayers, String photoQuality,
                                    Boolean autoBackup, Boolean wifiOnlyUpload) {
    }

    // ===== 通知設定 / Notification settings =====

    public record NotificationChannelView(String type, String label, boolean push, boolean email,
                                          boolean configurable) {
    }

    public record QuietHours(boolean enabled, LocalTime start, LocalTime end) {
    }

    public record NotificationSettingsView(List<NotificationChannelView> channels, QuietHours quietHours) {
    }

    public record NotificationChannelUpdate(@NotBlank String type, Boolean push, Boolean email) {
    }

    /** start／end 格式 "22:00" / start and end look like "22:00" */
    public record QuietHoursUpdate(Boolean enabled, LocalTime start, LocalTime end) {
    }

    public record NotificationSettingsUpdate(List<NotificationChannelUpdate> channels, QuietHoursUpdate quietHours) {
    }

    // ===== 訂閱與付款 / Subscription and payments =====

    /** billingPeriod：MONTH、YEAR 或 null（免費）/ MONTH, YEAR or null for the free plan */
    public record PlanView(String code, String name, int priceTwd, String billingPeriod, List<String> features,
                           Plan.Entitlements entitlements) {
        static PlanView of(Plan p) {
            Period period = p.period();
            String billing = period == null ? null : period.getYears() > 0 ? "YEAR" : "MONTH";
            return new PlanView(p.name(), p.displayName(), p.priceTwd(), billing, p.features(), p.entitlements());
        }
    }

    /** status：NONE、ACTIVE、CANCELED、EXPIRED、PAST_DUE */
    public record SubscriptionView(String plan, String planName, String status, boolean autoRenew,
                                   Instant currentPeriodEnd, Instant nextBillingAt, String cardBrand,
                                   String cardLast4, Plan.Entitlements entitlements) {
    }

    /** 模擬金流，測試卡號見 MockPaymentGateway / Mock gateway; see MockPaymentGateway for test cards */
    public record CheckoutRequest(
            @NotBlank(message = "請選方案") String plan,
            @NotBlank(message = "請輸入卡號") String cardNumber,
            int expMonth,
            int expYear,
            @NotBlank(message = "請輸入安全碼") String cvc) {
    }

    public record PaymentView(long id, String plan, String planName, String kind, int amountTwd, String status,
                              String cardBrand, String cardLast4, String transactionId, String failureReason,
                              Instant createdAt) {
        static PaymentView of(Payment p) {
            return new PaymentView(p.getId(), p.getPlan().name(), p.getPlan().displayName(), p.getKind().name(),
                    p.getAmountTwd(), p.getStatus().name(), p.getCardBrand(), p.getCardLast4(), p.getTransactionId(),
                    p.getFailureReason(), p.getCreatedAt());
        }
    }

    // ===== 帳號管理 / Account management =====

    /** 二次確認：輸入自己的 @ID / Second confirmation: type your own @username */
    public record DeleteAccountRequest(@NotBlank(message = "請輸入你的使用者名稱確認") String confirmUsername) {
    }

    public record AccountStatusResponse(String status, String message, Instant deletionScheduledAt) {
    }

    // ===== 支援 / Support =====

    /** category：BUG（回報問題）、SUGGESTION（意見回饋）、OTHER */
    public record FeedbackRequest(
            @NotBlank(message = "請選類別") String category,
            @NotBlank(message = "請輸入內容") @Size(max = 1000, message = "最多 1000 字") String message,
            @Size(max = 20) String appVersion,
            @Size(max = 60) String deviceModel) {
    }
}

package com.sportmap.profile;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.ApiException;
import com.sportmap.profile.ProfileDtos.NotificationChannelUpdate;
import com.sportmap.profile.ProfileDtos.NotificationChannelView;
import com.sportmap.profile.ProfileDtos.NotificationSettingsUpdate;
import com.sportmap.profile.ProfileDtos.NotificationSettingsView;
import com.sportmap.profile.ProfileDtos.AppSettings;
import com.sportmap.profile.ProfileDtos.PreferencesUpdate;
import com.sportmap.profile.ProfileDtos.PreferencesView;
import com.sportmap.profile.ProfileDtos.QuietHours;

/**
 * 偏好設定與通知設定。每次修改只送改動的欄位，回傳完整的新設定（App 顯示「已更新」）。
 * Preferences and notification settings. Each change sends only what changed and gets the full new settings back.
 */
@Service
public class SettingsService {

    private static final Set<String> LANGUAGES = Set.of("zh-TW", "en");
    private static final Set<String> UNITS = Set.of("KM", "MI");
    private static final Set<String> THEMES = Set.of("SYSTEM", "LIGHT", "DARK");
    private static final Set<String> MAP_STYLES = Set.of("STANDARD", "TERRAIN", "MINIMAL");
    private static final Set<String> LAYERS = Set.of("PLACES", "CHECKINS", "FRIENDS", "EVENTS", "HEATMAP");
    private static final Set<String> PHOTO_QUALITIES = Set.of("ORIGINAL", "COMPRESSED");

    private final UserPreferencesRepository preferences;
    private final NotificationPreferenceRepository notificationPrefs;
    private final SubscriptionService subscriptions;

    public SettingsService(UserPreferencesRepository preferences, NotificationPreferenceRepository notificationPrefs,
                           SubscriptionService subscriptions) {
        this.preferences = preferences;
        this.notificationPrefs = notificationPrefs;
        this.subscriptions = subscriptions;
    }

    // ===== 偏好設定 / Preferences =====

    @Transactional(readOnly = true)
    public UserPreferences preferencesOf(long userId) {
        return preferences.findById(userId).orElseGet(() -> new UserPreferences(userId));
    }

    // ===== 規格的 /api/me/settings / The spec's /api/me/settings =====

    @Transactional(readOnly = true)
    public AppSettings appSettings(long userId) {
        UserPreferences p = preferencesOf(userId);
        return new AppSettings(p.getTheme(), "en".equals(p.getLanguage()) ? "EN" : "ZH_TW", p.getDistanceUnit());
    }

    /** 整筆取代三個設定，其他偏好不動 / Replaces the three settings; other preferences stay as they are */
    @Transactional
    public AppSettings updateAppSettings(long userId, AppSettings req) {
        String language = switch (req.language().trim().toUpperCase(Locale.ROOT)) {
            case "ZH_TW" -> "zh-TW";
            case "EN" -> "en";
            default -> throw invalid("language");
        };
        update(userId, new PreferencesUpdate(language, req.distanceUnit(), null, req.theme(), null, null, null, null,
                null));
        return appSettings(userId);
    }

    @Transactional(readOnly = true)
    public PreferencesView view(long userId) {
        return toView(preferencesOf(userId));
    }

    @Transactional
    public PreferencesView update(long userId, PreferencesUpdate req) {
        UserPreferences p = preferencesOf(userId);
        if (req.language() != null) {
            p.setLanguage(oneOf(req.language().trim(), LANGUAGES, "language"));
        }
        if (req.distanceUnit() != null) {
            p.setDistanceUnit(oneOf(req.distanceUnit().trim().toUpperCase(Locale.ROOT), UNITS, "distanceUnit"));
        }
        if (req.timeZone() != null) {
            try {
                p.setTimeZone(ZoneId.of(req.timeZone().trim()).getId());
            } catch (RuntimeException e) {
                throw invalid("timeZone");
            }
        }
        if (req.theme() != null) {
            p.setTheme(oneOf(req.theme().trim().toUpperCase(Locale.ROOT), THEMES, "theme"));
        }
        if (req.mapStyle() != null) {
            p.setMapStyle(oneOf(req.mapStyle().trim().toUpperCase(Locale.ROOT), MAP_STYLES, "mapStyle"));
        }
        if (req.defaultLayers() != null) {
            Set<String> layers = new LinkedHashSet<>();
            for (String layer : req.defaultLayers()) {
                layers.add(oneOf(layer.trim().toUpperCase(Locale.ROOT), LAYERS, "defaultLayers"));
            }
            p.setDefaultLayers(String.join(",", layers));
        }
        if (req.photoQuality() != null) {
            String quality = oneOf(req.photoQuality().trim().toUpperCase(Locale.ROOT), PHOTO_QUALITIES, "photoQuality");
            if (quality.equals("ORIGINAL") && !subscriptions.entitlements(userId).originalPhotoUpload()) {
                throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PLAN_REQUIRED", "原圖上傳是 Pro 功能",
                        Map.of("feature", "originalPhotoUpload"));
            }
            p.setPhotoQuality(quality);
        }
        if (req.autoBackup() != null) {
            p.setAutoBackup(req.autoBackup());
        }
        if (req.wifiOnlyUpload() != null) {
            p.setWifiOnlyUpload(req.wifiOnlyUpload());
        }
        return toView(preferences.save(p));
    }

    private static PreferencesView toView(UserPreferences p) {
        List<String> layers = p.getDefaultLayers().isBlank() ? List.of() : Arrays.asList(p.getDefaultLayers().split(","));
        return new PreferencesView(p.getLanguage(), p.getDistanceUnit(), p.getTimeZone(), p.getTheme(), p.getMapStyle(),
                layers, p.getPhotoQuality(), p.isAutoBackup(), p.isWifiOnlyUpload(), p.getUpdatedAt());
    }

    // ===== 通知設定 / Notification settings =====

    @Transactional(readOnly = true)
    public NotificationSettingsView notificationSettings(long userId) {
        List<NotificationPreference> saved = notificationPrefs.findByUserId(userId);
        List<NotificationChannelView> channels = new ArrayList<>();
        for (NotificationType type : NotificationType.values()) {
            NotificationPreference pref = saved.stream().filter(p -> p.getType() == type).findFirst()
                    .orElseGet(() -> new NotificationPreference(userId, type));
            boolean push = !type.configurable() || pref.isPushEnabled();
            boolean email = !type.configurable() || pref.isEmailEnabled();
            channels.add(new NotificationChannelView(type.name(), type.label(), push, email, type.configurable()));
        }
        UserPreferences p = preferencesOf(userId);
        return new NotificationSettingsView(channels, new QuietHours(p.isDndEnabled(), p.getDndStart(), p.getDndEnd()));
    }

    @Transactional
    public NotificationSettingsView updateNotificationSettings(long userId, NotificationSettingsUpdate req) {
        if (req.channels() != null) {
            for (NotificationChannelUpdate c : req.channels()) {
                NotificationType type;
                try {
                    type = NotificationType.valueOf(c.type().trim().toUpperCase(Locale.ROOT));
                } catch (RuntimeException e) {
                    throw invalid("channels.type");
                }
                if (!type.configurable()) {
                    throw ApiException.badRequest("NOT_CONFIGURABLE", "「" + type.label() + "」通知不能關閉");
                }
                NotificationPreference pref = notificationPrefs.findByUserIdAndType(userId, type)
                        .orElseGet(() -> new NotificationPreference(userId, type));
                if (c.push() != null) {
                    pref.setPushEnabled(c.push());
                }
                if (c.email() != null) {
                    pref.setEmailEnabled(c.email());
                }
                notificationPrefs.save(pref);
            }
        }
        if (req.quietHours() != null) {
            UserPreferences p = preferencesOf(userId);
            if (req.quietHours().enabled() != null) {
                p.setDndEnabled(req.quietHours().enabled());
            }
            if (req.quietHours().start() != null) {
                p.setDndStart(req.quietHours().start());
            }
            if (req.quietHours().end() != null) {
                p.setDndEnd(req.quietHours().end());
            }
            preferences.save(p);
        }
        return notificationSettings(userId);
    }

    private static String oneOf(String value, Set<String> allowed, String field) {
        if (!allowed.contains(value)) {
            throw invalid(field);
        }
        return value;
    }

    private static ApiException invalid(String field) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALUE_INVALID", field + " 的值不正確", Map.of("field", field));
    }
}

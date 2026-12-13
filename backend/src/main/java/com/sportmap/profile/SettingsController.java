package com.sportmap.profile;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthPrincipal;
import com.sportmap.profile.ProfileDtos.BlockRequest;
import com.sportmap.profile.ProfileDtos.BlockedView;
import com.sportmap.profile.ProfileDtos.NotificationSettingsUpdate;
import com.sportmap.profile.ProfileDtos.NotificationSettingsView;
import com.sportmap.profile.ProfileDtos.AppSettings;
import com.sportmap.profile.ProfileDtos.PreferencesUpdate;
import com.sportmap.profile.ProfileDtos.PreferencesView;
import com.sportmap.profile.ProfileDtos.PrivacyUpdate;
import com.sportmap.profile.ProfileDtos.PrivacyView;
import com.sportmap.profile.ProfileDtos.ZoneList;
import com.sportmap.profile.ProfileDtos.ZoneRequest;

import jakarta.validation.Valid;

/**
 * 設定 → 隱私、通知、偏好設定（全部要登入）。PUT 只送有改的欄位，回傳完整設定。
 * Settings → privacy, notifications and preferences (signed in). PUT sends only changed fields.
 *
 * GET/PUT /api/me/privacy                    公開範圍、加好友、排行榜 / Visibility, friend requests, leaderboard
 * GET     /api/me/privacy-zones              隱私區域列表＋方案上限 / Zones and plan limit
 * POST    /api/me/privacy-zones              新增隱私區域 / Add a zone
 * DELETE  /api/me/privacy-zones/{id}         刪除隱私區域 / Delete a zone
 * GET     /api/me/blocks                     封鎖名單 / Block list
 * POST    /api/me/blocks                     封鎖 {"username":"@xxx"} / Block someone
 * DELETE  /api/me/blocks/{userId}            解除封鎖 / Unblock
 * GET/PUT /api/me/notification-settings      推播／Email 開關、勿擾時段 / Push and email switches, quiet hours
 * GET/PUT /api/me/preferences                語言、單位、時區、深色模式、地圖、照片品質 / Language, units, theme…
 * GET/PUT /api/me/settings                   規格版：只有外觀、語言、單位，PUT 整筆取代 / Spec version: theme, language, unit
 */
@RestController
@RequestMapping("/api/me")
public class SettingsController {

    private final PrivacyService privacy;
    private final SettingsService settings;

    public SettingsController(PrivacyService privacy, SettingsService settings) {
        this.privacy = privacy;
        this.settings = settings;
    }

    // ===== 規格的外觀、語言、單位 / The spec's theme, language and unit =====

    @GetMapping("/settings")
    public AppSettings appSettings(@AuthenticationPrincipal AuthPrincipal me) {
        return settings.appSettings(me.userId());
    }

    @PutMapping("/settings")
    public AppSettings updateAppSettings(@AuthenticationPrincipal AuthPrincipal me,
                                         @Valid @RequestBody AppSettings req) {
        return settings.updateAppSettings(me.userId(), req);
    }

    // ===== 隱私 / Privacy =====

    @GetMapping("/privacy")
    public PrivacyView privacy(@AuthenticationPrincipal AuthPrincipal me) {
        return privacy.view(me.userId());
    }

    @PutMapping("/privacy")
    public PrivacyView updatePrivacy(@AuthenticationPrincipal AuthPrincipal me, @RequestBody PrivacyUpdate req) {
        return privacy.update(me.userId(), req);
    }

    @GetMapping("/privacy-zones")
    public ZoneList zones(@AuthenticationPrincipal AuthPrincipal me) {
        return privacy.zones(me.userId());
    }

    @PostMapping("/privacy-zones")
    public ZoneList addZone(@AuthenticationPrincipal AuthPrincipal me, @Valid @RequestBody ZoneRequest req) {
        return privacy.addZone(me.userId(), req);
    }

    @DeleteMapping("/privacy-zones/{id}")
    public ZoneList deleteZone(@AuthenticationPrincipal AuthPrincipal me, @PathVariable long id) {
        return privacy.deleteZone(me.userId(), id);
    }

    @GetMapping("/blocks")
    public List<BlockedView> blocks(@AuthenticationPrincipal AuthPrincipal me) {
        return privacy.blocked(me.userId());
    }

    @PostMapping("/blocks")
    public List<BlockedView> block(@AuthenticationPrincipal AuthPrincipal me, @Valid @RequestBody BlockRequest req) {
        return privacy.block(me.userId(), req.username());
    }

    @DeleteMapping("/blocks/{userId}")
    public List<BlockedView> unblock(@AuthenticationPrincipal AuthPrincipal me, @PathVariable long userId) {
        return privacy.unblock(me.userId(), userId);
    }

    // ===== 通知設定 / Notification settings =====

    @GetMapping("/notification-settings")
    public NotificationSettingsView notificationSettings(@AuthenticationPrincipal AuthPrincipal me) {
        return settings.notificationSettings(me.userId());
    }

    @PutMapping("/notification-settings")
    public NotificationSettingsView updateNotificationSettings(@AuthenticationPrincipal AuthPrincipal me,
                                                               @Valid @RequestBody NotificationSettingsUpdate req) {
        return settings.updateNotificationSettings(me.userId(), req);
    }

    // ===== 偏好設定 / Preferences =====

    @GetMapping("/preferences")
    public PreferencesView preferences(@AuthenticationPrincipal AuthPrincipal me) {
        return settings.view(me.userId());
    }

    @PutMapping("/preferences")
    public PreferencesView updatePreferences(@AuthenticationPrincipal AuthPrincipal me,
                                             @RequestBody PreferencesUpdate req) {
        return settings.update(me.userId(), req);
    }
}

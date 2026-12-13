package com.sportmap.profile;

import java.time.Instant;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * 偏好設定（語言、單位、時區、深色模式、地圖、照片品質、備份、勿擾時段）。對應資料表 user_preferences。
 * Preferences: language, units, time zone, theme, map, photo quality, backup and quiet hours.
 * 沒存過的使用者用預設值 / Users without a row get the defaults.
 */
@Entity
@Table(name = "user_preferences")
public class UserPreferences {

    @Id
    private Long userId;

    // zh-TW 或 en / zh-TW or en
    @Column(nullable = false, length = 10)
    private String language = "zh-TW";

    // KM 或 MI / KM or MI
    @Column(nullable = false, length = 4)
    private String distanceUnit = "KM";

    @Column(nullable = false, length = 40)
    private String timeZone = "Asia/Taipei";

    // SYSTEM（跟手機）、LIGHT、DARK / Follow the phone, light or dark
    @Column(nullable = false, length = 10)
    private String theme = "SYSTEM";

    // 地圖樣式：STANDARD（手繪台灣）、TERRAIN、MINIMAL / Map style
    @Column(nullable = false, length = 12)
    private String mapStyle = "STANDARD";

    // 預設顯示的圖層，逗號分隔 / Default layers, comma separated
    @Column(nullable = false, length = 100)
    private String defaultLayers = "PLACES,CHECKINS";

    // ORIGINAL（原圖，Pro）或 COMPRESSED / Original (Pro) or compressed photo uploads
    @Column(nullable = false, length = 12)
    private String photoQuality = "COMPRESSED";

    @Column(nullable = false)
    private boolean autoBackup = true;

    @Column(nullable = false)
    private boolean wifiOnlyUpload = true;

    // 勿擾時段：這段時間不跳推播（通知中心照樣收到）/ Quiet hours: no pop-ups, notifications still arrive
    @Column(nullable = false)
    private boolean dndEnabled;

    @Column(nullable = false)
    private LocalTime dndStart = LocalTime.of(22, 0);

    @Column(nullable = false)
    private LocalTime dndEnd = LocalTime.of(7, 0);

    @Column(nullable = false)
    private Instant updatedAt;

    protected UserPreferences() {
    }

    public UserPreferences(Long userId) {
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    /** 某個時間是否在勿擾時段內（可跨午夜）/ Whether a local time falls in quiet hours (may wrap past midnight) */
    public boolean isQuietAt(LocalTime time) {
        if (!dndEnabled || dndStart.equals(dndEnd)) {
            return false;
        }
        if (dndStart.isBefore(dndEnd)) {
            return !time.isBefore(dndStart) && time.isBefore(dndEnd);
        }
        return !time.isBefore(dndStart) || time.isBefore(dndEnd);
    }

    public Long getUserId() {
        return userId;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getDistanceUnit() {
        return distanceUnit;
    }

    public void setDistanceUnit(String distanceUnit) {
        this.distanceUnit = distanceUnit;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getMapStyle() {
        return mapStyle;
    }

    public void setMapStyle(String mapStyle) {
        this.mapStyle = mapStyle;
    }

    public String getDefaultLayers() {
        return defaultLayers;
    }

    public void setDefaultLayers(String defaultLayers) {
        this.defaultLayers = defaultLayers;
    }

    public String getPhotoQuality() {
        return photoQuality;
    }

    public void setPhotoQuality(String photoQuality) {
        this.photoQuality = photoQuality;
    }

    public boolean isAutoBackup() {
        return autoBackup;
    }

    public void setAutoBackup(boolean autoBackup) {
        this.autoBackup = autoBackup;
    }

    public boolean isWifiOnlyUpload() {
        return wifiOnlyUpload;
    }

    public void setWifiOnlyUpload(boolean wifiOnlyUpload) {
        this.wifiOnlyUpload = wifiOnlyUpload;
    }

    public boolean isDndEnabled() {
        return dndEnabled;
    }

    public void setDndEnabled(boolean dndEnabled) {
        this.dndEnabled = dndEnabled;
    }

    public LocalTime getDndStart() {
        return dndStart;
    }

    public void setDndStart(LocalTime dndStart) {
        this.dndStart = dndStart;
    }

    public LocalTime getDndEnd() {
        return dndEnd;
    }

    public void setDndEnd(LocalTime dndEnd) {
        this.dndEnd = dndEnd;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

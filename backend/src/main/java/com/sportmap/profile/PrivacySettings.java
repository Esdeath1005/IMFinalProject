package com.sportmap.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * 隱私設定。對應資料表 privacy_settings（沒存過的使用者用預設值）。
 * Privacy settings. Maps to privacy_settings; users without a row get the defaults.
 *
 * 規則：各項內容的公開範圍不會比「個人頁公開範圍」更寬。例如個人頁是「僅好友」，照片設「公開」也只有好友看得到。
 * Rule: a section is never more visible than the profile itself. With a friends-only profile,
 * photos set to public are still friends-only.
 */
@Entity
@Table(name = "privacy_settings")
public class PrivacySettings {

    /** 公開範圍，越後面越私密 / Visibility, from widest to narrowest */
    public enum Visibility {
        PUBLIC, FRIENDS, PRIVATE;

        /** 取兩者中較私密的 / The narrower of two */
        public Visibility narrower(Visibility other) {
            return this.ordinal() >= other.ordinal() ? this : other;
        }
    }

    /** 誰可以加我好友 / Who may send friend requests */
    public enum FriendRequestPolicy {
        EVERYONE, FRIENDS_OF_FRIENDS, NOBODY
    }

    /** 誰會在排行榜看到我 / Who sees me on leaderboards */
    public enum LeaderboardAudience {
        EVERYONE, FRIENDS, NOBODY
    }

    /** 可以分開設定的內容 / Sections with their own visibility */
    public enum Section {
        FOOTPRINTS, PHOTOS, STATS, BADGES
    }

    @Id
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility profileVisibility = Visibility.PUBLIC;

    // 足跡地圖（打卡位置）/ Footprint map (check-in locations)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility footprintVisibility = Visibility.FRIENDS;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility photosVisibility = Visibility.FRIENDS;

    // 活動數據（距離、爬升、次數）/ Activity stats (distance, climb, counts)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility statsVisibility = Visibility.PUBLIC;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility badgesVisibility = Visibility.PUBLIC;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FriendRequestPolicy friendRequestPolicy = FriendRequestPolicy.EVERYONE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LeaderboardAudience leaderboardAudience = LeaderboardAudience.EVERYONE;

    // 能不能用 @ID 或暱稱搜尋到我 / Whether others can find me by @username or name
    @Column(nullable = false)
    private boolean searchable = true;

    // 揪團進行中分享即時位置給同團成員 / Share live location with group members during a group activity
    @Column(nullable = false)
    private boolean shareLiveLocationInGroups = true;

    @Column(nullable = false)
    private Instant updatedAt;

    protected PrivacySettings() {
    }

    public PrivacySettings(Long userId) {
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    /** 某項內容實際的公開範圍（套用個人頁上限）/ Effective visibility of a section, capped by the profile */
    public Visibility effective(Section section) {
        Visibility own = switch (section) {
            case FOOTPRINTS -> footprintVisibility;
            case PHOTOS -> photosVisibility;
            case STATS -> statsVisibility;
            case BADGES -> badgesVisibility;
        };
        return own.narrower(profileVisibility);
    }

    public Long getUserId() {
        return userId;
    }

    public Visibility getProfileVisibility() {
        return profileVisibility;
    }

    public void setProfileVisibility(Visibility profileVisibility) {
        this.profileVisibility = profileVisibility;
    }

    public Visibility getFootprintVisibility() {
        return footprintVisibility;
    }

    public void setFootprintVisibility(Visibility footprintVisibility) {
        this.footprintVisibility = footprintVisibility;
    }

    public Visibility getPhotosVisibility() {
        return photosVisibility;
    }

    public void setPhotosVisibility(Visibility photosVisibility) {
        this.photosVisibility = photosVisibility;
    }

    public Visibility getStatsVisibility() {
        return statsVisibility;
    }

    public void setStatsVisibility(Visibility statsVisibility) {
        this.statsVisibility = statsVisibility;
    }

    public Visibility getBadgesVisibility() {
        return badgesVisibility;
    }

    public void setBadgesVisibility(Visibility badgesVisibility) {
        this.badgesVisibility = badgesVisibility;
    }

    public FriendRequestPolicy getFriendRequestPolicy() {
        return friendRequestPolicy;
    }

    public void setFriendRequestPolicy(FriendRequestPolicy friendRequestPolicy) {
        this.friendRequestPolicy = friendRequestPolicy;
    }

    public LeaderboardAudience getLeaderboardAudience() {
        return leaderboardAudience;
    }

    public void setLeaderboardAudience(LeaderboardAudience leaderboardAudience) {
        this.leaderboardAudience = leaderboardAudience;
    }

    public boolean isSearchable() {
        return searchable;
    }

    public void setSearchable(boolean searchable) {
        this.searchable = searchable;
    }

    public boolean isShareLiveLocationInGroups() {
        return shareLiveLocationInGroups;
    }

    public void setShareLiveLocationInGroups(boolean shareLiveLocationInGroups) {
        this.shareLiveLocationInGroups = shareLiveLocationInGroups;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

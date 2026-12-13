package com.sportmap.profile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.auth.UsernameRules;
import com.sportmap.common.ApiException;
import com.sportmap.profile.PrivacySettings.Section;
import com.sportmap.profile.PrivacySettings.Visibility;
import com.sportmap.profile.ProfileDtos.BlockedView;
import com.sportmap.profile.ProfileDtos.PrivacyUpdate;
import com.sportmap.profile.ProfileDtos.PrivacyView;
import com.sportmap.profile.ProfileDtos.ZoneList;
import com.sportmap.profile.ProfileDtos.ZoneRequest;
import com.sportmap.profile.ProfileDtos.ZoneView;

/**
 * 隱私：公開範圍、隱私區域、封鎖。也提供給其他工作包判斷「這個人看不看得到」。
 * Privacy: visibility, privacy zones and blocking. Also answers "may this viewer see it?" for other packages.
 *
 * 其他工作包怎麼用 / How other packages use it:
 * - 看別人的足跡前：privacyService.canView(ownerId, viewerId, Section.FOOTPRINTS)
 * - 顯示別人的打卡位置：privacyService.shouldHideLocation(ownerId, viewerId, lat, lng) 為 true 就不要給精確座標
 * - 排行榜：privacyService.showOnLeaderboard(ownerId, viewerId)
 * - 加好友前：privacyService.canSendFriendRequest(targetId, requesterId)
 * - 動態、留言：privacyService.isBlockedEitherWay(a, b) 為 true 就不要顯示
 */
@Service
public class PrivacyService {

    public static final int DEFAULT_ZONE_RADIUS = 500;

    private final PrivacySettingsRepository settings;
    private final PrivacyZoneRepository zones;
    private final BlockedUserRepository blocks;
    private final UserRepository users;
    private final SubscriptionService subscriptions;
    private final ObjectProvider<FriendshipChecker> friendship;

    public PrivacyService(PrivacySettingsRepository settings, PrivacyZoneRepository zones, BlockedUserRepository blocks,
                          UserRepository users, SubscriptionService subscriptions,
                          ObjectProvider<FriendshipChecker> friendship) {
        this.settings = settings;
        this.zones = zones;
        this.blocks = blocks;
        this.users = users;
        this.subscriptions = subscriptions;
        this.friendship = friendship;
    }

    // ===== 公開範圍 / Visibility =====

    @Transactional(readOnly = true)
    public PrivacySettings settingsOf(long userId) {
        return settings.findById(userId).orElseGet(() -> new PrivacySettings(userId));
    }

    @Transactional(readOnly = true)
    public PrivacyView view(long userId) {
        return toView(settingsOf(userId));
    }

    @Transactional
    public PrivacyView update(long userId, PrivacyUpdate req) {
        PrivacySettings s = settingsOf(userId);
        if (req.profileVisibility() != null) {
            s.setProfileVisibility(parse(Visibility.class, req.profileVisibility(), "profileVisibility"));
        }
        if (req.footprintVisibility() != null) {
            s.setFootprintVisibility(parse(Visibility.class, req.footprintVisibility(), "footprintVisibility"));
        }
        if (req.photosVisibility() != null) {
            s.setPhotosVisibility(parse(Visibility.class, req.photosVisibility(), "photosVisibility"));
        }
        if (req.statsVisibility() != null) {
            s.setStatsVisibility(parse(Visibility.class, req.statsVisibility(), "statsVisibility"));
        }
        if (req.badgesVisibility() != null) {
            s.setBadgesVisibility(parse(Visibility.class, req.badgesVisibility(), "badgesVisibility"));
        }
        if (req.friendRequestPolicy() != null) {
            s.setFriendRequestPolicy(parse(PrivacySettings.FriendRequestPolicy.class, req.friendRequestPolicy(),
                    "friendRequestPolicy"));
        }
        if (req.leaderboardAudience() != null) {
            s.setLeaderboardAudience(parse(PrivacySettings.LeaderboardAudience.class, req.leaderboardAudience(),
                    "leaderboardAudience"));
        }
        if (req.searchable() != null) {
            s.setSearchable(req.searchable());
        }
        if (req.shareLiveLocationInGroups() != null) {
            s.setShareLiveLocationInGroups(req.shareLiveLocationInGroups());
        }
        return toView(settings.save(s));
    }

    private static PrivacyView toView(PrivacySettings s) {
        Map<String, String> effective = new LinkedHashMap<>();
        for (Section section : Section.values()) {
            effective.put(section.name(), s.effective(section).name());
        }
        return new PrivacyView(s.getProfileVisibility().name(), s.getFootprintVisibility().name(),
                s.getPhotosVisibility().name(), s.getStatsVisibility().name(), s.getBadgesVisibility().name(),
                s.getFriendRequestPolicy().name(), s.getLeaderboardAudience().name(), s.isSearchable(),
                s.isShareLiveLocationInGroups(), effective, s.getUpdatedAt());
    }

    // ===== 給其他工作包的判斷 / Checks for other packages =====

    /** 兩人關係：SELF、FRIEND、STRANGER（viewerId 為 null＝沒登入）/ Relationship; viewerId null means signed out */
    public String relationship(long ownerId, Long viewerId) {
        if (viewerId != null && viewerId == ownerId) {
            return "SELF";
        }
        if (viewerId != null && friends(ownerId, viewerId)) {
            return "FRIEND";
        }
        return "STRANGER";
    }

    @Transactional(readOnly = true)
    public boolean canViewProfile(long ownerId, Long viewerId) {
        if (viewerId != null && viewerId == ownerId) {
            return true;
        }
        if (!isActive(ownerId) || (viewerId != null && isBlockedEitherWay(ownerId, viewerId))) {
            return false;
        }
        return allowed(settingsOf(ownerId).getProfileVisibility(), ownerId, viewerId);
    }

    /** viewer 能不能看 owner 的某個區塊 / Whether viewer may see one of owner's sections */
    @Transactional(readOnly = true)
    public boolean canView(long ownerId, Long viewerId, Section section) {
        if (viewerId != null && viewerId == ownerId) {
            return true;
        }
        if (!isActive(ownerId) || (viewerId != null && isBlockedEitherWay(ownerId, viewerId))) {
            return false;
        }
        return allowed(settingsOf(ownerId).effective(section), ownerId, viewerId);
    }

    /** 以「如果我是 viewer」的身分預覽（個人頁預覽用）/ Preview as a stranger or a friend */
    public boolean canViewAs(long ownerId, Section section, boolean asFriend) {
        Visibility v = section == null ? settingsOf(ownerId).getProfileVisibility() : settingsOf(ownerId).effective(section);
        return v == Visibility.PUBLIC || (v == Visibility.FRIENDS && asFriend);
    }

    @Transactional(readOnly = true)
    public boolean showOnLeaderboard(long ownerId, Long viewerId) {
        if (viewerId != null && viewerId == ownerId) {
            return true;
        }
        if (!isActive(ownerId) || (viewerId != null && isBlockedEitherWay(ownerId, viewerId))) {
            return false;
        }
        return switch (settingsOf(ownerId).getLeaderboardAudience()) {
            case EVERYONE -> true;
            case FRIENDS -> viewerId != null && friends(ownerId, viewerId);
            case NOBODY -> false;
        };
    }

    @Transactional(readOnly = true)
    public boolean canSendFriendRequest(long targetId, long requesterId) {
        if (targetId == requesterId || !isActive(targetId) || isBlockedEitherWay(targetId, requesterId)) {
            return false;
        }
        return switch (settingsOf(targetId).getFriendRequestPolicy()) {
            case EVERYONE -> true;
            case FRIENDS_OF_FRIENDS -> checker().haveMutualFriend(targetId, requesterId);
            case NOBODY -> false;
        };
    }

    /** owner 的這個位置要不要對 viewer 隱藏（在隱私區域內）/ Hide this location from viewer (inside a privacy zone) */
    @Transactional(readOnly = true)
    public boolean shouldHideLocation(long ownerId, Long viewerId, double lat, double lng) {
        if (viewerId != null && viewerId == ownerId) {
            return false;
        }
        return isInsidePrivacyZone(ownerId, lat, lng);
    }

    @Transactional(readOnly = true)
    public boolean isInsidePrivacyZone(long userId, double lat, double lng) {
        return zones.findByUserIdOrderByIdAsc(userId).stream().anyMatch(z -> z.contains(lat, lng));
    }

    public boolean isBlockedEitherWay(long a, long b) {
        return blocks.existsByUserIdAndBlockedUserId(a, b) || blocks.existsByUserIdAndBlockedUserId(b, a);
    }

    private boolean allowed(Visibility v, long ownerId, Long viewerId) {
        return switch (v) {
            case PUBLIC -> true;
            case FRIENDS -> viewerId != null && friends(ownerId, viewerId);
            case PRIVATE -> false;
        };
    }

    private boolean friends(long a, long b) {
        return checker().areFriends(a, b);
    }

    private FriendshipChecker checker() {
        return friendship.getIfAvailable(() -> (a, b) -> false);
    }

    private boolean isActive(long userId) {
        return users.findById(userId).map(u -> u.getStatus() == User.Status.ACTIVE).orElse(false);
    }

    // ===== 隱私區域 / Privacy zones =====

    @Transactional(readOnly = true)
    public ZoneList zones(long userId) {
        List<ZoneView> list = zones.findByUserIdOrderByIdAsc(userId).stream().map(PrivacyService::toView).toList();
        return new ZoneList(subscriptions.entitlements(userId).privacyZoneLimit(), list);
    }

    @Transactional
    public ZoneList addZone(long userId, ZoneRequest req) {
        int limit = subscriptions.entitlements(userId).privacyZoneLimit();
        if (zones.countByUserId(userId) >= limit) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PLAN_LIMIT",
                    limit == 1 ? "免費方案只能設 1 個隱私區域，升級 Pro 可以設 5 個" : "最多只能設 " + limit + " 個隱私區域",
                    Map.of("limit", limit));
        }
        double lat = req.latitude();
        double lng = req.longitude();
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw ApiException.badRequest("LOCATION_INVALID", "位置不正確");
        }
        int radius = req.radiusM() == null ? DEFAULT_ZONE_RADIUS : req.radiusM();
        if (radius < 200 || radius > 1600) {
            throw ApiException.badRequest("RADIUS_INVALID", "半徑要在 200～1600 公尺之間");
        }
        zones.save(new PrivacyZone(userId, req.label().trim(), lat, lng, radius));
        return zones(userId);
    }

    @Transactional
    public ZoneList deleteZone(long userId, long zoneId) {
        PrivacyZone zone = zones.findById(zoneId).filter(z -> z.getUserId() == userId)
                .orElseThrow(() -> ApiException.notFound("ZONE_NOT_FOUND", "找不到這個隱私區域"));
        zones.delete(zone);
        return zones(userId);
    }

    private static ZoneView toView(PrivacyZone z) {
        return new ZoneView(z.getId(), z.getLabel(), z.getLatitude(), z.getLongitude(), z.getRadiusM(), z.getCreatedAt());
    }

    // ===== 封鎖 / Blocking =====

    @Transactional(readOnly = true)
    public List<BlockedView> blocked(long userId) {
        return blocks.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(b -> users.findById(b.getBlockedUserId())
                        .map(u -> new BlockedView(u.getId(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl(),
                                b.getCreatedAt()))
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Transactional
    public List<BlockedView> block(long userId, String rawUsername) {
        String username = UsernameRules.normalize(rawUsername);
        User target = users.findByUsername(username).filter(u -> u.getStatus() != User.Status.DELETED)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "找不到 @" + username));
        if (target.getId() == userId) {
            throw ApiException.badRequest("CANNOT_BLOCK_SELF", "不能封鎖自己");
        }
        if (!blocks.existsByUserIdAndBlockedUserId(userId, target.getId())) {
            blocks.save(new BlockedUser(userId, target.getId()));
            checker().onBlocked(userId, target.getId());
        }
        return blocked(userId);
    }

    @Transactional
    public List<BlockedView> unblock(long userId, long blockedUserId) {
        blocks.findByUserIdAndBlockedUserId(userId, blockedUserId).ifPresent(blocks::delete);
        return blocked(userId);
    }

    /** 每個區塊對這兩種身分是否可見（個人頁預覽）/ Section visibility for preview */
    public Map<String, Boolean> sectionsAs(long ownerId, boolean asFriend) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (Section s : Section.values()) {
            result.put(s.name(), canViewAs(ownerId, s, asFriend));
        }
        return result;
    }

    /** 實際 viewer 對每個區塊的可見性 / Section visibility for a real viewer */
    public Map<String, Boolean> sectionsFor(long ownerId, Long viewerId) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (Section s : Section.values()) {
            result.put(s.name(), canView(ownerId, viewerId, s));
        }
        return result;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALUE_INVALID", field + " 的值不正確",
                    Map.of("field", field));
        }
    }
}

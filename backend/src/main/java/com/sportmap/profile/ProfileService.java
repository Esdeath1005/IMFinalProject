package com.sportmap.profile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.auth.UsernameRules;
import com.sportmap.common.ApiException;
import com.sportmap.place.SportType;
import com.sportmap.profile.ProfileDtos.ProfileUpdate;
import com.sportmap.profile.ProfileDtos.ProfileView;
import com.sportmap.profile.ProfileDtos.PublicProfile;
import com.sportmap.profile.ProfileDtos.UsernameCheck;

/**
 * 個人資料：暱稱、@ID、頭像、自我介紹、地區、生日、性別、常玩運動，以及別人看到的個人頁。
 * Profile data, plus the public profile as others see it.
 */
@Service
public class ProfileService {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final UserRepository users;
    private final PrivacyService privacy;
    private final SubscriptionService subscriptions;
    private final Path avatarDir;

    public ProfileService(UserRepository users, PrivacyService privacy, SubscriptionService subscriptions,
                          @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.users = users;
        this.privacy = privacy;
        this.subscriptions = subscriptions;
        this.avatarDir = Path.of(uploadDir).toAbsolutePath().resolve("avatars");
    }

    public User requireActive(long userId) {
        return users.findById(userId).filter(u -> u.getStatus() == User.Status.ACTIVE)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "請先登入"));
    }

    @Transactional(readOnly = true)
    public ProfileView me(long userId) {
        return toView(requireActive(userId));
    }

    /** 只改有送的欄位 / Only fields that were sent are changed */
    @Transactional
    public ProfileView update(long userId, ProfileUpdate req) {
        User u = requireActive(userId);
        if (req.displayName() != null) {
            String name = req.displayName().trim();
            if (name.isEmpty()) {
                throw ApiException.badRequest("DISPLAY_NAME_REQUIRED", "暱稱不能空白");
            }
            u.setDisplayName(name);
        }
        if (req.bio() != null) {
            u.setBio(blankToNull(req.bio()));
        }
        if (req.region() != null) {
            u.setRegion(blankToNull(req.region()));
        }
        if (Boolean.TRUE.equals(req.clearBirthday())) {
            u.setBirthday(null);
        } else if (req.birthday() != null) {
            LocalDate b = req.birthday();
            if (b.isAfter(LocalDate.now()) || b.isBefore(LocalDate.of(1900, 1, 1))) {
                throw ApiException.badRequest("BIRTHDAY_INVALID", "生日不正確");
            }
            u.setBirthday(b);
        }
        if (req.gender() != null) {
            if (req.gender().isBlank()) {
                u.setGender(null);
            } else {
                try {
                    u.setGender(User.Gender.valueOf(req.gender().trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw ApiException.badRequest("GENDER_INVALID", "性別只能是 MALE、FEMALE、OTHER、UNDISCLOSED");
                }
            }
        }
        if (req.favoriteSports() != null) {
            EnumSet<SportType> sports = EnumSet.noneOf(SportType.class);
            for (String s : req.favoriteSports()) {
                try {
                    sports.add(SportType.valueOf(s.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw ApiException.badRequest("SPORT_INVALID", "運動只能是 HIKE、WATER、RUN、BIKE");
                }
            }
            u.setFavoriteSports(sports);
        }
        if (req.onboardingCompleted() != null) {
            u.setOnboardingCompleted(req.onboardingCompleted());
        }
        return toView(users.save(u));
    }

    // ===== @ID =====

    @Transactional(readOnly = true)
    public UsernameCheck check(String raw, Long currentUserId) {
        String username = UsernameRules.normalize(raw);
        String problem = UsernameRules.problem(username);
        if (problem != null) {
            return new UsernameCheck(username, false, problem);
        }
        boolean taken = users.findByUsername(username)
                .filter(u -> currentUserId == null || !u.getId().equals(currentUserId))
                .isPresent();
        return new UsernameCheck(username, !taken, taken ? "已經有人用了" : null);
    }

    @Transactional
    public ProfileView changeUsername(long userId, String raw) {
        User u = requireActive(userId);
        UsernameCheck check = check(raw, userId);
        if (!check.available()) {
            String code = "已經有人用了".equals(check.reason()) ? "USERNAME_TAKEN" : "USERNAME_INVALID";
            throw new ApiException(code.equals("USERNAME_TAKEN") ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST,
                    code, check.reason());
        }
        u.setUsername(check.username());
        return toView(users.save(u));
    }

    // ===== 頭像 / Avatar =====

    /** 上傳頭像（JPG／PNG／WebP，5 MB 內），回傳新的個人資料 / Upload an avatar (JPG/PNG/WebP up to 5 MB) */
    @Transactional
    public ProfileView uploadAvatar(long userId, MultipartFile file) {
        User u = requireActive(userId);
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("FILE_REQUIRED", "請選一張照片");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!IMAGE_TYPES.contains(type)) {
            throw ApiException.badRequest("FILE_TYPE_INVALID", "只支援 JPG、PNG、WebP");
        }
        String ext = switch (type) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
        String name = u.getId() + "-" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        try {
            Files.createDirectories(avatarDir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, avatarDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "上傳失敗，請再試一次");
        }
        deleteLocalAvatar(u.getAvatarUrl());
        u.setAvatarUrl("/uploads/avatars/" + name);
        return toView(users.save(u));
    }

    @Transactional
    public ProfileView removeAvatar(long userId) {
        User u = requireActive(userId);
        deleteLocalAvatar(u.getAvatarUrl());
        u.setAvatarUrl(null);
        return toView(users.save(u));
    }

    /** 刪掉存在本機的舊頭像（Google 頭像網址不用刪）/ Remove an old local avatar file */
    public void deleteLocalAvatar(String url) {
        if (url == null || !url.startsWith("/uploads/avatars/")) {
            return;
        }
        Path file = avatarDir.resolve(url.substring("/uploads/avatars/".length())).normalize();
        if (!file.startsWith(avatarDir)) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("舊頭像刪不掉 / Could not delete old avatar {}", file);
        }
    }

    public Path avatarFile(String url) {
        if (url == null || !url.startsWith("/uploads/avatars/")) {
            return null;
        }
        Path file = avatarDir.resolve(url.substring("/uploads/avatars/".length())).normalize();
        return file.startsWith(avatarDir) && Files.exists(file) ? file : null;
    }

    // ===== 別人看到的個人頁 / Public profile =====

    /** viewerId 為 null 代表沒登入 / viewerId null means signed out */
    @Transactional(readOnly = true)
    public PublicProfile publicProfile(String rawUsername, Long viewerId) {
        String username = UsernameRules.normalize(rawUsername);
        User owner = users.findByUsername(username)
                .filter(u -> u.getStatus() == User.Status.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "找不到這位使用者"));
        long ownerId = owner.getId();
        if (viewerId != null && viewerId != ownerId && privacy.isBlockedEitherWay(ownerId, viewerId)) {
            throw ApiException.notFound("USER_NOT_FOUND", "找不到這位使用者");
        }
        boolean visible = privacy.canViewProfile(ownerId, viewerId);
        boolean canRequest = viewerId != null && viewerId != ownerId
                && privacy.canSendFriendRequest(ownerId, viewerId);
        return build(owner, privacy.relationship(ownerId, viewerId), visible,
                privacy.sectionsFor(ownerId, viewerId), canRequest, privacy.showOnLeaderboard(ownerId, viewerId));
    }

    /**
     * 個人頁預覽：as=PUBLIC 看陌生人看到的樣子，as=FRIEND 看好友看到的樣子。
     * Profile preview: as=PUBLIC shows what strangers see, as=FRIEND what friends see.
     */
    @Transactional(readOnly = true)
    public PublicProfile preview(long userId, String as) {
        User owner = requireActive(userId);
        boolean asFriend = "FRIEND".equalsIgnoreCase(as);
        PrivacySettings s = privacy.settingsOf(userId);
        boolean visible = privacy.canViewAs(userId, null, asFriend);
        boolean leaderboard = switch (s.getLeaderboardAudience()) {
            case EVERYONE -> true;
            case FRIENDS -> asFriend;
            case NOBODY -> false;
        };
        boolean canRequest = !asFriend && s.getFriendRequestPolicy() == PrivacySettings.FriendRequestPolicy.EVERYONE;
        return build(owner, asFriend ? "FRIEND" : "STRANGER", visible, privacy.sectionsAs(userId, asFriend),
                canRequest, leaderboard);
    }

    private static PublicProfile build(User u, String relationship, boolean visible, Map<String, Boolean> sections,
                                       boolean canRequest, boolean leaderboard) {
        // 不公開時只露出名稱與頭像 / A hidden profile only shows name and avatar
        if (!visible) {
            sections.replaceAll((k, v) -> false);
        }
        return new PublicProfile(u.getUsername(), u.getDisplayName(), u.getAvatarUrl(),
                visible ? u.getBio() : null, visible ? u.getRegion() : null,
                visible ? sportNames(u) : List.of(), relationship, visible, sections, canRequest, leaderboard);
    }

    private ProfileView toView(User u) {
        return new ProfileView(u.getId(), u.getEmail(), u.getPhone(), u.getUsername(), u.getDisplayName(),
                u.getAvatarUrl(), u.getBio(), u.getRegion(), u.getBirthday(),
                u.getGender() == null ? null : u.getGender().name(), sportNames(u), u.isOnboardingCompleted(),
                subscriptions.currentPlan(u.getId()).name(), u.getCreatedAt(), u.getUpdatedAt());
    }

    private static List<String> sportNames(User u) {
        return u.getFavoriteSports().stream().sorted().map(Enum::name).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

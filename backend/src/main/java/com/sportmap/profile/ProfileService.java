package com.sportmap.profile;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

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
import com.sportmap.profile.ProfileDtos.OnboardingRequest;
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
    public static final int MAX_NICKNAME = 12;
    public static final int MAX_BIO = 150;
    // 頭像輸出邊長 / Avatar output size in pixels
    public static final int AVATAR_SIZE = 512;

    private final SecureRandom random = new SecureRandom();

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
            u.setDisplayName(checkNickname(name));
        }
        if (req.bio() != null) {
            String bio = req.bio().trim();
            if (length(bio) > MAX_BIO) {
                throw fieldError("bio", "自我介紹最多 " + MAX_BIO + " 字");
            }
            u.setBio(blankToNull(bio));
        }
        if (req.region() != null) {
            u.setRegion(checkCounty(req.region()));
        }
        if (req.avatarColor() != null) {
            u.setAvatarColor(req.avatarColor());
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
            u.setFavoriteSports(parseSports(req.favoriteSports()));
        }
        if (req.onboardingCompleted() != null) {
            u.setOnboardingCompleted(req.onboardingCompleted());
        }
        return toView(users.save(u));
    }

    // ===== 新手設定 / Onboarding =====

    /**
     * 完成（或跳過）新手設定：只套用有送的欄位，沒暱稱就用「山友＋4 位數字」；重複呼叫不報錯。
     * Finishes (or skips) onboarding: applies only the fields sent; without a nickname the user becomes
     * 山友 + 4 digits. Calling it again is harmless.
     */
    @Transactional
    public ProfileView onboarding(long userId, OnboardingRequest req) {
        User u = requireActive(userId);
        String nickname = req.nickname() == null ? "" : req.nickname().trim();
        if (!nickname.isEmpty()) {
            u.setDisplayName(checkNickname(nickname));
        } else if (!u.isOnboardingCompleted()) {
            u.setDisplayName("山友" + String.format("%04d", random.nextInt(10_000)));
        }
        if (req.avatarColor() != null) {
            u.setAvatarColor(req.avatarColor());
        }
        if (req.sports() != null) {
            u.setFavoriteSports(parseSports(req.sports()));
        }
        u.setOnboardingCompleted(true);
        return toView(users.save(u));
    }

    // 暱稱 1～12 字（一個中文字算一字）/ Nickname of 1–12 characters, one per Chinese character
    private static String checkNickname(String name) {
        if (length(name) > MAX_NICKNAME) {
            throw fieldError("displayName", "暱稱最多 " + MAX_NICKNAME + " 字");
        }
        return name;
    }

    // 空白＝不公開；其他只能是 22 縣市之一 / Blank means not shown; anything else must be one of the 22 counties
    private static String checkCounty(String raw) {
        if (raw.isBlank()) {
            return null;
        }
        String county = TaiwanCounties.normalize(raw);
        if (county == null) {
            throw fieldError("region", "請從清單選擇台灣的縣市");
        }
        return county;
    }

    private static EnumSet<SportType> parseSports(List<String> names) {
        EnumSet<SportType> sports = EnumSet.noneOf(SportType.class);
        for (String s : names) {
            try {
                sports.add(SportType.valueOf(s.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException | NullPointerException e) {
                throw ApiException.badRequest("SPORT_INVALID", "運動只能是 HIKE、WATER、RUN、BIKE");
            }
        }
        return sports;
    }

    // 以字元（code point）計算長度，emoji 也算一字 / Length in code points, so an emoji counts as one
    private static int length(String text) {
        return text.codePointCount(0, text.length());
    }

    private static ApiException fieldError(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message, Map.of("field", field));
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

    /**
     * 上傳頭像（JPG／PNG／WebP，5 MB 內）。用檔頭判斷格式，不信任副檔名與 Content-Type；
     * JPG／PNG 置中裁切並縮成 512×512 JPEG。JDK 的 ImageIO 讀不了 WebP，所以 WebP 檢查檔頭後原檔保存（不縮圖）。
     * Uploads an avatar (JPG/PNG/WebP up to 5 MB). The format comes from the file's magic bytes, never the name or
     * Content-Type. JPG and PNG are center-cropped to a 512×512 JPEG; the JDK cannot read WebP, so a WebP file is
     * kept as uploaded after its header is checked.
     */
    @Transactional
    public ProfileView uploadAvatar(long userId, MultipartFile file) {
        User u = requireActive(userId);
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("FILE_REQUIRED", "請選一張照片");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "上傳失敗，請再試一次");
        }
        ImageFormat format = ImageFormat.detect(bytes);
        if (format == null) {
            throw ApiException.badRequest("FILE_TYPE_INVALID", "只支援 JPG、PNG、WebP");
        }
        String ext = format == ImageFormat.WEBP ? "webp" : "jpg";
        String name = u.getId() + "-" + UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(avatarDir);
            Path target = avatarDir.resolve(name);
            if (format == ImageFormat.WEBP) {
                Files.write(target, bytes);
            } else {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                if (image == null) {
                    throw ApiException.badRequest("FILE_TYPE_INVALID", "照片檔案已損壞，請換一張");
                }
                ImageIO.write(squareCrop(image, AVATAR_SIZE), "jpg", target.toFile());
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "上傳失敗，請再試一次");
        }
        deleteLocalAvatar(u.getAvatarUrl());
        u.setAvatarUrl("/uploads/avatars/" + name);
        return toView(users.save(u));
    }

    /** 從檔頭認出的圖片格式 / Image formats recognized by their magic bytes */
    enum ImageFormat {
        JPEG, PNG, WEBP;

        static ImageFormat detect(byte[] b) {
            if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
                return JPEG;
            }
            if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                    && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
                return PNG;
            }
            if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
                return WEBP;
            }
            return null;
        }
    }

    // 置中裁成正方形再縮放；透明背景填白色（JPEG 沒有透明）/ Center-crop, scale, and fill transparency with white
    static BufferedImage squareCrop(BufferedImage src, int size) {
        int side = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - side) / 2;
        int y = (src.getHeight() - side) / 2;
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, size, size);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, size, size, x, y, x + side, y + side, null);
        } finally {
            g.dispose();
        }
        return out;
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
                subscriptions.currentPlan(u.getId()).name(), u.getCreatedAt(), u.getUpdatedAt(), u.getAvatarColor());
    }

    private static List<String> sportNames(User u) {
        return u.getFavoriteSports().stream().sorted().map(Enum::name).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

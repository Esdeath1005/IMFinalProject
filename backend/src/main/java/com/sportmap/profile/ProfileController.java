package com.sportmap.profile;

import java.nio.file.Path;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.sportmap.auth.AuthPrincipal;
import com.sportmap.common.ApiException;
import com.sportmap.profile.ProfileDtos.OnboardingRequest;
import com.sportmap.profile.ProfileDtos.ProfileUpdate;
import com.sportmap.profile.ProfileDtos.ProfileView;
import com.sportmap.profile.ProfileDtos.PublicProfile;
import com.sportmap.profile.ProfileDtos.UsernameCheck;
import com.sportmap.profile.ProfileDtos.UsernameRequest;

import jakarta.validation.Valid;

/**
 * 個人資料（畫面 15、16、24）/ Profile (screens 15, 16, 24).
 *
 * GET    /api/me                                自己的資料 / My profile
 * PUT    /api/me                                修改（只送有改的欄位）/ Update changed fields
 * PUT    /api/me/username                       改 @ID / Change @username
 * POST   /api/me/avatar                         上傳頭像（multipart，欄位名 file）/ Upload avatar, part name "file"
 * DELETE /api/me/avatar                         移除頭像 / Remove avatar
 * GET    /api/me/preview?as=PUBLIC|FRIEND       個人頁預覽 / Preview my profile as others see it
 * GET    /api/users/username-available?username= 檢查 @ID 能不能用（公開）/ Check a username (public)
 * GET    /api/users/{username}                  別人的個人頁（公開，有登入會套用好友關係）/ Someone's profile
 */
@RestController
public class ProfileController {

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/me")
    public ProfileView me(@AuthenticationPrincipal AuthPrincipal me) {
        return profiles.me(me.userId());
    }

    @PutMapping("/api/me")
    public ProfileView update(@AuthenticationPrincipal AuthPrincipal me, @Valid @RequestBody ProfileUpdate req) {
        return profiles.update(me.userId(), req);
    }

    @PostMapping("/api/me/onboarding")
    public ProfileView onboarding(@AuthenticationPrincipal AuthPrincipal me,
                                  @Valid @RequestBody(required = false) OnboardingRequest req) {
        return profiles.onboarding(me.userId(), req == null ? new OnboardingRequest(null, null, null) : req);
    }

    @PutMapping("/api/me/username")
    public ProfileView username(@AuthenticationPrincipal AuthPrincipal me, @Valid @RequestBody UsernameRequest req) {
        return profiles.changeUsername(me.userId(), req.username());
    }

    @PostMapping("/api/me/avatar")
    public ProfileView uploadAvatar(@AuthenticationPrincipal AuthPrincipal me, @RequestPart("file") MultipartFile file) {
        return profiles.uploadAvatar(me.userId(), file);
    }

    @DeleteMapping("/api/me/avatar")
    public ProfileView removeAvatar(@AuthenticationPrincipal AuthPrincipal me) {
        return profiles.removeAvatar(me.userId());
    }

    /**
     * 公開讀頭像（規格第 4 節的路徑；/uploads/avatars/** 也一樣能讀）。檔名只接受英數、連字號與副檔名，防路徑穿越。
     * Public avatar download at the spec's path (/uploads/avatars/** works too). Only plain file names are accepted,
     * which blocks path traversal.
     */
    @GetMapping("/api/files/avatars/{file}")
    public ResponseEntity<Resource> avatarFile(@PathVariable String file) {
        if (!file.matches("[A-Za-z0-9-]+\\.(jpg|webp)")) {
            throw ApiException.notFound("NOT_FOUND", "找不到檔案");
        }
        Path path = profiles.avatarFile("/uploads/avatars/" + file);
        if (path == null) {
            throw ApiException.notFound("NOT_FOUND", "找不到檔案");
        }
        MediaType type = file.endsWith(".webp") ? MediaType.parseMediaType("image/webp") : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(new FileSystemResource(path));
    }

    @GetMapping("/api/me/preview")
    public PublicProfile preview(@AuthenticationPrincipal AuthPrincipal me,
                                 @RequestParam(defaultValue = "PUBLIC") String as) {
        return profiles.preview(me.userId(), as);
    }

    @GetMapping("/api/users/username-available")
    public UsernameCheck available(@AuthenticationPrincipal AuthPrincipal me, @RequestParam String username) {
        return profiles.check(username, me == null ? null : me.userId());
    }

    @GetMapping("/api/users/{username}")
    public PublicProfile user(@AuthenticationPrincipal AuthPrincipal me, @PathVariable String username) {
        return profiles.publicProfile(username, me == null ? null : me.userId());
    }
}

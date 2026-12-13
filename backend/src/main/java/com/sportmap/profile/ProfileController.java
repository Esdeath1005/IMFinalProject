package com.sportmap.profile;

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

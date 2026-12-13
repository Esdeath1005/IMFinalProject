package com.sportmap.auth;

import java.util.EnumSet;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.place.SportType;

/**
 * 啟動時建立示範帳號（已存在就跳過），和 App 登入頁的「填入示範帳號」一致。
 * Creates the demo accounts at start-up (skipped if present), matching the app's "fill demo account" button.
 *
 * trail@example.com／hiking2026 → @trail_walker「山林小徑」（原型的主角）
 * friend@example.com／hiking2026 → @mountain_lin「林小山」（展示封鎖、個人頁預覽用）
 */
@Component
public class DemoUserSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public DemoUserSeeder(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        create("trail@example.com", "trail_walker", "山林小徑",
                "週末爬山、平日晨跑。目標是蓋滿 22 縣市的章！", "新北市", EnumSet.of(SportType.HIKE, SportType.RUN));
        create("friend@example.com", "mountain_lin", "林小山",
                "百岳進度 27/100，歡迎揪團。", "台中市", EnumSet.of(SportType.HIKE, SportType.BIKE));
    }

    private void create(String email, String username, String name, String bio, String region,
                        EnumSet<SportType> sports) {
        if (users.existsByEmail(email) || users.existsByUsername(username)) {
            return;
        }
        User u = new User();
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setUsername(username);
        u.setDisplayName(name);
        u.setBio(bio);
        u.setRegion(region);
        u.setFavoriteSports(sports);
        u.setOnboardingCompleted(true);
        u.setPasswordHash(passwordEncoder.encode("hiking2026"));
        users.save(u);
    }
}

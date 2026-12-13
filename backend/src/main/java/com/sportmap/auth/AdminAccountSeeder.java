package com.sportmap.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 啟動時依環境變數 ADMIN_EMAIL／ADMIN_PASSWORD 建立或更新一個 ADMIN 帳號；兩個都沒設就跳過。
 * Creates or updates one ADMIN account from ADMIN_EMAIL / ADMIN_PASSWORD at start-up; skipped when either is unset.
 *
 * 密碼不寫在程式或 git 裡，每次啟動都會用環境變數的值覆蓋（方便忘記時重設）。
 * The password never lives in code or git; each start overwrites it with the env value (handy if forgotten).
 *
 * 等所有 ApplicationRunner（DemoUserSeeder 等）跑完才建立，示範帳號才會是 id 1（CurrentUser.DEMO_USER_ID）。
 * Runs after every ApplicationRunner (DemoUserSeeder and others) so the demo account stays id 1.
 */
@Component
public class AdminAccountSeeder {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthService auth;
    private final String email;
    private final String password;

    public AdminAccountSeeder(UserRepository users, PasswordEncoder passwordEncoder, AuthService auth,
                              @Value("${app.admin.email:}") String email,
                              @Value("${app.admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.auth = auth;
        this.email = AuthService.normalizeEmail(email);
        this.password = password == null ? "" : password;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        if (email.isEmpty() || password.isEmpty()) {
            log.info("沒有設定 ADMIN_EMAIL／ADMIN_PASSWORD，不建立管理員帳號 / No ADMIN_EMAIL or ADMIN_PASSWORD; no admin account");
            return;
        }
        AuthService.checkPasswordPolicy(password);
        User u = users.findByEmail(email).orElseGet(() -> {
            User created = new User();
            created.setEmail(email);
            created.setUsername(auth.generateUsername(email));
            created.setDisplayName("管理員");
            created.setOnboardingCompleted(true);
            return created;
        });
        u.setEmailVerified(true);
        u.setStatus(User.Status.ACTIVE);
        u.setRole(User.Role.ADMIN);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setFailedLoginCount(0);
        u.setLockedUntil(null);
        users.save(u);
        // 只記 Email，不記密碼 / Log the email only, never the password
        log.info("管理員帳號已就緒：{} / Admin account ready: {}", email, email);
    }
}

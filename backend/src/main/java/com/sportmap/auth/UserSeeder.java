package com.sportmap.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.sportmap.common.CurrentUser;

/**
 * 建立示範帳號 trail@example.com／hiking2026（和 App 登入畫面的示範帳號一樣），名字「山林小徑」。
 * 最先執行，空資料庫時它會拿到 id 1，也就是 CurrentUser.DEMO_USER_ID，其他人的示範資料都掛在這個帳號。
 *
 * Creates the demo account trail@example.com / hiking2026 (the same one the app's login screen shows),
 * named 山林小徑. Runs first so that on an empty database it gets id 1, which is CurrentUser.DEMO_USER_ID,
 * the account everyone's demo data belongs to.
 */
@Component
@Order(0)
public class UserSeeder implements CommandLineRunner {

    public static final String DEMO_EMAIL = "trail@example.com";
    public static final String DEMO_PASSWORD = "hiking2026";

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    private final UserRepository users;
    private final AuthService auth;

    public UserSeeder(UserRepository users, AuthService auth) {
        this.users = users;
        this.auth = auth;
    }

    @Override
    public void run(String... args) {
        if (users.findByEmail(DEMO_EMAIL).isPresent()) {
            return;
        }
        User demo = auth.createVerified(DEMO_EMAIL, DEMO_PASSWORD, "山林小徑");
        if (demo.getId() != CurrentUser.DEMO_USER_ID) {
            log.warn("示範帳號的 id 是 {} 不是 {}，示範資料可能對不上 / Demo account got id {}, not {}",
                    demo.getId(), CurrentUser.DEMO_USER_ID, demo.getId(), CurrentUser.DEMO_USER_ID);
        }
    }
}

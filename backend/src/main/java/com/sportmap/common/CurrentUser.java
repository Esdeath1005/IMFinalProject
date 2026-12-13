package com.sportmap.common;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sportmap.auth.AdminAccount;
import com.sportmap.auth.AuthPrincipal;

/**
 * 目前登入的使用者。請求有帶有效的登入 token 時，是 token 的主人（由 auth.JwtAuthFilter 驗證）。
 * 沒有登入資訊時（例如排程、啟動時的示範資料），是示範使用者 id = 1（trail@example.com，由 auth.DemoUserSeeder 建立）。
 * 要登入的 API（見 auth.SecurityConfig）沒帶 token 會先被擋成 401，不會走到這裡。
 *
 * The signed-in user: the token's owner when the request carries a valid token (checked by auth.JwtAuthFilter).
 * Without sign-in information (schedulers, start-up demo data) it is demo user 1 (trail@example.com, created by
 * auth.DemoUserSeeder). APIs that need a login (see auth.SecurityConfig) answer 401 before reaching here.
 * Controllers may also take {@code @AuthenticationPrincipal AuthPrincipal me} directly.
 */
public final class CurrentUser {

    // 示範使用者 / Demo user
    public static final long DEMO_USER_ID = 1L;

    private CurrentUser() {
    }

    public static long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal me) {
            return me.userId();
        }
        // 後台表單登入的管理員 / An administrator signed in to the back office
        if (auth != null && auth.getPrincipal() instanceof AdminAccount admin) {
            return admin.userId();
        }
        return DEMO_USER_ID;
    }
}

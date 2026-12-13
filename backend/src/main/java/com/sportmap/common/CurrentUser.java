package com.sportmap.common;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 目前登入的使用者。請求有帶有效的登入 token 時，是 token 的主人（由 auth.TokenFilter 放進來）；
 * 沒帶 token 時仍是示範使用者 id = 1，所以還沒接登入的畫面照常運作。各功能一律用 CurrentUser.id()，不要自己解析 token。
 *
 * The signed-in user. With a valid sign-in token it is the token's owner (set by auth.TokenFilter);
 * without one it is still demo user 1, so screens not yet wired to sign-in keep working.
 * Every feature calls CurrentUser.id() and never parses tokens itself.
 */
public final class CurrentUser {

    // 示範使用者（trail@example.com，由 auth.UserSeeder 建立）/ Demo user (trail@example.com, created by auth.UserSeeder)
    public static final long DEMO_USER_ID = 1L;

    // TokenFilter 把會員 id 存在請求的這個屬性 / TokenFilter stores the member id in this request attribute
    public static final String REQUEST_ATTRIBUTE = "sportmap.userId";

    private CurrentUser() {
    }

    public static long id() {
        Object id = signedInId();
        return id instanceof Long userId ? userId : DEMO_USER_ID;
    }

    /** 這個請求有沒有帶有效的登入 token / Whether this request carries a valid sign-in token */
    public static boolean isSignedIn() {
        return signedInId() instanceof Long;
    }

    // 不在 HTTP 請求中（例如排程）就是 null / null outside an HTTP request (e.g. in a scheduler)
    private static Object signedInId() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes == null ? null : attributes.getAttribute(REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    }
}

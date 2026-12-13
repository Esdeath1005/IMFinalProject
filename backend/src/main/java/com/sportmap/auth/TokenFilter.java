package com.sportmap.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.sportmap.common.CurrentUser;

/**
 * 讀取每個 /api 請求的 Authorization: Bearer {token}，把會員 id 交給 CurrentUser。
 * - 沒帶 token：照舊當作示範使用者 1（還沒接登入的畫面不受影響）。
 * - 帶了無效或過期的 token：回 401，App 要請使用者重新登入。
 * 註冊、驗證、登入這幾個 API 不檢查，舊 token 才不會擋住重新登入。
 *
 * Reads Authorization: Bearer {token} on every /api request and hands the member id to CurrentUser.
 * - No token: still the demo user 1, so screens not yet wired to sign-in keep working.
 * - An invalid or expired token: 401, and the app should ask the user to sign in again.
 * Sign-up, verify and sign-in skip the check so a stale token never blocks signing in again.
 */
@Component
public class TokenFilter extends OncePerRequestFilter {

    private static final Set<String> OPEN = Set.of(
            "/api/auth/register", "/api/auth/resend", "/api/auth/verify", "/api/auth/login");

    private final AuthService auth;

    public TokenFilter(AuthService auth) {
        this.auth = auth;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/") || OPEN.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = bearerToken(request.getHeader("Authorization"));
        if (token != null) {
            Optional<Long> userId = auth.userIdForToken(token, LocalDateTime.now());
            if (userId.isEmpty()) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write("{\"error\":\"BAD_TOKEN\",\"message\":\"登入已過期，請重新登入。\"}");
                return;
            }
            request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, userId.get());
        }
        chain.doFilter(request, response);
    }

    /** 從 "Bearer xxx" 取出 xxx；格式不對就是 null / Extract xxx from "Bearer xxx"; null otherwise */
    static String bearerToken(String header) {
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}

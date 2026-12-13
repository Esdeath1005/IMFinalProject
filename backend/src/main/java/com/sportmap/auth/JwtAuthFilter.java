package com.sportmap.auth;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import com.sportmap.common.ApiException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 每個請求讀 Authorization: Bearer token，確認簽章有效「而且這台裝置還沒被登出」。
 * Reads the Bearer token on every request and checks both the signature and that the device session is still active,
 * so remote logout takes effect immediately even though the JWT itself has not expired.
 *
 * 不是 Spring bean（由 SecurityConfig 建立），避免被註冊兩次 / Not a bean (SecurityConfig creates it) so it isn't registered twice.
 */
class JwtAuthFilter extends OncePerRequestFilter {

    // 最後使用時間每 5 分鐘最多更新一次，少寫資料庫 / Update lastActiveAt at most every 5 minutes
    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(5);

    private final TokenService tokenService;
    private final UserSessionRepository sessionRepository;

    JwtAuthFilter(TokenService tokenService, UserSessionRepository sessionRepository) {
        this.tokenService = tokenService;
        this.sessionRepository = sessionRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            authenticate(header.substring(7).trim());
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        Jwt jwt;
        try {
            jwt = tokenService.parse(token, TokenService.ACCESS);
        } catch (ApiException e) {
            return; // 當成沒登入，受保護的 API 會回 401 / Treat as anonymous; protected APIs answer 401
        }
        long userId = TokenService.userId(jwt);
        Long sessionId = TokenService.sessionId(jwt);
        if (sessionId == null) {
            return;
        }
        Optional<UserSession> session = sessionRepository.findById(sessionId)
                .filter(UserSession::isActive)
                .filter(s -> s.getUserId() == userId);
        if (session.isEmpty()) {
            return; // 已登出或被遠端登出 / Logged out locally or remotely
        }
        UserSession s = session.get();
        Instant now = Instant.now();
        if (s.getLastActiveAt().plus(TOUCH_INTERVAL).isBefore(now)) {
            s.setLastActiveAt(now);
            sessionRepository.save(s);
        }
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                new AuthPrincipal(userId, sessionId), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}

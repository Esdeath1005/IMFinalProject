package com.sportmap.auth;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * /api/auth/** 的 IP 頻率限制：每個 IP 每分鐘最多 N 次（預設 20，規格第 2 節），超過回 429 RATE_LIMITED。
 * Per-IP rate limit for /api/auth/**: at most N requests a minute per IP (20 by default, spec section 2);
 * beyond that it answers 429 RATE_LIMITED.
 *
 * 用記憶體的滑動視窗，不加套件；重開後端就歸零，多台後端各算各的（專題只有一台）。
 * An in-memory sliding window with no extra library. It resets on restart and is per server (the project runs one).
 *
 * 不是 Spring bean（由 SecurityConfig 建立），避免被註冊成全站 filter。
 * Not a bean (SecurityConfig creates it) so it is not registered as a site-wide filter as well.
 */
class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000;
    // 記憶體保護：IP 太多時清掉已過期的 / Memory guard: drop idle IPs when the map grows large
    private static final int CLEANUP_AT = 10_000;

    private final int limitPerMinute;
    private final Clock clock;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    AuthRateLimitFilter(int limitPerMinute, Clock clock) {
        this.limitPerMinute = limitPerMinute;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/auth/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long now = clock.millis();
        String ip = AuthEvents.clientIp(request);
        if (hits.size() > CLEANUP_AT) {
            hits.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    Long last = e.getValue().peekLast();
                    return last == null || last <= now - WINDOW_MILLIS;
                }
            });
        }
        Deque<Long> times = hits.computeIfAbsent(ip, k -> new ArrayDeque<>());
        long retryAfter;
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst() <= now - WINDOW_MILLIS) {
                times.pollFirst();
            }
            if (times.size() < limitPerMinute) {
                times.addLast(now);
                retryAfter = -1;
            } else {
                retryAfter = Math.max(1, (times.peekFirst() + WINDOW_MILLIS - now + 999) / 1000);
            }
        }
        if (retryAfter < 0) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retryAfter));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":\"RATE_LIMITED\",\"message\":\"請求太頻繁，請稍後再試\",\"fieldErrors\":[],"
                + "\"details\":{\"retryAfterSeconds\":" + retryAfter + "}}");
    }
}

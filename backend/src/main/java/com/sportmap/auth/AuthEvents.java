package com.sportmap.auth;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 寫一筆 auth_events。IP 與 User-Agent 從目前的 HTTP 請求取得（排程呼叫時是 null）。
 * Writes one auth_events row. IP and User-Agent come from the current HTTP request (null in scheduled jobs).
 *
 * 寫稽核紀錄失敗不能讓登入失敗，所以只記 log。
 * A failed audit write must never break the action itself, so errors are only logged.
 */
@Service
public class AuthEvents {

    private static final Logger log = LoggerFactory.getLogger(AuthEvents.class);

    private final AuthEventRepository repository;
    private final UserRepository users;

    public AuthEvents(AuthEventRepository repository, UserRepository users) {
        this.repository = repository;
        this.users = users;
    }

    /** 已知使用者 / For a known user */
    public void record(AuthEvent.Type type, User user) {
        record(type, user.getId(), user.getEmail());
    }

    /** 只有 id 時自動補 Email / Looks up the email when only the id is known */
    public void record(AuthEvent.Type type, long userId) {
        String email = users.findById(userId).map(User::getEmail).orElse(null);
        record(type, userId, email);
    }

    public void record(AuthEvent.Type type, Long userId, String email) {
        try {
            HttpServletRequest request = currentRequest();
            String ip = request == null ? null : clientIp(request);
            String agent = request == null ? null : request.getHeader("User-Agent");
            repository.save(new AuthEvent(userId, email, type, ip, agent, Instant.now()));
        } catch (RuntimeException e) {
            log.warn("寫入稽核紀錄失敗 / Could not write audit event {}", type, e);
        }
    }

    /** login_history 的原因字串 → 事件種類 / Maps a session-revoke reason to an event type */
    public static AuthEvent.Type forRevokeReason(String reason) {
        if (reason == null) {
            return null;
        }
        return switch (reason) {
            case "PASSWORD_RESET" -> AuthEvent.Type.PASSWORD_RESET;
            case "PASSWORD_CHANGED" -> AuthEvent.Type.PASSWORD_CHANGE;
            case "LOGOUT_ALL" -> AuthEvent.Type.LOGOUT_ALL;
            case "DELETION_REQUESTED" -> AuthEvent.Type.DELETE_REQUEST;
            case "DEACTIVATED" -> AuthEvent.Type.DEACTIVATE;
            default -> null;
        };
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        return attrs instanceof ServletRequestAttributes s ? s.getRequest() : null;
    }

    /** 本機展示不經過反向代理，直接用連線位址 / Local demos have no reverse proxy, so the socket address is used */
    static String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}

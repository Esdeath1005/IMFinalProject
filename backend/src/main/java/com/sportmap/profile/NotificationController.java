package com.sportmap.profile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthPrincipal;

/**
 * 通知中心（畫面 17）/ Notification center (screen 17).
 *
 * GET  /api/notifications?unreadOnly=false&page=0&size=20  通知列表＋未讀數 / List plus unread count
 * POST /api/notifications/{id}/read                         標成已讀 / Mark one read
 * POST /api/notifications/read-all                          全部已讀 / Mark all read
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    /** 一則通知 / One notification */
    public record NotificationView(long id, String type, String typeLabel, String title, String body, String link,
                                   Instant createdAt, boolean read, boolean pushAllowed) {
        static NotificationView of(Notification n) {
            return new NotificationView(n.getId(), n.getType().name(), n.getType().label(), n.getTitle(), n.getBody(),
                    n.getLink(), n.getCreatedAt(), n.getReadAt() != null, n.isPushAllowed());
        }
    }

    /** 列表回應；page、size、hasNext 給 App 捲到底載入下一頁 / List response; page/size/hasNext drive infinite scroll */
    public record NotificationPage(long unreadCount, List<NotificationView> items, int page, int size,
                                   boolean hasNext) {
    }

    /** 未讀數 / Unread count */
    public record UnreadCount(long count) {
    }

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public NotificationPage list(@AuthenticationPrincipal AuthPrincipal me,
                                 @RequestParam(defaultValue = "false") boolean unreadOnly,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        List<NotificationView> items = service.list(me.userId(), unreadOnly, page, size).stream()
                .map(NotificationView::of).toList();
        int p = Math.max(0, page);
        int s = NotificationService.clampSize(size);
        return new NotificationPage(service.unreadCount(me.userId()), items, p, s,
                service.hasNext(me.userId(), unreadOnly, p, s));
    }

    @GetMapping("/unread-count")
    public UnreadCount unreadCount(@AuthenticationPrincipal AuthPrincipal me) {
        return new UnreadCount(service.unreadCount(me.userId()));
    }

    @PostMapping("/{id}/read")
    public Map<String, Object> read(@AuthenticationPrincipal AuthPrincipal me, @PathVariable long id) {
        service.markRead(me.userId(), id);
        return Map.of("unreadCount", service.unreadCount(me.userId()));
    }

    @PostMapping("/read-all")
    public Map<String, Object> readAll(@AuthenticationPrincipal AuthPrincipal me) {
        int count = service.markAllRead(me.userId());
        return Map.of("marked", count, "unreadCount", 0);
    }
}

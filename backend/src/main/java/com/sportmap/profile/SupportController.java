package com.sportmap.profile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthPrincipal;
import com.sportmap.common.ApiException;
import com.sportmap.profile.ProfileDtos.FeedbackRequest;

import jakarta.validation.Valid;

/**
 * 支援與法律 / Support and legal.
 *
 * GET  /api/app/info   幫助中心、條款、隱私權政策、開源授權連結與後端版本（公開）/ Links and backend version (public)
 * POST /api/feedback   回報問題、意見回饋（要登入）/ Bug report or suggestion (signed in)
 *
 * App 版本號由 App 自己讀 BuildConfig.VERSION_NAME / The app reads its own version from BuildConfig.
 */
@RestController
public class SupportController {

    private static final Set<String> CATEGORIES = Set.of("BUG", "SUGGESTION", "OTHER");

    private final FeedbackRepository feedback;

    public SupportController(FeedbackRepository feedback) {
        this.feedback = feedback;
    }

    @GetMapping("/api/app/info")
    public Map<String, Object> info() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("appName", "運動地圖");
        info.put("backendVersion", "0.1.0");
        info.put("helpUrl", "/legal/help.html");
        info.put("termsUrl", "/legal/terms.html");
        info.put("privacyPolicyUrl", "/legal/privacy.html");
        // 後端用到的開源套件與授權；App 端的另外由 App 列出 / Backend open-source libraries; the app lists its own
        info.put("openSourceLicenses", List.of(
                Map.of("name", "Spring Boot / Spring Security", "license", "Apache-2.0"),
                Map.of("name", "Hibernate ORM", "license", "LGPL-2.1"),
                Map.of("name", "Nimbus JOSE + JWT", "license", "Apache-2.0"),
                Map.of("name", "Jackson", "license", "Apache-2.0"),
                Map.of("name", "MySQL Connector/J", "license", "GPL-2.0 with Universal FOSS Exception"),
                Map.of("name", "Thymeleaf", "license", "Apache-2.0")));
        return info;
    }

    @PostMapping("/api/feedback")
    public Map<String, Object> send(@AuthenticationPrincipal AuthPrincipal me, @Valid @RequestBody FeedbackRequest req) {
        String category = req.category().trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw ApiException.badRequest("VALUE_INVALID", "類別只能是 BUG、SUGGESTION、OTHER");
        }
        Feedback saved = feedback.save(new Feedback(me.userId(), category, req.message().trim(), req.appVersion(),
                req.deviceModel()));
        return Map.of("id", saved.getId(), "message", "謝謝你的回饋！我們會盡快處理");
    }
}

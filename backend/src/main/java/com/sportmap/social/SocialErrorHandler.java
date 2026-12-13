package com.sportmap.social;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * 社群與賽事 API 的錯誤回應：把「中文 / English」訊息放在 JSON 的 message 欄位，App 會顯示中文那段。
 * Spring Boot 預設不回傳錯誤訊息，所以這裡自己處理；只影響 social 與 event 兩個資料夾，不改共用設定。
 *
 * Error responses for the social and event APIs: puts the "中文 / English" text in the JSON message field so
 * the app can show it. Spring Boot hides messages by default; this only covers the social and event folders,
 * so the shared application.yml stays untouched.
 */
@RestControllerAdvice(basePackages = {"com.sportmap.social", "com.sportmap.event"})
public class SocialErrorHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handle(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Map.of("status", e.getStatusCode().value(),
                        "message", e.getReason() == null ? "" : e.getReason()));
    }
}

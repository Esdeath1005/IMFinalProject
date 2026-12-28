package com.sportmap.postcard;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.common.CurrentUser;

/**
 * 展示用：假裝過了 N 天，讓「自己的」慢遞送達（app.demo-tools=true 才有）。
 * 不和 /api/demo/fast-forward 共用，那支快轉一年會真的刪掉到期的帳號。
 * /api/demo/** 不用登入就能呼叫；沒帶 token 時只影響示範使用者 1。
 *
 * For presentations: pretends N days passed and delivers the caller's own slow postcards (only with
 * app.demo-tools=true). Kept apart from /api/demo/fast-forward, which would really delete expired accounts after a
 * year. /api/demo/** needs no login; without a token only demo user 1 is affected.
 */
@RestController
@RequestMapping("/api/demo/postcards")
@ConditionalOnProperty(name = "app.demo-tools", havingValue = "true")
class PostcardDemoController {

    private final PostcardService service;

    PostcardDemoController(PostcardService service) {
        this.service = service;
    }

    @PostMapping("/fast-forward")
    Map<String, Object> fastForward(@RequestParam(defaultValue = "366") int days) {
        int d = Math.max(0, Math.min(days, 400));
        LocalDateTime then = PostcardController.now().plusDays(d);
        return Map.of("days", d, "delivered", service.deliverDue(then, CurrentUser.id()));
    }
}

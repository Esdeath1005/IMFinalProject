package com.sportmap.profile;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.DevOutbox;

/**
 * 給教授展示用的工具（app.demo-tools=true 才有，正式上線請關掉）。
 * Demo tools for presentations; only present when app.demo-tools=true. Turn off for production.
 *
 * GET  /api/demo/outbox            最近的模擬簡訊與信件（看驗證碼）/ Recent simulated SMS and emails (to read codes)
 * POST /api/demo/fast-forward?days=30  假裝過了 N 天，跑一次每日排程：續訂、刪除到期帳號
 *                                  Pretend N days passed and run the nightly jobs: renewals and account deletion
 */
@RestController
@RequestMapping("/api/demo")
@ConditionalOnProperty(name = "app.demo-tools", havingValue = "true")
public class DemoToolsController {

    private final DevOutbox outbox;
    private final AccountJobs jobs;

    public DemoToolsController(DevOutbox outbox, AccountJobs jobs) {
        this.outbox = outbox;
        this.jobs = jobs;
    }

    @GetMapping("/outbox")
    public List<DevOutbox.Message> outbox() {
        return outbox.recent();
    }

    @PostMapping("/fast-forward")
    public Map<String, Object> fastForward(@RequestParam(defaultValue = "31") int days) {
        int d = Math.max(0, Math.min(days, 400));
        AccountJobs.RunResult result = jobs.run(Instant.now().plus(Duration.ofDays(d)));
        return Map.of("days", d, "subscriptionsProcessed", result.subscriptions(),
                "accountsDeleted", result.deletedAccounts());
    }
}

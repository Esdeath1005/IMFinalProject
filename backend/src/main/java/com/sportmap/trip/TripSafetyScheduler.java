package com.sportmap.trip;

import java.time.LocalDateTime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 每分鐘檢查一次行程有沒有逾時。測試時用 sportmap.safety-check.enabled=false 關掉，改成直接呼叫 check()。
 * Checks for overdue trips once a minute. Tests turn it off with sportmap.safety-check.enabled=false and call
 * check() directly.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "sportmap.safety-check.enabled", havingValue = "true", matchIfMissing = true)
public class TripSafetyScheduler {

    private final TripSafetyService safety;

    public TripSafetyScheduler(TripSafetyService safety) {
        this.safety = safety;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 10_000)
    public void checkEveryMinute() {
        safety.check(LocalDateTime.now());
    }
}

package com.sportmap.postcard;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每分鐘送達時間到了的慢遞（排程功能由 profile.AccountJobs 開啟）。
 * 測試用 sportmap.postcard-delivery.enabled=false 關掉，改成直接呼叫 deliverDue()。
 * Delivers due postcards once a minute (scheduling is switched on by profile.AccountJobs). Tests turn it off with
 * sportmap.postcard-delivery.enabled=false and call deliverDue() directly.
 */
@Component
@ConditionalOnProperty(name = "sportmap.postcard-delivery.enabled", havingValue = "true", matchIfMissing = true)
class PostcardScheduler {

    private final PostcardService service;

    PostcardScheduler(PostcardService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    void deliverEveryMinute() {
        service.deliverDue(PostcardController.now(), null);
    }
}

package com.sportmap.profile;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 每天凌晨的排程：處理到期的訂閱（續訂／結束）、刪除反悔期已過的帳號。
 * Nightly jobs: renew or end expired subscriptions, and delete accounts past their grace period.
 */
@Configuration
@EnableScheduling
public class AccountJobs {

    private static final Logger log = LoggerFactory.getLogger(AccountJobs.class);

    private final SubscriptionService subscriptions;
    private final AccountManagementService accounts;

    public AccountJobs(SubscriptionService subscriptions, AccountManagementService accounts) {
        this.subscriptions = subscriptions;
        this.accounts = accounts;
    }

    // 每天 03:30（台北時間）/ Every day at 03:30 Taipei time
    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Taipei")
    public void nightly() {
        RunResult result = run(Instant.now());
        log.info("每日排程 / Nightly jobs: {} subscriptions, {} accounts deleted", result.subscriptions(),
                result.deletedAccounts());
    }

    /** 跑一次全部排程，now 可以是未來時間（展示快轉）/ Run all jobs once; now may be in the future for demos */
    public RunResult run(Instant now) {
        int subs = subscriptions.processDue(now);
        int deleted = accounts.purgeDue(now);
        return new RunResult(subs, deleted);
    }

    /** 排程結果 / Job result */
    public record RunResult(int subscriptions, int deletedAccounts) {
    }
}

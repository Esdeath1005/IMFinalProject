package com.sportmap.profile;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 訂閱 / Subscriptions.
 */
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByUserId(Long userId);

    // 到期要處理的訂閱（續訂或結束）/ Subscriptions whose period has ended
    List<Subscription> findByStatusInAndCurrentPeriodEndBefore(List<Subscription.Status> statuses, Instant time);

    void deleteByUserId(Long userId);
}

package com.sportmap.profile;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.common.ApiException;
import com.sportmap.profile.ProfileDtos.CheckoutRequest;
import com.sportmap.profile.ProfileDtos.PaymentView;
import com.sportmap.profile.ProfileDtos.PlanView;
import com.sportmap.profile.ProfileDtos.SubscriptionView;

/**
 * 訂閱與付款：看方案、訂閱（模擬扣款）、取消／恢復續訂、付款紀錄、到期自動續訂。
 * Subscriptions: list plans, subscribe (mock charge), cancel or resume renewal, payment history, auto renewal.
 *
 * 其他工作包判斷是不是 Pro：subscriptionService.entitlements(userId).advancedStats()
 * Other packages check Pro features with subscriptionService.entitlements(userId).
 */
@Service
public class SubscriptionService {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(TAIPEI);

    private final SubscriptionRepository subscriptions;
    private final PaymentRepository payments;
    private final MockPaymentGateway gateway;
    private final NotificationService notifications;

    public SubscriptionService(SubscriptionRepository subscriptions, PaymentRepository payments,
                               MockPaymentGateway gateway, NotificationService notifications) {
        this.subscriptions = subscriptions;
        this.payments = payments;
        this.gateway = gateway;
        this.notifications = notifications;
    }

    public List<PlanView> plans() {
        return java.util.Arrays.stream(Plan.values()).map(PlanView::of).toList();
    }

    /** 現在有效的方案（到期或沒訂閱就是 FREE）/ The plan in effect now; FREE when none or expired */
    @Transactional(readOnly = true)
    public Plan currentPlan(long userId) {
        return subscriptions.findByUserId(userId).filter(Subscription::isProNow).map(Subscription::getPlan)
                .orElse(Plan.FREE);
    }

    public Plan.Entitlements entitlements(long userId) {
        return currentPlan(userId).entitlements();
    }

    @Transactional(readOnly = true)
    public SubscriptionView view(long userId) {
        Optional<Subscription> sub = subscriptions.findByUserId(userId);
        Plan plan = sub.filter(Subscription::isProNow).map(Subscription::getPlan).orElse(Plan.FREE);
        if (sub.isEmpty() || plan == Plan.FREE) {
            return new SubscriptionView(Plan.FREE.name(), Plan.FREE.displayName(),
                    sub.map(s -> s.getStatus().name()).orElse("NONE"), false, null, null, null, null,
                    Plan.FREE.entitlements());
        }
        Subscription s = sub.get();
        return new SubscriptionView(plan.name(), plan.displayName(), s.getStatus().name(), s.isAutoRenew(),
                s.getCurrentPeriodEnd(), s.isAutoRenew() ? s.getCurrentPeriodEnd() : null,
                s.getCardBrand(), s.getCardLast4(), plan.entitlements());
    }

    /**
     * 訂閱或換方案：模擬扣款成功後立刻生效，從今天開始算一期（不按比例退費，畢業專題簡化）。
     * Subscribe or switch plans: takes effect after the mock charge; a new period starts today (no proration).
     */
    @Transactional(noRollbackFor = ApiException.class)
    public SubscriptionView checkout(long userId, CheckoutRequest req) {
        Plan plan = parsePlan(req.plan());
        if (!plan.isPro()) {
            throw ApiException.badRequest("PLAN_INVALID", "請選擇 PRO_MONTHLY 或 PRO_YEARLY");
        }
        Subscription sub = subscriptions.findByUserId(userId).orElseGet(() -> new Subscription(userId));
        if (sub.isProNow() && sub.getPlan() == plan && sub.getStatus() == Subscription.Status.ACTIVE) {
            throw ApiException.conflict("ALREADY_SUBSCRIBED", "你已經是" + plan.displayName() + "了");
        }
        MockPaymentGateway.Result result = gateway.charge(plan.priceTwd(), req.cardNumber(), req.expMonth(),
                req.expYear(), req.cvc());
        payments.save(new Payment(userId, plan, Payment.Kind.NEW, result));
        if (!result.success()) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED", "付款失敗：" + result.failureReason(),
                    Map.of("reason", result.failureReason()));
        }
        Instant now = Instant.now();
        sub.setPlan(plan);
        sub.setStatus(Subscription.Status.ACTIVE);
        sub.setAutoRenew(true);
        sub.setCanceledAt(null);
        sub.setCurrentPeriodStart(now);
        sub.setCurrentPeriodEnd(addPeriod(now, plan));
        sub.setCardBrand(result.cardBrand());
        sub.setCardLast4(result.cardLast4());
        subscriptions.save(sub);
        notifications.notify(userId, NotificationType.SYSTEM, "已升級為 " + plan.displayName(),
                "付款 NT$" + plan.priceTwd() + " 成功（" + result.cardBrand() + " 末四碼 " + result.cardLast4()
                        + "），下次續訂日 " + DATE.format(sub.getCurrentPeriodEnd()) + "。", "sportmap://settings/subscription");
        return view(userId);
    }

    /** 取消續訂：到期前仍是 Pro / Cancel renewal; Pro remains until the period ends */
    @Transactional
    public SubscriptionView cancel(long userId) {
        Subscription sub = subscriptions.findByUserId(userId).filter(Subscription::isProNow)
                .orElseThrow(() -> ApiException.badRequest("NOT_SUBSCRIBED", "目前沒有訂閱"));
        if (sub.getStatus() == Subscription.Status.ACTIVE) {
            sub.setStatus(Subscription.Status.CANCELED);
            sub.setAutoRenew(false);
            sub.setCanceledAt(Instant.now());
            subscriptions.save(sub);
            notifications.notify(userId, NotificationType.SYSTEM, "已取消自動續訂",
                    "Pro 功能可以用到 " + DATE.format(sub.getCurrentPeriodEnd()) + "，之後回到免費方案。", null);
        }
        return view(userId);
    }

    /** 到期前反悔，恢復自動續訂 / Resume renewal before the period ends */
    @Transactional
    public SubscriptionView resume(long userId) {
        Subscription sub = subscriptions.findByUserId(userId).filter(Subscription::isProNow)
                .orElseThrow(() -> ApiException.badRequest("NOT_SUBSCRIBED", "訂閱已到期，請重新訂閱"));
        sub.setStatus(Subscription.Status.ACTIVE);
        sub.setAutoRenew(true);
        sub.setCanceledAt(null);
        subscriptions.save(sub);
        return view(userId);
    }

    @Transactional(readOnly = true)
    public List<PaymentView> payments(long userId) {
        return payments.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream().map(PaymentView::of).toList();
    }

    /**
     * 處理到期的訂閱（每天排程，也可以用 /api/demo 快轉）：自動續訂或結束。
     * Handles subscriptions whose period ended (daily job, or the demo fast-forward): renew or end them.
     *
     * @param now 當作「現在」的時間（展示快轉用）/ The time treated as now (for the demo fast-forward)
     * @return 處理了幾筆 / How many were handled
     */
    @Transactional
    public int processDue(Instant now) {
        List<Subscription> due = subscriptions.findByStatusInAndCurrentPeriodEndBefore(
                List.of(Subscription.Status.ACTIVE, Subscription.Status.CANCELED), now);
        for (Subscription sub : due) {
            if (sub.getStatus() == Subscription.Status.ACTIVE && sub.isAutoRenew()) {
                MockPaymentGateway.Result result = gateway.chargeSavedCard(sub.getPlan().priceTwd(), sub.getCardBrand(),
                        sub.getCardLast4());
                payments.save(new Payment(sub.getUserId(), sub.getPlan(), Payment.Kind.RENEWAL, result));
                if (result.success()) {
                    // 從原本的到期日接著算，連續多期就連續加 / Continue from the old end, catching up if needed
                    Instant start = sub.getCurrentPeriodEnd();
                    Instant end = addPeriod(start, sub.getPlan());
                    while (!end.isAfter(now)) {
                        start = end;
                        end = addPeriod(start, sub.getPlan());
                    }
                    sub.setCurrentPeriodStart(start);
                    sub.setCurrentPeriodEnd(end);
                    notifications.notify(sub.getUserId(), NotificationType.SYSTEM, "已自動續訂",
                            sub.getPlan().displayName() + " 已續訂 NT$" + sub.getPlan().priceTwd() + "，下次續訂日 "
                                    + DATE.format(end) + "。", "sportmap://settings/subscription");
                } else {
                    sub.setStatus(Subscription.Status.PAST_DUE);
                    notifications.notify(sub.getUserId(), NotificationType.SYSTEM, "續訂扣款失敗",
                            "請到「訂閱與付款」更新付款方式。", "sportmap://settings/subscription");
                }
            } else {
                sub.setStatus(Subscription.Status.EXPIRED);
                notifications.notify(sub.getUserId(), NotificationType.SYSTEM, "Pro 方案已到期",
                        "已回到免費方案，你的打卡與足跡都還在。", "sportmap://settings/subscription");
            }
            subscriptions.save(sub);
        }
        return due.size();
    }

    /** 帳號申請刪除時停止續訂 / Stop renewal when deletion is requested */
    @Transactional
    public void stopRenewal(long userId) {
        subscriptions.findByUserId(userId).ifPresent(sub -> {
            if (sub.getStatus() == Subscription.Status.ACTIVE) {
                sub.setStatus(Subscription.Status.CANCELED);
                sub.setAutoRenew(false);
                sub.setCanceledAt(Instant.now());
                subscriptions.save(sub);
            }
        });
    }

    /** Instant 不能直接加「月」，先轉成台北時間再加 / Instant can't add months directly, so go through Taipei time */
    static Instant addPeriod(Instant from, Plan plan) {
        return from.atZone(TAIPEI).plus(plan.period()).toInstant();
    }

    private static Plan parsePlan(String value) {
        try {
            return Plan.valueOf(value == null ? "" : value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("PLAN_INVALID", "請選擇 PRO_MONTHLY 或 PRO_YEARLY");
        }
    }
}

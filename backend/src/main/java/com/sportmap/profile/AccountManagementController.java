package com.sportmap.profile;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.auth.AuthPrincipal;
import com.sportmap.auth.TokenService;
import com.sportmap.profile.ProfileDtos.AccountStatusResponse;
import com.sportmap.profile.ProfileDtos.CheckoutRequest;
import com.sportmap.profile.ProfileDtos.DeleteAccountRequest;
import com.sportmap.profile.ProfileDtos.DeleteWithPasswordRequest;
import com.sportmap.profile.ProfileDtos.PaymentView;
import com.sportmap.profile.ProfileDtos.PlanView;
import com.sportmap.profile.ProfileDtos.SubscriptionView;

import jakarta.validation.Valid;

/**
 * 設定 → 資料與儲存、訂閱與付款、帳號管理。標「🔒」的要帶 X-Reauth-Token。
 * Settings → data, subscription and account management. 🔒 needs the X-Reauth-Token header.
 *
 * GET  /api/me/export                     🔒 下載我的資料（zip）/ Download my data (zip)
 * GET  /api/plans                            方案列表（公開）/ Plans (public)
 * GET  /api/me/subscription                  目前方案 / Current subscription
 * POST /api/me/subscription/checkout         訂閱或換方案（模擬付款）/ Subscribe or switch (mock payment)
 * POST /api/me/subscription/cancel           取消自動續訂 / Cancel renewal
 * POST /api/me/subscription/resume           恢復自動續訂 / Resume renewal
 * GET  /api/me/payments                      付款紀錄 / Payment history
 * POST /api/me/deactivate                 🔒 暫時停用帳號 / Deactivate
 * POST /api/me/delete                     🔒 申請刪除帳號（7 天冷靜期）/ Request deletion (7-day grace)
 */
@RestController
public class AccountManagementController {

    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final AccountManagementService accounts;
    private final DataExportService exports;
    private final SubscriptionService subscriptions;
    private final TokenService tokens;

    public AccountManagementController(AccountManagementService accounts, DataExportService exports,
                                       SubscriptionService subscriptions, TokenService tokens) {
        this.accounts = accounts;
        this.exports = exports;
        this.subscriptions = subscriptions;
        this.tokens = tokens;
    }

    // ===== 資料 / Data =====

    @GetMapping("/api/me/export")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal AuthPrincipal me,
                                         @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        byte[] zip = exports.export(me);
        String name = "sportmap-" + exports.usernameOf(me.userId()) + "-"
                + LocalDate.now(ZoneId.of("Asia/Taipei")).format(FILE_DATE) + ".zip";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(zip);
    }

    // ===== 訂閱 / Subscription =====

    @GetMapping("/api/plans")
    public List<PlanView> plans() {
        return subscriptions.plans();
    }

    @GetMapping("/api/me/subscription")
    public SubscriptionView subscription(@AuthenticationPrincipal AuthPrincipal me) {
        return subscriptions.view(me.userId());
    }

    @PostMapping("/api/me/subscription/checkout")
    public SubscriptionView checkout(@AuthenticationPrincipal AuthPrincipal me,
                                     @Valid @RequestBody CheckoutRequest req) {
        return subscriptions.checkout(me.userId(), req);
    }

    @PostMapping("/api/me/subscription/cancel")
    public SubscriptionView cancel(@AuthenticationPrincipal AuthPrincipal me) {
        return subscriptions.cancel(me.userId());
    }

    @PostMapping("/api/me/subscription/resume")
    public SubscriptionView resume(@AuthenticationPrincipal AuthPrincipal me) {
        return subscriptions.resume(me.userId());
    }

    @GetMapping("/api/me/payments")
    public List<PaymentView> payments(@AuthenticationPrincipal AuthPrincipal me) {
        return subscriptions.payments(me.userId());
    }

    // ===== 帳號管理 / Account management =====

    @PostMapping("/api/me/deactivate")
    public AccountStatusResponse deactivate(@AuthenticationPrincipal AuthPrincipal me,
                                            @RequestHeader(value = "X-Reauth-Token", required = false) String reauth) {
        tokens.requireReauth(me, reauth);
        return accounts.deactivate(me);
    }

    /**
     * 規格第 4 節的刪除帳號：body 只有 password，成功回 204。App 目前用的是上面的 POST /api/me/delete。
     * The spec's deletion endpoint: the body holds only the password; 204 on success. The app uses POST /api/me/delete.
     */
    @DeleteMapping("/api/me")
    public ResponseEntity<Void> deleteWithPassword(@AuthenticationPrincipal AuthPrincipal me,
                                                   @Valid @RequestBody DeleteWithPasswordRequest req) {
        accounts.requestDeletionWithPassword(me, req.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/me/delete")
    public AccountStatusResponse delete(@AuthenticationPrincipal AuthPrincipal me,
                                        @RequestHeader(value = "X-Reauth-Token", required = false) String reauth,
                                        @Valid @RequestBody DeleteAccountRequest req) {
        tokens.requireReauth(me, reauth);
        return accounts.requestDeletion(me, req.confirmUsername());
    }
}

package com.sportmap.auth;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 已連結的第三方登入。Google 是真的驗證，Apple、Facebook 是模擬（simulated = true）。
 * A linked third-party sign-in. Google is verified for real; Apple and Facebook are simulated.
 * 對應資料表 linked_accounts / Maps to linked_accounts.
 */
@Entity
@Table(name = "linked_accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_linked_provider_subject", columnNames = {"provider", "providerUserId"}),
        @UniqueConstraint(name = "uk_linked_user_provider", columnNames = {"userId", "provider"})})
public class LinkedAccount {

    /** 第三方平台 / Provider */
    public enum Provider {
        GOOGLE, APPLE, FACEBOOK
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Provider provider;

    // 對方平台的使用者編號（Google 的 sub）/ The provider's user id (Google's sub)
    @Column(nullable = false, length = 100)
    private String providerUserId;

    @Column(length = 254)
    private String email;

    @Column(nullable = false)
    private boolean simulated;

    @Column(nullable = false)
    private Instant linkedAt;

    protected LinkedAccount() {
    }

    public LinkedAccount(Long userId, Provider provider, String providerUserId, String email, boolean simulated) {
        this.userId = userId;
        this.provider = provider;
        this.providerUserId = providerUserId;
        this.email = email;
        this.simulated = simulated;
        this.linkedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Provider getProvider() {
        return provider;
    }

    public String getProviderUserId() {
        return providerUserId;
    }

    public String getEmail() {
        return email;
    }

    public boolean isSimulated() {
        return simulated;
    }

    public Instant getLinkedAt() {
        return linkedAt;
    }
}

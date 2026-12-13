package com.sportmap.auth;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 已連結的第三方登入 / Linked third-party sign-ins.
 */
public interface LinkedAccountRepository extends JpaRepository<LinkedAccount, Long> {

    Optional<LinkedAccount> findByProviderAndProviderUserId(LinkedAccount.Provider provider, String providerUserId);

    Optional<LinkedAccount> findByUserIdAndProvider(Long userId, LinkedAccount.Provider provider);

    List<LinkedAccount> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}

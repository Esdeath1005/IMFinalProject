package com.sportmap.auth;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import com.sportmap.common.ApiException;

/**
 * 用 Google 公開金鑰驗證 ID Token：簽章、期限、發行者、對象（我們的 Client ID）都要對。
 * Checks a Google ID token against Google's public keys: signature, expiry, issuer and audience (our client ID).
 *
 * 設定：環境變數 GOOGLE_CLIENT_ID＝Google Cloud 建立的「網頁應用程式」用戶端 ID（App 端的 serverClientId 也填這個）。
 * Setup: GOOGLE_CLIENT_ID is the "Web application" OAuth client ID; the app uses the same value as serverClientId.
 */
@Component
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final String JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final List<String> clientIds;
    private volatile JwtDecoder decoder;

    public NimbusGoogleTokenVerifier(@Value("${app.google.client-ids:}") String clientIds) {
        this.clientIds = Arrays.stream(clientIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (clientIds.isEmpty()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GOOGLE_NOT_CONFIGURED",
                    "後端還沒設定 Google 登入（GOOGLE_CLIENT_ID）");
        }
        Jwt jwt;
        try {
            jwt = decoder().decode(idToken);
        } catch (JwtException e) {
            throw ApiException.unauthorized("GOOGLE_TOKEN_INVALID", "Google 登入驗證失敗，請再試一次");
        }
        Boolean verified = jwt.getClaimAsBoolean("email_verified");
        return new GoogleIdentity(jwt.getSubject(), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(verified), jwt.getClaimAsString("name"), jwt.getClaimAsString("picture"));
    }

    // 第一次用到才建立，會去抓 Google 公開金鑰 / Built on first use; fetches Google's public keys
    private JwtDecoder decoder() {
        JwtDecoder d = decoder;
        if (d == null) {
            NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(JWKS_URI).build();
            JwtClaimValidator<Object> issuer = new JwtClaimValidator<>(JwtClaimNames.ISS,
                    iss -> iss != null && ISSUERS.contains(iss.toString()));
            JwtClaimValidator<Object> audience = new JwtClaimValidator<>(JwtClaimNames.AUD,
                    aud -> aud instanceof Collection<?> list
                            ? list.stream().anyMatch(a -> clientIds.contains(String.valueOf(a)))
                            : aud != null && clientIds.contains(aud.toString()));
            nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), issuer, audience));
            decoder = nimbus;
            d = nimbus;
        }
        return d;
    }
}

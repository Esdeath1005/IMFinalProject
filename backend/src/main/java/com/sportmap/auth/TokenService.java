package com.sportmap.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

import com.sportmap.common.ApiException;

/**
 * 簽發與檢查 JWT。三種 token 用 typ 區分，不能互相冒用：
 * Issues and checks JWTs. Three kinds, told apart by the typ claim so one can't stand in for another:
 * <ul>
 *   <li>access：登入 token，放在 Authorization: Bearer 標頭，預設 30 天 / Login token for the Authorization header</li>
 *   <li>2fa：密碼對了、還差兩步驟驗證碼時的暫時憑證，5 分鐘 / Short-lived ticket between password and 2FA code</li>
 *   <li>reauth：敏感操作前重新輸入密碼後拿到，5 分鐘，放在 X-Reauth-Token 標頭 / Proof of a fresh password check</li>
 * </ul>
 */
@Service
public class TokenService {

    public static final String ACCESS = "access";
    public static final String CHALLENGE = "2fa";
    public static final String REAUTH = "reauth";

    public static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
    public static final Duration REAUTH_TTL = Duration.ofMinutes(5);

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration accessTtl;

    public TokenService(JwtEncoder encoder, JwtDecoder decoder,
                        @Value("${app.auth.token-days:30}") long tokenDays) {
        this.encoder = encoder;
        this.decoder = decoder;
        this.accessTtl = Duration.ofDays(tokenDays);
    }

    public String accessToken(long userId, long sessionId) {
        return issue(ACCESS, userId, sessionId, accessTtl);
    }

    public String challengeToken(long userId) {
        return issue(CHALLENGE, userId, null, CHALLENGE_TTL);
    }

    public String reauthToken(long userId, long sessionId) {
        return issue(REAUTH, userId, sessionId, REAUTH_TTL);
    }

    public Duration accessTtl() {
        return accessTtl;
    }

    private String issue(String type, long userId, Long sessionId, Duration ttl) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("sportmap")
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .id(UUID.randomUUID().toString())
                .claim("typ", type);
        if (sessionId != null) {
            claims.claim("sid", sessionId);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    /**
     * 驗證簽章、期限與種類，失敗丟 401 TOKEN_INVALID。
     * Checks signature, expiry and type; throws 401 TOKEN_INVALID on failure.
     */
    public Jwt parse(String token, String expectedType) {
        Jwt jwt;
        try {
            jwt = decoder.decode(token);
        } catch (JwtException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID", "登入資訊已失效，請重新登入");
        }
        if (!expectedType.equals(jwt.getClaimAsString("typ"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID", "登入資訊已失效，請重新登入");
        }
        return jwt;
    }

    public static long userId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    public static Long sessionId(Jwt jwt) {
        Object value = jwt.getClaim("sid");
        return value instanceof Number n ? n.longValue() : null;
    }

    /**
     * 敏感操作（改密碼、改 Email、刪帳號…）呼叫這個檢查 X-Reauth-Token。
     * Sensitive operations call this to check the X-Reauth-Token header.
     * 沒帶或過期 → 403 REAUTH_REQUIRED，App 跳出「請輸入密碼」，呼叫 POST /api/auth/reauth 後重送。
     * Missing or expired → 403 REAUTH_REQUIRED; the app asks for the password, calls POST /api/auth/reauth and retries.
     */
    public void requireReauth(AuthPrincipal me, String reauthToken) {
        if (reauthToken == null || reauthToken.isBlank()) {
            throw ApiException.forbidden("REAUTH_REQUIRED", "這個操作需要再次確認身分，請輸入密碼");
        }
        Jwt jwt;
        try {
            jwt = parse(reauthToken, REAUTH);
        } catch (ApiException e) {
            throw ApiException.forbidden("REAUTH_REQUIRED", "身分確認已過期，請重新輸入密碼");
        }
        if (userId(jwt) != me.userId() || !Objects.equals(sessionId(jwt), me.sessionId())) {
            throw ApiException.forbidden("REAUTH_REQUIRED", "身分確認已過期，請重新輸入密碼");
        }
    }
}

package com.sportmap.auth;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * 哪些 API 要登入、怎麼驗證 token。
 * Which APIs need a login and how tokens are checked.
 *
 * 規則 / Rules:
 * - 公開：/api/health、/api/places/**、/api/weather、/api/auth/**（登出與 reauth 除外）、GET /api/users/**、/api/plans、/api/app/info、/admin
 * - Public: health, places, auth (except logout and reauth), public profiles, plans, app info, admin pages
 * - 其他 /api/** 都要帶 Authorization: Bearer &lt;token&gt;，沒帶回 401
 * - Every other /api/** needs a Bearer token, otherwise 401
 *
 * 新增公開 API 的工作包，請在群組說一聲由第 1 份負責人加進來。
 * Packages that add a public API: ask the share-1 owner to add it here.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtSigningKey(@Value("${app.auth.jwt-secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.auth.jwt-secret（JWT_SECRET）至少要 32 個字元 / must be at least 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, TokenService tokenService,
                                                   UserSessionRepository sessionRepository) throws Exception {
        http
                // App 用 token 不用 cookie，不需要 CSRF / Token-based API without cookies, so no CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout", "/api/auth/reauth").authenticated()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/health", "/api/places", "/api/places/**", "/api/weather").permitAll()
                        .requestMatchers("/api/plans", "/api/app/info", "/api/demo/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/users/**").permitAll()
                        .requestMatchers("/admin", "/admin/**", "/uploads/**", "/legal/**", "/error").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                // 沒登入時回 JSON 401（App 收到就回登入頁）/ Answer 401 as JSON; the app returns to the login screen
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, ex) -> {
                    response.setStatus(401);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write("{\"code\":\"UNAUTHENTICATED\",\"message\":\"請先登入\",\"details\":{}}");
                }))
                .addFilterBefore(new JwtAuthFilter(tokenService, sessionRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}

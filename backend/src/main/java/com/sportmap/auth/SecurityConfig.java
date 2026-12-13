package com.sportmap.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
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

import jakarta.servlet.http.HttpServletResponse;

/**
 * 哪些 API 要登入、怎麼驗證 token。
 * Which APIs need a login and how tokens are checked.
 *
 * 規則 / Rules:
 * - 公開：/api/health、/api/places/**、/api/weather、/api/auth/**（登出與 reauth 除外）、GET /api/users/**、/api/plans、/api/app/info
 * - Public: health, places, auth (except logout and reauth), public profiles, plans, app info
 * - /api/auth/** 每個 IP 每分鐘最多 20 次（AuthRateLimitFilter）/ At most 20 auth requests a minute per IP
 * - /admin/** 另一條設定：表單登入、只限 ADMIN / /admin/** has its own chain: form login, ADMIN only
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

    /** 系統時鐘；測試可以換成固定時間 / System clock; tests may replace it with a fixed one */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * 後台 /admin/**：表單登入（session）、只限 ADMIN、開 CSRF。登入頁 /admin/login。
     * Back office /admin/**: form login with a session, ADMIN only, CSRF on. Login page at /admin/login.
     *
     * 一般 USER 帳密正確也能登入，但每一頁都是 403（規格第 2 節）。
     * A plain USER with the right password signs in but gets 403 on every page (spec section 2).
     */
    @Bean
    @Order(1)
    public SecurityFilterChain adminFilterChain(HttpSecurity http, AdminUserDetailsService adminUsers,
                                                PasswordEncoder passwordEncoder) throws Exception {
        // 這種寫法在 Spring Security 6.x 各版本都能編譯 / This form compiles on every Spring Security 6.x release
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(adminUsers);
        provider.setPasswordEncoder(passwordEncoder);
        http
                .securityMatcher("/admin", "/admin/**")
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/admin/login", "/admin/admin.css").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(f -> f
                        .loginPage("/admin/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/admin", true)
                        .failureUrl("/admin/login?error")
                        .permitAll())
                .logout(l -> l
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout"));
        return http.build();
    }

    /**
     * App 用的 API（其他所有路徑）：JWT、stateless、關 CSRF。
     * App APIs (every other path): JWT, stateless, CSRF off.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http, TokenService tokenService,
                                                   UserSessionRepository sessionRepository, Clock clock,
                                                   @Value("${app.auth.rate-limit-per-minute:20}") int rateLimit)
            throws Exception {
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
                        .requestMatchers(HttpMethod.GET, "/api/files/avatars/**").permitAll()
                        .requestMatchers("/uploads/**", "/legal/**", "/error").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                // 401／403 也用統一錯誤格式 / 401 and 403 use the shared error format too
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) ->
                                writeError(response, 401, "UNAUTHENTICATED", "請先登入"))
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(response, 403, "FORBIDDEN", "權限不足")))
                .addFilterBefore(new AuthRateLimitFilter(rateLimit, clock), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtAuthFilter(tokenService, sessionRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message
                + "\",\"fieldErrors\":[],\"details\":{}}");
    }
}

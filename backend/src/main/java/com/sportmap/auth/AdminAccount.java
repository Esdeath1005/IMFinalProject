package com.sportmap.auth;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 後台（/admin）表單登入後的身分：帶著使用者 id，讓 common.CurrentUser 在後台頁面也拿得到真正的管理員 id。
 * The identity after the /admin form login. It carries the user id so common.CurrentUser returns the real
 * administrator on back-office pages too.
 *
 * 權限是 ROLE_ + 使用者角色；一般 USER 也能通過帳密檢查，但進 /admin 會被擋成 403（規格第 2 節「後台登入」）。
 * Authorities are ROLE_ + the user's role. A plain USER passes the password check but gets 403 on /admin
 * (spec section 2, "admin login").
 */
public record AdminAccount(long userId, String email, String passwordHash, User.Role role, boolean enabled,
                           boolean locked) implements UserDetails {

    public static AdminAccount of(User u) {
        return new AdminAccount(u.getId(), u.getEmail(), u.getPasswordHash(), u.getRole(),
                u.getStatus() == User.Status.ACTIVE && u.isEmailVerified(), u.isLocked());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash == null ? "" : passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}

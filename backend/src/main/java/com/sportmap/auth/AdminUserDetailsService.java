package com.sportmap.auth;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 給後台表單登入用：用 Email 找帳號（大小寫與空白先正規化）。App 的 API 不走這裡，走 JWT。
 * Used by the /admin form login: finds the account by email (normalized first). App APIs use JWTs, not this.
 */
@Service
public class AdminUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AdminUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(AuthService.normalizeEmail(email))
                .filter(u -> u.getStatus() != User.Status.DELETED && u.hasPassword())
                .map(AdminAccount::of)
                .orElseThrow(() -> new UsernameNotFoundException("帳號或密碼不正確 / Bad credentials"));
    }
}

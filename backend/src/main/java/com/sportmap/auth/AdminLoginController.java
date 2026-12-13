package com.sportmap.auth;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 後台登入頁 GET /admin/login（POST 由 Spring Security 處理，見 SecurityConfig.adminFilterChain）。
 * Back-office login page GET /admin/login; the POST is handled by Spring Security (SecurityConfig.adminFilterChain).
 */
@Controller
public class AdminLoginController {

    @GetMapping("/admin/login")
    public String login() {
        return "admin/login";
    }
}

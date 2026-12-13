package com.sportmap.profile;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.auth.AuthDtos.UserView;
import com.sportmap.auth.UserRepository;
import com.sportmap.common.CurrentUser;

/**
 * 我的帳號（工作包 B，功能 #2）。目前只有讀取；修改個人資料之後加在這裡。
 * My account (work package B, feature #2). Read-only for now; profile editing goes here next.
 *
 * GET /api/me  目前登入的會員；沒帶 token 是示範使用者 / The signed-in member; the demo user without a token
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserRepository users;

    public MeController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    public UserView me() {
        return users.findById(CurrentUser.id())
                .map(UserView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個會員 / Member not found"));
    }
}

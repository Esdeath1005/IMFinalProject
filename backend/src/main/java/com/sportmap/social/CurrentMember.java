package com.sportmap.social;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.auth.UserRepository;
import com.sportmap.common.CurrentUser;

/**
 * 取得「目前登入的使用者」在社群裡對應的會員。
 * 用第 1 份的登入 token 找出使用者（common.CurrentUser），再找 members.userId 相同的會員；
 * 第一次使用社群功能的帳號，會自動建立一位會員，名稱用帳號的顯示名稱。
 * 示範帳號 trail@example.com（使用者 1）對應示範資料裡的「我」。
 *
 * Returns the social member of the signed-in user: the token's user (common.CurrentUser) is matched to
 * members.userId; an account using the social features for the first time gets a member named after its
 * display name. The demo account trail@example.com (user 1) is the seeded member 我.
 */
@Component
public class CurrentMember {

    private final MemberRepository memberRepository;
    private final UserRepository userRepository;

    public CurrentMember(MemberRepository memberRepository, UserRepository userRepository) {
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Member get() {
        return forUser(CurrentUser.id());
    }

    /** 任一個帳號對應的會員，沒有就建立（接受好友邀請時用）/ The member of any account, created if missing */
    @Transactional
    public Member forUser(long userId) {
        return memberRepository.findByUserId(userId).orElseGet(() -> create(userId));
    }

    // 第一次用社群功能：建立會員，名稱重複就加上編號 / First use: create a member, adding the id if the name is taken
    private Member create(long userId) {
        String name = userRepository.findById(userId)
                .map(u -> u.getDisplayName() != null && !u.getDisplayName().isBlank() ? u.getDisplayName() : u.getUsername())
                .filter(n -> n != null && !n.isBlank())
                .orElse("使用者");
        if (name.length() > 24) {
            name = name.substring(0, 24);
        }
        if (memberRepository.findByName(name).isPresent()) {
            name = name + "#" + userId;
        }
        return memberRepository.save(new Member(name, "#2F5D3A", userId));
    }
}

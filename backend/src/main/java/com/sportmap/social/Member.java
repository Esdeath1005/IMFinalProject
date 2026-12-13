package com.sportmap.social;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 社群裡的一位會員，對應資料表 members。登入的使用者用 userId 連到第 1 份的 users；
 * 示範好友（阿哲、小美…）沒有帳號，userId 是 null。
 *
 * A member in the social features. Maps to the members table. Signed-in users link to share 1's users through
 * userId; the demo friends have no account, so their userId is null.
 */
@Entity
@Table(name = "members")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    // 顯示名稱，例如「阿哲」/ Display name
    @Column(nullable = false, length = 30, unique = true)
    public String name;

    // 頭像底色，例如 #8E5BB5 / Avatar background color
    @Column(nullable = false, length = 9)
    public String avatarColor;

    // 對應的登入帳號（users.id）；示範好友沒有帳號，所以是 null / The linked account (users.id); null for demo friends
    @Column(unique = true)
    public Long userId;

    protected Member() {
    }

    public Member(String name, String avatarColor, Long userId) {
        this.name = name;
        this.avatarColor = avatarColor;
        this.userId = userId;
    }

    /** 是不是現在登入的人 / Whether this member is the signed-in user */
    public boolean isViewer() {
        return userId != null && userId == com.sportmap.common.CurrentUser.id();
    }
}

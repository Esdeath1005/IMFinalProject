package com.sportmap.common;

/**
 * 目前登入的使用者。登入功能（第 1 份，工作包 A）完成前，先固定用示範使用者 id = 1。
 * 第 1 份做好登入後，把 id() 改成從登入 token 取得使用者，其他程式都不用改。
 *
 * The signed-in user. Until sign-in (share 1, package A) exists, this is always demo user id 1.
 * Once sign-in exists, change id() to read the user from the token; callers stay the same.
 */
public final class CurrentUser {

    // 示範使用者 / Demo user
    public static final long DEMO_USER_ID = 1L;

    private CurrentUser() {
    }

    public static long id() {
        return DEMO_USER_ID;
    }
}

package com.sportmap.app.common.network;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 目前登入的帳號：token 與基本資料，存在手機裡（App 關掉再開還是登入狀態）。
 * The signed-in account: token and basic info, kept on the phone so the app stays signed in after restart.
 *
 * 用法 / Usage:
 * - 登入成功：Session.signIn(token, userId, username, displayName)
 * - 判斷有沒有登入：Session.isSignedIn()
 * - 登出：Session.clear()
 * 「離線示範模式」：連不到後端時用示範帳號進入，沒有 token，各畫面顯示示範資料。
 * Offline demo mode: entered with the demo account when the backend is unreachable; no token, demo data everywhere.
 */
public final class Session {

    private static final String PREFS = "sportmap_session";

    private static SharedPreferences prefs;
    private static Context appContext;

    private Session() {
    }

    /** App 啟動時呼叫一次（SportMapApp）/ Called once when the app starts */
    public static synchronized void init(Context context) {
        if (prefs == null) {
            appContext = context.getApplicationContext();
            prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }
    }

    static Context appContext() {
        return appContext;
    }

    public static boolean isSignedIn() {
        return token() != null;
    }

    public static String token() {
        return prefs == null ? null : prefs.getString("token", null);
    }

    public static long userId() {
        return prefs == null ? 0 : prefs.getLong("userId", 0);
    }

    public static String username() {
        return prefs == null ? null : prefs.getString("username", null);
    }

    public static String displayName() {
        return prefs == null ? null : prefs.getString("displayName", null);
    }

    /** 離線示範模式（沒有 token）/ Offline demo mode (no token) */
    public static boolean isOfflineDemo() {
        return prefs != null && prefs.getBoolean("offlineDemo", false);
    }

    public static void signIn(String token, long userId, String username, String displayName) {
        if (prefs == null) {
            return;
        }
        prefs.edit()
                .putString("token", token)
                .putLong("userId", userId)
                .putString("username", username)
                .putString("displayName", displayName)
                .putBoolean("offlineDemo", false)
                .apply();
    }

    /** 更新顯示用的名稱（改暱稱、@ID 後）/ Update cached names after a profile change */
    public static void updateNames(String username, String displayName) {
        if (prefs != null) {
            prefs.edit().putString("username", username).putString("displayName", displayName).apply();
        }
    }

    public static void startOfflineDemo() {
        if (prefs != null) {
            prefs.edit().clear().putBoolean("offlineDemo", true).apply();
        }
    }

    public static void clear() {
        if (prefs != null) {
            prefs.edit().clear().apply();
        }
    }
}

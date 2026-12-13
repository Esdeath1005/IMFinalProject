package com.sportmap.app.auth;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.widget.Toast;

import com.sportmap.app.common.network.Session;

import java.util.HashMap;
import java.util.Map;

/**
 * 登入成功後的共用流程：存 token、決定去新手設定還是地圖。
 * Shared steps after a successful sign-in: store the token, then go to onboarding or the map.
 */
public final class AuthFlow {

    private AuthFlow() {
    }

    /** 這台手機的名稱，登入裝置管理會顯示 / This phone's name, shown in device management */
    public static Map<String, Object> device() {
        Map<String, Object> m = new HashMap<>();
        String model = Build.MODEL == null ? "Android" : Build.MODEL;
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String name = model.toLowerCase().startsWith(maker.toLowerCase()) || maker.isEmpty() ? model : maker + " " + model;
        m.put("deviceName", name.length() > 60 ? name.substring(0, 60) : name);
        m.put("platform", "Android " + Build.VERSION.RELEASE);
        return m;
    }

    /** 加上裝置資訊的請求 / A request body with device info added */
    public static Map<String, Object> withDevice(Map<String, Object> body) {
        body.putAll(device());
        return body;
    }

    /**
     * 登入完成：存 token；新帳號或還沒做新手設定 → 新手設定，否則 → 地圖。
     * Signed in: store the token; new accounts or unfinished onboarding go to onboarding, others to the map.
     */
    public static void finishSignIn(Activity from, AuthModels.LoginResponse r) {
        Session.signIn(r.token, r.user.id, r.user.username, r.user.displayName);
        if (Boolean.TRUE.equals(r.accountRestored)) {
            Toast.makeText(from, "歡迎回來，帳號已恢復", Toast.LENGTH_LONG).show();
        }
        if (Boolean.TRUE.equals(r.newUser) || !r.user.onboardingCompleted) {
            Intent intent = new Intent(from, OnboardingActivity.class);
            intent.putExtra(OnboardingActivity.EXTRA_NAME, r.user.displayName);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            from.startActivity(intent);
            from.finish();
        } else {
            LoginActivity.goToMain(from);
        }
    }
}

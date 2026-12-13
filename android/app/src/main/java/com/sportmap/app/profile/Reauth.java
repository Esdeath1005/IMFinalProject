package com.sportmap.app.profile;

import android.os.SystemClock;
import android.text.InputType;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.auth.GoogleSignIn;
import com.sportmap.app.auth.AuthApi;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.ui.Ui;

import java.util.HashMap;
import java.util.Map;

/**
 * 敏感操作（改密碼、改 Email、關兩步驟、刪帳號…）前，先請使用者再輸入一次密碼。
 * 拿到的 reauthToken 5 分鐘內有效，這段時間內做別的敏感操作不用再輸入。
 *
 * Asks for the password again before a sensitive action. The reauthToken lasts 5 minutes,
 * so other sensitive actions in that window don't ask again.
 *
 * 例 / Example:
 * <pre>
 * Reauth.run(this, token -> Api.call(api.disableTwoFactor(token), this, r -> …, e -> Reauth.retryIfNeeded(e, …)));
 * </pre>
 */
public final class Reauth {

    /** 拿到 reauthToken 之後要做的事 / What to do with the reauthToken */
    public interface WithToken {
        void run(String reauthToken);
    }

    private static String token;
    private static long validUntil;

    private Reauth() {
    }

    public static void run(AppCompatActivity activity, WithToken action) {
        if (token != null && SystemClock.elapsedRealtime() < validUntil) {
            action.run(token);
            return;
        }
        TextInputLayout layout = new TextInputLayout(activity, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint("密碼");
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setSingleLine(true);
        layout.addView(edit);
        FrameLayout wrap = new FrameLayout(activity);
        int p = Ui.dp(activity, 20);
        wrap.setPadding(p, Ui.dp(activity, 8), p, 0);
        wrap.addView(layout);
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("確認是你本人")
                .setMessage("這個操作會影響帳號安全，請再輸入一次密碼。\n（沒有密碼的帳號可以輸入驗證器 App 的 6 位數，或改用 Google 確認）")
                .setView(wrap)
                .setNegativeButton("取消", null)
                .setPositiveButton("確認", (d, w) -> {
                    CharSequence s = edit.getText();
                    String input = s == null ? "" : s.toString().trim();
                    if (input.isEmpty()) {
                        return;
                    }
                    Map<String, Object> body = new HashMap<>();
                    if (input.matches("\\d{6}")) {
                        body.put("code", input);
                    } else {
                        body.put("password", input);
                    }
                    send(activity, body, action);
                });
        if (GoogleSignIn.isConfigured(activity)) {
            dialog.setNeutralButton("用 Google 確認", (d, w) -> GoogleSignIn.start(activity, idToken -> {
                Map<String, Object> body = new HashMap<>();
                body.put("googleIdToken", idToken);
                send(activity, body, action);
            }));
        }
        dialog.show();
    }

    private static void send(AppCompatActivity activity, Map<String, Object> body, WithToken action) {
        Api.call(ApiClient.create(AuthApi.class).reauth(body), activity, r -> {
            token = r.reauthToken;
            // 提早 30 秒過期，避免剛好在後端過期 / Expire 30 s early to stay inside the backend window
            validUntil = SystemClock.elapsedRealtime() + Math.max(0, r.expiresInSeconds - 30) * 1000;
            action.run(token);
        }, e -> Toast.makeText(activity, e.message, Toast.LENGTH_SHORT).show());
    }

    /**
     * 後端說 reauthToken 過期（403 REAUTH_REQUIRED）：清掉再問一次密碼，回傳 true；其他錯誤顯示訊息並回傳 false。
     * On 403 REAUTH_REQUIRED clear the cached token and ask again (returns true); other errors are shown (false).
     */
    public static boolean retryIfNeeded(AppCompatActivity activity, ApiError e, WithToken action) {
        if (e.is("REAUTH_REQUIRED")) {
            clear();
            run(activity, action);
            return true;
        }
        Toast.makeText(activity, e.message, Toast.LENGTH_SHORT).show();
        return false;
    }

    /** 用 reauthToken 建立請求 / Builds a request with the reauthToken */
    public interface CallMaker<T> {
        retrofit2.Call<T> make(String reauthToken);
    }

    /**
     * 最常用的寫法：先確認身分，再送出需要 X-Reauth-Token 的請求；過期會自動再問一次密碼。
     * The usual pattern: confirm identity, then send a request that needs X-Reauth-Token, asking again if it expired.
     */
    public static <T> void call(AppCompatActivity activity, CallMaker<T> maker, Api.Ok<T> ok) {
        call(activity, maker, ok, e -> Toast.makeText(activity, e.message, Toast.LENGTH_SHORT).show());
    }

    public static <T> void call(AppCompatActivity activity, CallMaker<T> maker, Api.Ok<T> ok, Api.Fail fail) {
        run(activity, t -> Api.call(maker.make(t), activity, ok, e -> {
            if (e.is("REAUTH_REQUIRED")) {
                clear();
                call(activity, maker, ok, fail);
            } else {
                fail.run(e);
            }
        }));
    }

    public static void clear() {
        token = null;
        validUntil = 0;
    }
}

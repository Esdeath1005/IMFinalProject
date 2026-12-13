package com.sportmap.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;

import java.util.HashMap;
import java.util.Map;

/**
 * 畫面 23 登入／忘記密碼（工作包 A），已接後端：
 * - Email 或 @使用者名稱＋密碼登入；密碼錯誤顯示剩幾次，錯 5 次鎖 15 分鐘（後端判斷）
 * - 有開兩步驟驗證時，再輸入驗證器 App 或簡訊的 6 位數（也可以輸入備用碼）
 * - 使用 Google 登入
 * - 忘記密碼：寄驗證碼到 Email → 輸入驗證碼和新密碼
 * - 連不到後端時，示範帳號可以進入「離線示範模式」，方便沒開後端的組員開發
 *
 * Screen 23: login and password reset (work package A), wired to the backend: email or @username login,
 * attempts left and a 15-minute lock after five failures (decided by the backend), a 2FA code step,
 * Google sign-in, reset by emailed code, and an offline demo mode for the demo account when the backend is down.
 */
public class LoginActivity extends SimplePageActivity {

    static final String DEMO_EMAIL = "trail@example.com";
    static final String DEMO_PASSWORD = "hiking2026";

    private final AuthApi api = ApiClient.create(AuthApi.class);

    private TextInputLayout email;
    private TextInputLayout password;
    private TextView error;
    private MaterialButton submitButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showLogin();
    }

    private void fade() {
        TransitionManager.beginDelayedTransition(findViewById(R.id.page_root), new Fade().setDuration(180));
    }

    // ===== 登入 / Log in =====
    private void showLogin() {
        setPageTitle("登入");
        content.removeAllViews();
        bottom.removeAllViews();
        content.addView(text("歡迎回來", 24, true, R.color.text_primary), matchWrap(4));
        content.addView(text("登入後繼續點亮你的地圖。", 14, false, R.color.text_secondary), matchWrap(4));

        email = Fields.outlined(this, "Email 或 @使用者名稱", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, false);
        email.setId(R.id.field_email);
        content.addView(email, matchWrap(16));
        password = Fields.outlined(this, "密碼", 0, true);
        password.setId(R.id.field_password);
        content.addView(password, matchWrap(12));

        TextView forgot = text("忘記密碼？", 13, true, R.color.forest);
        forgot.setId(R.id.btn_forgot);
        forgot.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        forgot.setMinHeight(Ui.dp(this, 44));
        forgot.setOnClickListener(v -> showForgot(Fields.text(email).trim()));
        content.addView(forgot, matchWrap(0));

        error = errorBox();
        error.setId(R.id.text_login_error);
        content.addView(error, matchWrap(4));
        Fields.onChange(email, () -> error.setVisibility(View.GONE));
        Fields.onChange(password, () -> error.setVisibility(View.GONE));

        // Google 登入 / Google sign-in
        MaterialButton google = outlined("使用 Google 登入");
        google.setId(R.id.btn_google);
        google.setOnClickListener(v -> GoogleSignIn.start(this, this::loginWithGoogle));
        content.addView(google, matchWrapHeight(12, 48));

        TextView toRegister = text("還沒有帳號？建立帳號", 14, true, R.color.forest);
        toRegister.setGravity(Gravity.CENTER);
        toRegister.setMinHeight(Ui.dp(this, 44));
        toRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
        content.addView(toRegister, matchWrap(8));

        // 示範帳號說明 / Demo account box
        LinearLayout demo = new LinearLayout(this);
        demo.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable box = new android.graphics.drawable.GradientDrawable();
        box.setCornerRadius(Ui.dp(this, 12));
        box.setStroke(Ui.dp(this, 1), Ui.color(this, R.color.moss), Ui.dp(this, 5), Ui.dp(this, 4));
        demo.setBackground(box);
        int p = Ui.dp(this, 12);
        demo.setPadding(p, p, p, p);
        TextView info = text("示範帳號：" + DEMO_EMAIL + "／" + DEMO_PASSWORD
                + "\n後端啟動時會自動建立。連不到後端時，用示範帳號會進入離線示範模式。", 12, false, R.color.text_secondary);
        info.setLineSpacing(Ui.dp(this, 3), 1f);
        demo.addView(info);
        MaterialButton fill = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        fill.setId(R.id.btn_fill_demo);
        fill.setText("填入示範帳號");
        fill.setTextColor(Ui.color(this, R.color.forest));
        fill.setStrokeColorResource(R.color.moss);
        fill.setCornerRadius(Ui.dp(this, 17));
        fill.setOnClickListener(v -> {
            setText(email, DEMO_EMAIL);
            setText(password, DEMO_PASSWORD);
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
        flp.topMargin = Ui.dp(this, 6);
        demo.addView(fill, flp);
        content.addView(demo, matchWrap(8));

        submitButton = addBottomPrimary("登入", 1f);
        submitButton.setId(R.id.btn_submit);
        submitButton.setOnClickListener(v -> submit());
    }

    private void submit() {
        String account = Fields.text(email).trim();
        String pw = Fields.text(password);
        if (account.isEmpty() || pw.isEmpty()) {
            showError("請輸入 Email（或 @使用者名稱）和密碼。");
            return;
        }
        busy(submitButton, true, "登入中…");
        Map<String, Object> body = new HashMap<>();
        body.put("account", account);
        body.put("password", pw);
        Api.call(api.login(AuthFlow.withDevice(body)), this, this::onLoginResult, e -> {
            busy(submitButton, false, "登入");
            if (e.isNetwork() && DEMO_EMAIL.equalsIgnoreCase(account) && DEMO_PASSWORD.equals(pw)) {
                // 連不到後端：示範帳號進入離線示範模式 / Backend down: the demo account enters offline demo mode
                Session.startOfflineDemo();
                Toast.makeText(this, "連不到後端，進入離線示範模式", Toast.LENGTH_LONG).show();
                showWelcomeBack("山林小徑");
            } else if (e.is("EMAIL_NOT_VERIFIED")) {
                showError(e.message);
                Intent intent = new Intent(this, RegisterActivity.class)
                        .putExtra(RegisterActivity.EXTRA_VERIFY_EMAIL, String.valueOf(e.details.get("email")));
                startActivity(intent);
            } else {
                showError(e.message);
            }
        });
    }

    private void onLoginResult(AuthModels.LoginResponse r) {
        busy(submitButton, false, "登入");
        if (r.needsTwoFactor()) {
            showTwoFactor(r);
        } else if (!r.user.onboardingCompleted || Boolean.TRUE.equals(r.newUser)) {
            AuthFlow.finishSignIn(this, r);
        } else {
            Session.signIn(r.token, r.user.id, r.user.username, r.user.displayName);
            if (Boolean.TRUE.equals(r.accountRestored)) {
                Toast.makeText(this, "歡迎回來，帳號已恢復正常", Toast.LENGTH_LONG).show();
            }
            showWelcomeBack(r.user.displayName);
        }
    }

    private void loginWithGoogle(String idToken) {
        Map<String, Object> body = new HashMap<>();
        body.put("idToken", idToken);
        Api.call(api.google(AuthFlow.withDevice(body)), this, this::onLoginResult, e -> showError(e.message));
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    // ===== 兩步驟驗證 / Two-step verification =====
    private void showTwoFactor(AuthModels.LoginResponse challenge) {
        fade();
        setPageTitle("兩步驟驗證");
        content.removeAllViews();
        bottom.removeAllViews();
        boolean sms = "SMS".equals(challenge.twoFactorMethod);
        content.addView(text("輸入驗證碼", 24, true, R.color.text_primary), matchWrap(4));
        TextView desc = text(sms
                        ? "我們傳了 6 位數驗證碼到 " + challenge.maskedPhone + "（專題展示為模擬簡訊，可在後端畫面看到）。"
                        : "打開驗證器 App（例如 Google Authenticator），輸入「運動地圖」顯示的 6 位數。",
                14, false, R.color.text_secondary);
        desc.setLineSpacing(Ui.dp(this, 3), 1f);
        content.addView(desc, matchWrap(6));

        TextInputLayout code = Fields.outlined(this, "6 位數驗證碼", InputType.TYPE_CLASS_TEXT, false);
        code.setId(R.id.field_code);
        if (code.getEditText() != null) {
            code.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(9)});
            code.getEditText().setTextSize(22);
            code.getEditText().setLetterSpacing(0.3f);
            code.getEditText().setGravity(Gravity.CENTER);
        }
        content.addView(code, matchWrap(16));
        TextView hint = text("手機不在身邊？輸入開啟兩步驟時拿到的備用碼（例如 ab3d-7k2m），每組只能用一次。", 12, false, R.color.text_secondary);
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        content.addView(hint, matchWrap(8));
        TextView err = errorBox();
        content.addView(err, matchWrap(8));
        TextView back = text("回到登入", 14, true, R.color.forest);
        back.setGravity(Gravity.CENTER);
        back.setMinHeight(Ui.dp(this, 44));
        back.setOnClickListener(v -> {
            fade();
            showLogin();
        });
        content.addView(back, matchWrap(8));

        MaterialButton verify = addBottomPrimary("驗證並登入", 1f);
        verify.setId(R.id.btn_verify);
        verify.setOnClickListener(v -> {
            String c = Fields.text(code).trim();
            if (c.length() < 6) {
                err.setText("請輸入 6 位數驗證碼或備用碼。");
                err.setVisibility(View.VISIBLE);
                return;
            }
            busy(verify, true, "驗證中…");
            Map<String, Object> body = new HashMap<>();
            body.put("challengeToken", challenge.challengeToken);
            body.put("code", c);
            Api.call(api.loginTwoFactor(AuthFlow.withDevice(body)), this, this::onLoginResult, e -> {
                busy(verify, false, "驗證並登入");
                err.setText(e.message);
                err.setVisibility(View.VISIBLE);
                if (e.is("CHALLENGE_EXPIRED")) {
                    showLogin();
                    showError(e.message);
                }
            });
        });
    }

    // ===== 登入成功 / Logged in =====
    private void showWelcomeBack(String name) {
        fade();
        content.removeAllViews();
        bottom.removeAllViews();
        String shown = name == null || name.isEmpty() ? "山友" : name;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(0, Ui.dp(this, 60), 0, 0);
        col.addView(Ui.avatar(this, shown, DemoData.avatarColor("我"), 84, 0));
        TextView hi = text("嗨，" + shown, 22, true, R.color.text_primary);
        hi.setId(R.id.text_welcome_back);
        hi.setPadding(0, Ui.dp(this, 14), 0, 0);
        col.addView(hi);
        TextView sub = text(Session.isOfflineDemo() ? "目前是離線示範模式，畫面顯示示範資料。" : "準備好繼續點亮你的地圖了嗎？",
                14, false, R.color.text_secondary);
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(sub);
        content.addView(col);
        MaterialButton enter = addBottomPrimary("進入地圖", 1f);
        enter.setId(R.id.btn_enter_map);
        enter.setOnClickListener(v -> goToMain(this));
    }

    // ===== 忘記密碼 / Forgot password =====
    private void showForgot(String prefill) {
        fade();
        setPageTitle("忘記密碼");
        content.removeAllViews();
        bottom.removeAllViews();
        content.addView(text("重設密碼", 24, true, R.color.text_primary), matchWrap(4));
        TextView desc = text("輸入註冊時的 Email，我們會寄 6 位數驗證碼給你，10 分鐘內有效。", 14, false, R.color.text_secondary);
        desc.setLineSpacing(Ui.dp(this, 3), 1f);
        content.addView(desc, matchWrap(6));
        TextInputLayout resetEmail = Fields.outlined(this, "Email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, false);
        resetEmail.setId(R.id.field_reset_email);
        if (prefill.contains("@") && !prefill.startsWith("@")) {
            setText(resetEmail, prefill);
        }
        content.addView(resetEmail, matchWrap(16));
        TextView err = errorBox();
        content.addView(err, matchWrap(8));
        TextView back = text("回到登入", 14, true, R.color.forest);
        back.setGravity(Gravity.CENTER);
        back.setMinHeight(Ui.dp(this, 44));
        back.setOnClickListener(v -> {
            fade();
            showLogin();
        });
        content.addView(back, matchWrap(8));
        MaterialButton send = addBottomPrimary("寄送驗證碼", 1f);
        send.setId(R.id.btn_send_reset);
        send.setOnClickListener(v -> {
            String address = Fields.text(resetEmail).trim();
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                err.setText("請輸入正確的 Email。");
                err.setVisibility(View.VISIBLE);
                return;
            }
            busy(send, true, "寄送中…");
            Map<String, Object> body = new HashMap<>();
            body.put("email", address);
            Api.call(api.forgotPassword(body), this, r -> showResetCode(address), e -> {
                busy(send, false, "寄送驗證碼");
                err.setText(e.message);
                err.setVisibility(View.VISIBLE);
            });
        });
    }

    /** 輸入驗證碼與新密碼（public 給測試直接打開這一步）/ Code and new password step (public for tests) */
    public void showResetCode(String address) {
        fade();
        setPageTitle("重設密碼");
        content.removeAllViews();
        bottom.removeAllViews();
        TextView sent = text("已寄出！如果 " + address + " 有註冊過，幾分鐘內會收到驗證碼。", 13, false, R.color.status_verified_text);
        sent.setId(R.id.text_reset_sent);
        sent.setBackgroundResource(R.drawable.bg_note_verified);
        int p = Ui.dp(this, 12);
        sent.setPadding(p, p, p, p);
        content.addView(sent, matchWrap(4));
        TextInputLayout code = Fields.outlined(this, "6 位數驗證碼", InputType.TYPE_CLASS_NUMBER, false);
        code.setId(R.id.field_code);
        if (code.getEditText() != null) {
            code.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        }
        content.addView(code, matchWrap(16));
        TextInputLayout newPw = Fields.outlined(this, "新密碼（至少 8 字，英文＋數字）", 0, true);
        newPw.setId(R.id.field_new_password);
        content.addView(newPw, matchWrap(12));
        TextInputLayout confirm = Fields.outlined(this, "再輸入一次新密碼", 0, true);
        confirm.setId(R.id.field_confirm);
        content.addView(confirm, matchWrap(12));
        TextView err = errorBox();
        err.setId(R.id.text_reset_error);
        content.addView(err, matchWrap(8));

        MaterialButton save = addBottomPrimary("設定新密碼", 1f);
        save.setId(R.id.btn_reset_password);
        save.setOnClickListener(v -> {
            String c = Fields.text(code).trim();
            String pw = Fields.text(newPw);
            String problem = c.length() != 6 ? "請輸入 6 位數驗證碼。"
                    : !RegisterActivity.passwordOk(pw) ? "密碼要至少 8 字，並包含英文字母和數字。"
                    : !pw.equals(Fields.text(confirm)) ? "兩次輸入的密碼不一樣。" : null;
            if (problem != null) {
                err.setText(problem);
                err.setVisibility(View.VISIBLE);
                return;
            }
            busy(save, true, "設定中…");
            Map<String, Object> body = new HashMap<>();
            body.put("email", address);
            body.put("code", c);
            body.put("newPassword", pw);
            Api.call(api.resetPassword(body), this, r -> {
                Toast.makeText(this, "密碼已更新，請用新密碼登入", Toast.LENGTH_LONG).show();
                fade();
                showLogin();
                setText(email, address);
            }, e -> {
                busy(save, false, "設定新密碼");
                err.setText(e.message);
                err.setVisibility(View.VISIBLE);
            });
        });
    }

    // ===== 共用 / Helpers =====

    private TextView errorBox() {
        TextView t = text("", 13, false, R.color.status_backfill_text);
        t.setBackgroundResource(R.drawable.bg_note_backfill);
        int p = Ui.dp(this, 12);
        t.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
        t.setVisibility(View.GONE);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        return t;
    }

    private MaterialButton outlined(String label) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setTextColor(Ui.color(this, R.color.text_primary));
        b.setStrokeColorResource(R.color.border);
        b.setCornerRadius(Ui.dp(this, 24));
        return b;
    }

    private LinearLayout.LayoutParams matchWrapHeight(int topDp, int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, heightDp));
        lp.topMargin = Ui.dp(this, topDp);
        return lp;
    }

    private static void setText(TextInputLayout layout, String s) {
        if (layout.getEditText() != null) {
            layout.getEditText().setText(s);
        }
    }

    static void busy(MaterialButton button, boolean busy, String label) {
        button.setEnabled(!busy);
        button.setText(label);
    }

    /** 進入主畫面並清掉登入流程的畫面 / Open the main screen and clear the sign-in screens */
    static void goToMain(android.app.Activity from) {
        Intent intent = new Intent(from, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
        from.finish();
    }
}

package com.sportmap.app.auth;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;

import java.util.HashMap;
import java.util.Map;

/**
 * 畫面 22 註冊＋Email 驗證（工作包 A），已接後端。
 * 表單即時檢查 Email 格式、密碼規則（至少 8 字、英文＋數字）、兩次密碼一致、同意條款；
 * 送出後後端寄 6 位數驗證碼到信箱，輸入正確就登入並進入新手設定。60 秒後可以重寄。
 *
 * Screen 22: sign-up with email verification (work package A), wired to the backend. The form checks input in
 * real time; the backend emails a 6-digit code; a correct code signs the user in and opens onboarding.
 * Codes can be resent after 60 seconds.
 */
public class RegisterActivity extends SimplePageActivity {

    /** 直接打開驗證碼步驟（登入時發現還沒驗證）/ Open straight at the code step (unverified login) */
    public static final String EXTRA_VERIFY_EMAIL = "verify_email";

    private final AuthApi api = ApiClient.create(AuthApi.class);
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextInputLayout email;
    private TextInputLayout password;
    private TextInputLayout confirm;
    private MaterialCheckBox agree;
    private TextView ruleLength;
    private TextView ruleMix;
    private TextView formError;
    private MaterialButton submit;
    private boolean tried = false;
    private boolean verifying = false;
    private int cooldown = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String verifyEmail = getIntent().getStringExtra(EXTRA_VERIFY_EMAIL);
        if (verifyEmail != null && !verifyEmail.isEmpty() && !"null".equals(verifyEmail)) {
            showVerifyStep(verifyEmail, 60);
        } else {
            showForm();
        }
    }

    // ===== 步驟 1：表單 / Step 1: form =====
    private void showForm() {
        verifying = false;
        handler.removeCallbacksAndMessages(null);
        setPageTitle("建立帳號");
        content.removeAllViews();
        bottom.removeAllViews();
        content.addView(text("用 Email 建立帳號，開始點亮你的台灣地圖。", 14, false, R.color.text_secondary), matchWrap(4));

        email = Fields.outlined(this, "Email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, false);
        email.setId(R.id.field_email);
        content.addView(email, matchWrap(14));
        password = Fields.outlined(this, "密碼", 0, true);
        password.setId(R.id.field_password);
        content.addView(password, matchWrap(12));

        ruleLength = text("", 12, false, R.color.text_secondary);
        ruleMix = text("", 12, false, R.color.text_secondary);
        content.addView(ruleLength, matchWrap(6));
        content.addView(ruleMix, matchWrap(2));

        confirm = Fields.outlined(this, "再輸入一次密碼", 0, true);
        confirm.setId(R.id.field_confirm);
        content.addView(confirm, matchWrap(12));

        agree = new MaterialCheckBox(this);
        agree.setId(R.id.check_agree);
        agree.setText("我同意服務條款與隱私權政策");
        agree.setTextColor(Ui.color(this, R.color.text_primary));
        agree.setButtonTintList(getColorStateList(R.color.checkbox_tint));
        content.addView(agree, matchWrap(8));

        TextView legal = text("查看服務條款與隱私權政策", 13, true, R.color.forest);
        legal.setMinHeight(Ui.dp(this, 40));
        legal.setGravity(Gravity.CENTER_VERTICAL);
        legal.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW,
                android.net.Uri.parse(ApiClient.fileUrl("/legal/terms.html")))));
        content.addView(legal, matchWrap(0));

        formError = text("", 13, false, R.color.status_backfill_text);
        formError.setId(R.id.text_register_error);
        formError.setBackgroundResource(R.drawable.bg_note_backfill);
        int p = Ui.dp(this, 12);
        formError.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
        formError.setVisibility(View.GONE);
        content.addView(formError, matchWrap(8));

        submit = addBottomPrimary("建立帳號", 1f);
        submit.setId(R.id.btn_submit);
        submit.setOnClickListener(v -> {
            if (valid()) {
                register();
            } else {
                tried = true;
                validate();
            }
        });

        TextView toLogin = text("已經有帳號？登入", 14, true, R.color.forest);
        toLogin.setGravity(Gravity.CENTER);
        toLogin.setMinHeight(Ui.dp(this, 44));
        toLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
        content.addView(toLogin, matchWrap(8));

        MaterialButton demo = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        demo.setId(R.id.btn_fill_demo);
        demo.setText("填入示範資料");
        demo.setTextColor(Ui.color(this, R.color.forest));
        demo.setStrokeColorResource(R.color.moss);
        demo.setCornerRadius(Ui.dp(this, 18));
        demo.setOnClickListener(v -> {
            // 示範帳號已經存在，改用新的 Email 才能真的註冊 / The demo account exists; use a new address to really register
            setText(email, "newbie" + (System.currentTimeMillis() % 10000) + "@example.com");
            setText(password, "hiking2026");
            setText(confirm, "hiking2026");
            agree.setChecked(true);
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
        dlp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(demo, dlp);

        Runnable recheck = () -> {
            formError.setVisibility(View.GONE);
            validate();
        };
        Fields.onChange(email, recheck);
        Fields.onChange(password, recheck);
        Fields.onChange(confirm, recheck);
        agree.setOnCheckedChangeListener((b, c) -> validate());
        validate();
    }

    private static void setText(TextInputLayout layout, String s) {
        if (layout.getEditText() != null) {
            layout.getEditText().setText(s);
        }
    }

    private boolean emailOk() {
        return Patterns.EMAIL_ADDRESS.matcher(Fields.text(email).trim()).matches();
    }

    private boolean lengthOk() {
        return Fields.text(password).length() >= 8;
    }

    private boolean mixOk() {
        String p = Fields.text(password);
        return p.matches(".*[A-Za-z].*") && p.matches(".*[0-9].*");
    }

    private boolean matchOk() {
        return !Fields.text(confirm).isEmpty() && Fields.text(confirm).equals(Fields.text(password));
    }

    private boolean valid() {
        return emailOk() && lengthOk() && mixOk() && matchOk() && agree.isChecked();
    }

    /** 和後端相同的密碼規則 / Same password rule as the backend */
    static boolean passwordOk(String p) {
        return p != null && p.length() >= 8 && p.length() <= 64 && p.matches(".*[A-Za-z].*") && p.matches(".*[0-9].*");
    }

    // 即時更新規則清單、錯誤訊息與按鈕顏色 / Live update of rules, errors and button color
    private void validate() {
        rule(ruleLength, lengthOk(), "至少 8 個字元");
        rule(ruleMix, mixOk(), "同時包含英文字母和數字");
        email.setError(tried && !emailOk() ? "Email 格式不正確" : null);
        confirm.setError(tried && !matchOk() ? "兩次輸入的密碼不一樣" : null);
        agree.setButtonTintList(tried && !agree.isChecked()
                ? ColorStateList.valueOf(Ui.color(this, R.color.status_backfill_dot)) : getColorStateList(R.color.checkbox_tint));
        submit.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, valid() ? R.color.forest_dark : R.color.moss)));
    }

    private void rule(TextView t, boolean ok, String label) {
        t.setText((ok ? "✓ " : "－ ") + label);
        t.setTextColor(Ui.color(this, ok ? R.color.status_verified_text : R.color.text_secondary));
    }

    private void register() {
        String address = Fields.text(email).trim();
        submit.setEnabled(false);
        submit.setText("建立中…");
        Map<String, Object> body = new HashMap<>();
        body.put("email", address);
        body.put("password", Fields.text(password));
        // 暱稱先用 Email 開頭，新手設定第 1 步再改 / Temporary name from the email; set properly in onboarding step 1
        String local = address.substring(0, address.indexOf('@'));
        body.put("displayName", local.length() > 30 ? local.substring(0, 30) : local);
        Api.call(api.register(body), this, r -> showVerifyStep(r.email, r.resendAfterSeconds), e -> {
            submit.setEnabled(true);
            submit.setText("建立帳號");
            if (e.is("EMAIL_TAKEN")) {
                email.setError(e.message);
            } else {
                formError.setText(e.message);
                formError.setVisibility(View.VISIBLE);
            }
        });
    }

    // ===== 步驟 2：驗證碼 / Step 2: verification code =====

    /** 顯示驗證碼步驟（public 給測試直接打開）/ Show the code step (public so tests can open it) */
    public void showVerifyStep(String address, long resendAfterSeconds) {
        verifying = true;
        TransitionManager.beginDelayedTransition(findViewById(R.id.page_root), new Fade().setDuration(180));
        setPageTitle("Email 驗證");
        content.removeAllViews();
        bottom.removeAllViews();

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_mail);
        icon.setBackgroundResource(R.drawable.bg_circle);
        Ui.tint(icon, R.color.forest_dark);
        int p = Ui.dp(this, 16);
        icon.setPadding(p, p, p, p);
        content.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        content.addView(text("到信箱收驗證碼", 22, true, R.color.text_primary), matchWrap(14));
        TextView sent = text("我們寄了 6 位數驗證碼到 " + address + "，10 分鐘內有效。", 14, false, R.color.text_secondary);
        sent.setLineSpacing(Ui.dp(this, 3), 1f);
        content.addView(sent, matchWrap(6));

        TextInputLayout code = Fields.outlined(this, "驗證碼", InputType.TYPE_CLASS_NUMBER, false);
        code.setId(R.id.field_code);
        if (code.getEditText() != null) {
            code.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
            code.getEditText().setTextSize(24);
            code.getEditText().setLetterSpacing(0.4f);
            code.getEditText().setGravity(Gravity.CENTER);
        }
        content.addView(code, matchWrap(16));

        TextView err = text("", 13, false, R.color.status_backfill_text);
        err.setId(R.id.text_register_error);
        err.setVisibility(View.GONE);
        content.addView(err, matchWrap(8));

        TextView resend = text("", 13, true, R.color.forest);
        resend.setId(R.id.btn_resend_code);
        resend.setGravity(Gravity.CENTER);
        resend.setMinHeight(Ui.dp(this, 44));
        content.addView(resend, matchWrap(8));
        startCooldown(resend, (int) Math.max(1, resendAfterSeconds));
        resend.setOnClickListener(v -> {
            if (cooldown > 0) {
                return;
            }
            Map<String, Object> body = new HashMap<>();
            body.put("email", address);
            body.put("purpose", "REGISTER");
            Api.call(api.resendCode(body), this, r -> startCooldown(resend, 60), e -> {
                err.setText(e.message);
                err.setVisibility(View.VISIBLE);
                startCooldown(resend, (int) e.detailNumber("retryAfterSeconds", 0));
            });
        });

        TextView edit = text("修改 Email", 14, true, R.color.forest);
        edit.setGravity(Gravity.CENTER);
        edit.setMinHeight(Ui.dp(this, 44));
        edit.setOnClickListener(v -> showForm());
        content.addView(edit, matchWrap(4));

        MaterialButton next = addBottomPrimary("輸入 6 位數字後繼續", 1f);
        next.setId(R.id.btn_verify);
        next.setEnabled(false);
        Fields.onChange(code, () -> {
            boolean ok = Fields.text(code).length() == 6;
            next.setEnabled(ok);
            next.setText(ok ? "驗證並繼續" : "輸入 6 位數字後繼續");
            err.setVisibility(View.GONE);
        });
        next.setOnClickListener(v -> {
            next.setEnabled(false);
            next.setText("驗證中…");
            Map<String, Object> body = new HashMap<>();
            body.put("email", address);
            body.put("code", Fields.text(code));
            Api.call(api.verify(AuthFlow.withDevice(body)), this, r -> AuthFlow.finishSignIn(this, r), e -> {
                next.setEnabled(true);
                next.setText("驗證並繼續");
                err.setText(e.message);
                err.setVisibility(View.VISIBLE);
            });
        });
    }

    // 重寄倒數 / Resend countdown
    private void startCooldown(TextView resend, int seconds) {
        handler.removeCallbacksAndMessages(null);
        cooldown = seconds;
        tick(resend);
    }

    private void tick(TextView resend) {
        if (cooldown > 0) {
            resend.setText("沒收到？請檢查垃圾郵件，或 " + cooldown + " 秒後重新寄送");
            resend.setTextColor(Ui.color(this, R.color.text_secondary));
            cooldown--;
            handler.postDelayed(() -> tick(resend), 1000);
        } else {
            resend.setText("重新寄送驗證碼");
            resend.setTextColor(Ui.color(this, R.color.forest));
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** 測試用 / For tests */
    public boolean isVerifying() {
        return verifying;
    }
}

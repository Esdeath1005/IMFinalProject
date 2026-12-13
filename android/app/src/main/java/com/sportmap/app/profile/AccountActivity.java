package com.sportmap.app.profile;

import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.auth.GoogleSignIn;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.LinkedAccount;
import com.sportmap.app.profile.ProfileModels.PendingCode;
import com.sportmap.app.profile.ProfileModels.SecurityOverview;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設定 → 帳號與登入（工作包 A）：
 * - Email、手機號碼：修改時先確認密碼，再輸入寄到新信箱／新手機的驗證碼（簡訊為模擬）
 * - 修改密碼（Google 註冊的帳號可以在這裡第一次設定密碼），預設登出其他裝置
 * - 已連結的登入方式：Google（真的串接）、Apple、Facebook（模擬）
 *
 * Settings → account and login (work package A): email and phone changes re-verified by code (SMS simulated),
 * password change (or first password for Google accounts), and linked sign-ins (Google real, Apple/Facebook simulated).
 */
public class AccountActivity extends SimplePageActivity {

    private static final String[][] PROVIDERS = {{"GOOGLE", "Google"}, {"APPLE", "Apple"}, {"FACEBOOK", "Facebook"}};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);

    private TextView emailValue;
    private TextView phoneValue;
    private TextView passwordValue;
    private LinearLayout linkedCard;
    private SecurityOverview overview;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("帳號與登入");

        addSection(content, "登入資訊").setPadding(0, Ui.dp(this, 4), 0, 0);
        LinearLayout card = Rows.card(this);
        emailValue = Pages.navRow(card, R.drawable.ic_mail, "Email", "trail@example.com", v -> changeEmail());
        phoneValue = Pages.navRow(card, R.drawable.ic_bell, "手機號碼", "未設定", v -> changePhone());
        passwordValue = Pages.navRow(card, R.drawable.ic_shield, "密碼", "修改", v -> changePassword());
        content.addView(card);
        content.addView(Pages.note(this, "修改 Email、手機、密碼前，會請你再輸入一次密碼。新 Email／手機要輸入驗證碼才會生效。"));

        addSection(content, "已連結的登入方式");
        linkedCard = Rows.card(this);
        linkedCard.setId(R.id.card_linked_accounts);
        content.addView(linkedCard);
        content.addView(Pages.note(this, "Apple、Facebook 為專題展示用的模擬連結，不會真的連到對方平台。"));
        renderLinked(null);
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            return;
        }
        Api.call(api.security(), this, s -> {
            overview = s;
            emailValue.setText(s.email + (s.emailVerified ? "" : "（未驗證）"));
            phoneValue.setText(s.phone == null ? "未設定" : s.phone + (s.phoneVerified ? "" : "（未驗證）"));
            passwordValue.setText(s.hasPassword ? "修改" : "尚未設定");
        }, Api.toast(this));
        Api.call(api.linkedAccounts(), this, this::renderLinked, Api.toast(this));
    }

    // ===== Email =====
    private void changeEmail() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Pages.prompt(this, "修改 Email", "我們會寄驗證碼到新的 Email，輸入後才會換成新 Email。", "新的 Email",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, null, "下一步", email -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("newEmail", email);
                    Reauth.call(this, t -> api.changeEmail(t, body), pending -> askCode("輸入 Email 驗證碼", pending, code -> {
                        Map<String, Object> c = new HashMap<>();
                        c.put("code", code);
                        Api.call(api.confirmEmail(c), this, r -> {
                            Toast.makeText(this, "Email 已更新，舊信箱也會收到通知", Toast.LENGTH_LONG).show();
                            load();
                        }, Api.toast(this));
                    }));
                });
    }

    // ===== 手機 / Phone =====
    private void changePhone() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        boolean hasPhone = overview != null && overview.phone != null;
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("手機號碼")
                .setItems(hasPhone ? new String[]{"更換手機號碼", "移除手機號碼"} : new String[]{"新增手機號碼"}, (d, which) -> {
                    if (which == 0) {
                        enterPhone();
                    } else {
                        Pages.confirm(this, "移除手機號碼", "移除後就不能用簡訊收驗證碼。", "移除", () ->
                                Reauth.call(this, api::removePhone, r -> {
                                    Pages.saved(this);
                                    load();
                                }));
                    }
                });
        dialog.show();
    }

    private void enterPhone() {
        Pages.prompt(this, "手機號碼", "輸入台灣手機號碼，我們會傳驗證碼給你（專題展示為模擬簡訊，驗證碼印在後端畫面）。",
                "例如 0912345678", InputType.TYPE_CLASS_PHONE, null, "下一步", phone -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("phone", phone);
                    Reauth.call(this, t -> api.changePhone(t, body), pending -> askCode("輸入簡訊驗證碼", pending, code -> {
                        Map<String, Object> c = new HashMap<>();
                        c.put("code", code);
                        Api.call(api.confirmPhone(c), this, r -> {
                            Pages.saved(this);
                            load();
                        }, Api.toast(this));
                    }));
                });
    }

    private void askCode(String title, PendingCode pending, Pages.OnText onCode) {
        String msg = "驗證碼已傳到 " + pending.sentTo + "，10 分鐘內有效。" + (pending.simulated ? "\n（模擬簡訊：請看後端畫面或 /api/demo/outbox）" : "");
        Pages.prompt(this, title, msg, "6 位數驗證碼", InputType.TYPE_CLASS_NUMBER, null, "確認", onCode);
    }

    // ===== 密碼 / Password =====
    private void changePassword() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        TextInputLayout first = passwordField("新密碼（至少 8 字，英文＋數字）");
        TextInputLayout second = passwordField("再輸入一次新密碼");
        box.addView(first);
        box.addView(second, matchWrap(10));
        MaterialCheckBox logoutOthers = new MaterialCheckBox(this);
        logoutOthers.setText("同時登出其他裝置（建議）");
        logoutOthers.setChecked(true);
        box.addView(logoutOthers, matchWrap(6));
        new MaterialAlertDialogBuilder(this)
                .setTitle(overview != null && !overview.hasPassword ? "設定密碼" : "修改密碼")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("下一步", (d, w) -> {
                    String pw = textOf(first);
                    if (pw.length() < 8 || !pw.matches(".*[A-Za-z].*") || !pw.matches(".*\\d.*")) {
                        Toast.makeText(this, "密碼要至少 8 字，並包含英文字母和數字", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!pw.equals(textOf(second))) {
                        Toast.makeText(this, "兩次輸入的密碼不一樣", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, Object> body = new HashMap<>();
                    body.put("newPassword", pw);
                    body.put("logoutOtherDevices", logoutOthers.isChecked());
                    Reauth.call(this, t -> api.changePassword(t, body), r -> {
                        Object n = r.get("loggedOutDevices");
                        int count = n instanceof Number ? ((Number) n).intValue() : 0;
                        Toast.makeText(this, "密碼已更新" + (count > 0 ? "，已登出其他 " + count + " 台裝置" : ""), Toast.LENGTH_LONG).show();
                        Reauth.clear();
                        load();
                    });
                })
                .show();
    }

    private TextInputLayout passwordField(String hint) {
        TextInputLayout layout = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setSingleLine(true);
        layout.addView(edit);
        return layout;
    }

    private static String textOf(TextInputLayout layout) {
        CharSequence s = layout.getEditText() == null ? null : layout.getEditText().getText();
        return s == null ? "" : s.toString();
    }

    // ===== 第三方登入 / Linked sign-ins =====
    private void renderLinked(@Nullable List<LinkedAccount> list) {
        linkedCard.removeAllViews();
        for (String[] provider : PROVIDERS) {
            LinkedAccount a = null;
            if (list != null) {
                for (LinkedAccount x : list) {
                    if (provider[0].equals(x.provider)) {
                        a = x;
                    }
                }
            }
            boolean linked = a != null && a.linked;
            String value = linked ? (a.email == null ? "已連結" : a.email) : "連結";
            TextView status = Pages.navRow(linkedCard, 0, provider[1] + (provider[0].equals("GOOGLE") ? "" : "（模擬）"), value,
                    v -> toggleLink(provider[0], provider[1], linked));
            status.setTextColor(Ui.color(this, linked ? R.color.text_secondary : R.color.forest));
        }
    }

    private void toggleLink(String provider, String label, boolean linked) {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        if (linked) {
            Pages.confirm(this, "解除 " + label + " 連結", "解除後就不能用 " + label + " 登入這個帳號。", "解除", () ->
                    Reauth.call(this, t -> api.unlink(t, provider.toLowerCase()), list -> {
                        renderLinked(list);
                        Pages.saved(this);
                    }));
        } else if (provider.equals("GOOGLE")) {
            GoogleSignIn.start(this, idToken -> {
                Map<String, Object> body = new HashMap<>();
                body.put("idToken", idToken);
                Api.call(api.linkGoogle(body), this, list -> {
                    renderLinked(list);
                    Pages.saved(this);
                }, Api.toast(this));
            });
        } else {
            Api.call(api.linkSimulated(provider.toLowerCase(), new HashMap<>()), this, list -> {
                renderLinked(list);
                Pages.saved(this);
            }, Api.toast(this));
        }
    }
}

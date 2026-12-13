package com.sportmap.app.profile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.sportmap.app.R;
import com.sportmap.app.auth.WelcomeActivity;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.DeviceSession;
import com.sportmap.app.profile.ProfileModels.LoginRecord;
import com.sportmap.app.profile.ProfileModels.RecoveryCodes;
import com.sportmap.app.profile.ProfileModels.SecurityOverview;
import com.sportmap.app.profile.ProfileModels.TotpSetup;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設定 → 安全性（工作包 A）：
 * - 兩步驟驗證：驗證器 App（掃 QR Code，真的能用 Google Authenticator）或簡訊（模擬），開啟後給 10 組備用碼
 * - 登入裝置：目前登入的手機，可以遠端登出
 * - 登入紀錄（成功、失敗、新裝置）與異常登入通知說明
 * - 登出所有裝置
 *
 * Settings → security (work package A): two-step verification (authenticator app via QR code, or simulated SMS)
 * with recovery codes, signed-in devices with remote logout, login history and "sign out everywhere".
 */
public class SecurityActivity extends SimplePageActivity {

    private final ProfileApi api = ApiClient.create(ProfileApi.class);

    private LinearLayout twoFactorCard;
    private LinearLayout devicesCard;
    private LinearLayout historyCard;
    private SecurityOverview overview;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("安全性");

        addSection(content, "兩步驟驗證").setPadding(0, Ui.dp(this, 4), 0, 0);
        twoFactorCard = Rows.card(this);
        twoFactorCard.setId(R.id.card_two_factor);
        content.addView(twoFactorCard);
        content.addView(Pages.note(this, "開啟後，登入時除了密碼，還要輸入手機上的 6 位數驗證碼，帳號被盜的機會大幅降低。"));

        addSection(content, "登入中的裝置");
        devicesCard = Rows.card(this);
        devicesCard.setId(R.id.card_devices);
        content.addView(devicesCard);
        LinearLayout logoutAll = Rows.card(this);
        Pages.actionRow(logoutAll, "登出所有裝置（包括這台）", R.color.status_backfill_text, v -> confirmLogoutAll());
        content.addView(logoutAll);

        addSection(content, "登入紀錄");
        content.addView(Pages.note(this, "從新裝置登入、或密碼連續輸錯被鎖定時，會寄 Email 並在通知中心提醒你（帳號安全通知無法關閉）。"));
        historyCard = Rows.card(this);
        historyCard.setId(R.id.card_login_history);
        content.addView(historyCard);

        renderTwoFactor();
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            Pages.actionRow(devicesCard, "目前裝置（示範）", R.color.text_secondary, v -> { });
            Pages.actionRow(historyCard, "登入後才看得到登入紀錄", R.color.text_secondary, v -> { });
            return;
        }
        Api.call(api.security(), this, s -> {
            overview = s;
            renderTwoFactor();
        }, Api.toast(this));
        Api.call(api.sessions(), this, this::renderDevices, Api.toast(this));
        Api.call(api.loginHistory(20), this, this::renderHistory, Api.toast(this));
    }

    // ===== 兩步驟驗證 / Two-step verification =====
    private void renderTwoFactor() {
        twoFactorCard.removeAllViews();
        String method = overview == null ? "NONE" : overview.twoFactorMethod;
        if ("NONE".equals(method)) {
            Pages.navRow(twoFactorCard, R.drawable.ic_shield, "驗證器 App", "開啟", v -> startTotp());
            Pages.navRow(twoFactorCard, R.drawable.ic_mail, "簡訊驗證碼（模擬）", "開啟", v -> startSms());
        } else {
            String label = "TOTP".equals(method) ? "已開啟：驗證器 App" : "已開啟：簡訊驗證碼";
            TextView status = Pages.navRow(twoFactorCard, R.drawable.ic_check, label, "", v -> { });
            status.setTextColor(Ui.color(this, R.color.forest));
            Pages.navRow(twoFactorCard, 0, "備用碼", "剩 " + overview.recoveryCodesLeft + " 組，重新產生", v ->
                    Reauth.call(this, api::newRecoveryCodes, this::showRecoveryCodes));
            Pages.actionRow(twoFactorCard, "關閉兩步驟驗證", R.color.status_backfill_text, v ->
                    Pages.confirm(this, "關閉兩步驟驗證", "關閉後只要密碼就能登入，安全性會降低。", "關閉", () ->
                            Reauth.call(this, api::disableTwoFactor, r -> {
                                Pages.saved(this);
                                load();
                            })));
        }
    }

    private void startTotp() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Reauth.call(this, api::totpSetup, this::showTotpSetup);
    }

    // 顯示 QR Code、密鑰，並輸入 App 顯示的 6 位數 / Show the QR code and secret, then ask for the app's code
    private void showTotpSetup(TotpSetup setup) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 4), p, 0);
        box.addView(Pages.label(this, "1. 用 Google Authenticator 等 App 掃描 QR Code", 13, R.color.text_primary));
        ImageView qr = new ImageView(this);
        Bitmap bitmap = qrBitmap(setup.otpauthUri, Ui.dp(this, 200));
        if (bitmap != null) {
            qr.setImageBitmap(bitmap);
        }
        qr.setContentDescription("兩步驟驗證 QR Code");
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(Ui.dp(this, 200), Ui.dp(this, 200));
        qlp.topMargin = Ui.dp(this, 8);
        box.addView(qr, qlp);
        TextView secret = Pages.label(this, "或手動輸入密鑰：\n" + spaced(setup.secret), 12, R.color.text_secondary);
        secret.setGravity(Gravity.CENTER_HORIZONTAL);
        secret.setTextIsSelectable(true);
        secret.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(secret);
        TextView open = Pages.label(this, "驗證器 App 裝在這支手機？點這裡直接加入", 13, R.color.forest);
        open.setMinHeight(Ui.dp(this, 44));
        open.setGravity(Gravity.CENTER);
        open.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(setup.otpauthUri)));
            } catch (RuntimeException e) {
                Toast.makeText(this, "找不到驗證器 App，請先安裝 Google Authenticator", Toast.LENGTH_LONG).show();
            }
        });
        box.addView(open);
        box.addView(Pages.label(this, "2. 輸入 App 顯示的 6 位數", 13, R.color.text_primary));
        TextInputLayout codeField = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        codeField.setHint("6 位數驗證碼");
        TextInputEditText edit = new TextInputEditText(codeField.getContext());
        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        edit.setSingleLine(true);
        codeField.addView(edit);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 6);
        box.addView(codeField, clp);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(box);
        new MaterialAlertDialogBuilder(this)
                .setTitle("開啟驗證器 App")
                .setView(scroll)
                .setNegativeButton("取消", null)
                .setPositiveButton("開啟", (d, w) -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("code", edit.getText() == null ? "" : edit.getText().toString().trim());
                    Api.call(api.totpEnable(body), this, codes -> {
                        showRecoveryCodes(codes);
                        load();
                    }, Api.toast(this));
                })
                .show();
    }

    private void startSms() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        if (overview != null && (overview.phone == null || !overview.phoneVerified)) {
            Pages.confirm(this, "先驗證手機", "要先在「帳號與登入」新增並驗證手機號碼。", "前往", () ->
                    startActivity(new Intent(this, AccountActivity.class)));
            return;
        }
        Reauth.call(this, api::smsSetup, pending ->
                Pages.prompt(this, "輸入簡訊驗證碼", "驗證碼已傳到 " + pending.sentTo + "（模擬簡訊：請看後端畫面或 /api/demo/outbox）。",
                        "6 位數驗證碼", InputType.TYPE_CLASS_NUMBER, null, "開啟", code -> {
                            Map<String, Object> body = new HashMap<>();
                            body.put("code", code);
                            Api.call(api.smsEnable(body), this, codes -> {
                                showRecoveryCodes(codes);
                                load();
                            }, Api.toast(this));
                        }));
    }

    // 備用碼只顯示這一次 / Recovery codes are shown only once
    private void showRecoveryCodes(RecoveryCodes codes) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < codes.recoveryCodes.size(); i++) {
            sb.append(i % 2 == 0 ? "" : "    ").append(codes.recoveryCodes.get(i)).append(i % 2 == 1 ? "\n" : "");
        }
        String all = String.join("\n", codes.recoveryCodes);
        new MaterialAlertDialogBuilder(this)
                .setTitle("備用碼（只會顯示這一次）")
                .setMessage("手機不見時，可以用備用碼登入，每組只能用一次。請抄下來或存在安全的地方。\n\n" + sb)
                .setNeutralButton("複製", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("運動地圖備用碼", all));
                    Toast.makeText(this, "已複製", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("我已經存好了", null)
                .setCancelable(false)
                .show();
    }

    private static String spaced(String secret) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < secret.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(secret.charAt(i));
        }
        return sb.toString();
    }

    /** 文字轉 QR Code 圖片 / Turn text into a QR code bitmap */
    public static Bitmap qrBitmap(String text, int size) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size);
            int[] pixels = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    pixels[y * size + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
        } catch (WriterException | IllegalArgumentException e) {
            return null;
        }
    }

    // ===== 裝置 / Devices =====
    private void renderDevices(List<DeviceSession> list) {
        devicesCard.removeAllViews();
        for (DeviceSession s : list) {
            String sub = (s.current ? "這台裝置" : "最後使用：" + Pages.ago(s.lastActiveAt)) + " · " + s.platform + " · IP " + s.ip;
            Pages.navRowTwoLine(devicesCard, R.drawable.ic_nav_profile, s.deviceName, sub, v -> {
                if (s.current) {
                    Toast.makeText(this, "這是你正在用的裝置，要登出請到「我的」按登出", Toast.LENGTH_SHORT).show();
                    return;
                }
                Pages.confirm(this, "登出「" + s.deviceName + "」", "這台裝置會立刻被登出，要重新輸入密碼才能再登入。", "登出", () ->
                        Api.call(api.revokeSession(s.id), this, r -> {
                            Toast.makeText(this, "已登出該裝置", Toast.LENGTH_SHORT).show();
                            load();
                        }, Api.toast(this)));
            });
        }
    }

    private void confirmLogoutAll() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Pages.confirm(this, "登出所有裝置", "所有手機（包括這台）都會被登出，要重新登入。懷疑帳號被盜時，建議同時修改密碼。", "全部登出", () ->
                Api.call(api.logoutAll(true), this, r -> {
                    Session.clear();
                    Reauth.clear();
                    Intent intent = new Intent(this, WelcomeActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                }, Api.toast(this)));
    }

    // ===== 登入紀錄 / Login history =====
    private void renderHistory(List<LoginRecord> list) {
        historyCard.removeAllViews();
        if (list.isEmpty()) {
            Pages.actionRow(historyCard, "還沒有登入紀錄", R.color.text_secondary, v -> { });
            return;
        }
        for (LoginRecord r : list) {
            String title = (r.success ? "登入成功" : "登入失敗：" + failure(r.failureReason)) + (r.newDevice ? "（新裝置）" : "");
            String sub = Pages.dateTime(r.at) + " · " + r.deviceName + " · " + method(r.method) + " · IP " + r.ip;
            if (historyCard.getChildCount() > 0) {
                Rows.addDivider(historyCard);
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.addView(Pages.label(this, title, 14, r.success ? R.color.text_primary : R.color.status_backfill_text));
            row.addView(Pages.label(this, sub, 12, R.color.text_secondary));
            historyCard.addView(row);
        }
    }

    private static String failure(String reason) {
        if ("WRONG_PASSWORD".equals(reason)) {
            return "密碼錯誤";
        }
        if ("WRONG_2FA_CODE".equals(reason)) {
            return "驗證碼錯誤";
        }
        return reason == null ? "" : reason;
    }

    private static String method(String m) {
        if (m == null) {
            return "";
        }
        switch (m) {
            case "PASSWORD": return "密碼";
            case "GOOGLE": return "Google";
            case "TOTP": return "驗證器";
            case "SMS": return "簡訊";
            case "RECOVERY_CODE": return "備用碼";
            case "EMAIL_CODE": return "註冊驗證";
            default: return m;
        }
    }
}

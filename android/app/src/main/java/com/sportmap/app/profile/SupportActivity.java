package com.sportmap.app.profile;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設定 → 支援與法律（工作包 B）：幫助中心、回報問題、意見回饋、服務條款、隱私權政策、開源授權、App 版本號。
 * 條款與幫助中心是後端的網頁（/legal/*.html），用瀏覽器打開。
 *
 * Settings → support and legal (work package B): help center, bug report, feedback, terms, privacy policy,
 * open-source licenses and the app version. Legal pages are served by the backend and open in the browser.
 */
public class SupportActivity extends SimplePageActivity {

    // App 用到的開源套件 / Open-source libraries used by the app
    private static final String[][] APP_LICENSES = {
            {"AndroidX、Material Components", "Apache-2.0"}, {"Retrofit、OkHttp、Gson", "Apache-2.0"},
            {"Glide", "BSD、MIT、Apache-2.0"}, {"Google Play services Location", "Android SDK License"},
            {"ZXing（QR Code）", "Apache-2.0"}, {"AndroidX Credentials、Google Identity", "Apache-2.0"}};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private TextView backendVersion;
    private List<?> backendLicenses;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("支援與法律");

        addSection(content, "支援").setPadding(0, Ui.dp(this, 4), 0, 0);
        LinearLayout help = Rows.card(this);
        Pages.navRow(help, R.drawable.ic_flag, "幫助中心", "", v -> open("/legal/help.html"));
        Pages.navRow(help, R.drawable.ic_warn, "回報問題", "", v -> feedback(0));
        Pages.navRow(help, R.drawable.ic_heart, "意見回饋", "", v -> feedback(1));
        content.addView(help);

        addSection(content, "法律");
        LinearLayout legal = Rows.card(this);
        Pages.navRow(legal, 0, "服務條款", "", v -> open("/legal/terms.html"));
        Pages.navRow(legal, 0, "隱私權政策", "", v -> open("/legal/privacy.html"));
        Pages.navRow(legal, 0, "開源授權", "", v -> showLicenses());
        content.addView(legal);

        addSection(content, "關於");
        LinearLayout about = Rows.card(this);
        TextView version = Pages.navRow(about, 0, "App 版本", appVersion(), v -> { });
        version.setId(R.id.text_app_version);
        backendVersion = Pages.navRow(about, 0, "後端版本", "—", v -> { });
        content.addView(about);

        Api.call(api.appInfo(), this, info -> {
            Object v = info.get("backendVersion");
            backendVersion.setText(v == null ? "—" : v.toString());
            Object l = info.get("openSourceLicenses");
            backendLicenses = l instanceof List ? (List<?>) l : null;
        }, e -> backendVersion.setText("連不到後端"));
    }

    /** App 的版本號（build.gradle.kts 的 versionName）/ The app's versionName */
    public String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void open(String path) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ApiClient.fileUrl(path))));
        } catch (RuntimeException e) {
            Toast.makeText(this, "找不到瀏覽器", Toast.LENGTH_SHORT).show();
        }
    }

    // 回報問題／意見回饋 / Bug report or suggestion
    private void feedback(int initial) {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        String[] categories = {"BUG", "SUGGESTION", "OTHER"};
        final int[] chosen = {initial};
        LinearLayout segment = new LinearLayout(this);
        new SegmentGroup(segment, new String[]{"回報問題", "意見回饋", "其他"}, initial, i -> chosen[0] = i);
        box.addView(segment);
        TextInputLayout message = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        message.setHint("發生什麼事？可以寫下操作步驟");
        message.setCounterEnabled(true);
        message.setCounterMaxLength(1000);
        TextInputEditText edit = new TextInputEditText(message.getContext());
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setMinLines(4);
        message.addView(edit);
        box.addView(message, matchWrap(12));
        new MaterialAlertDialogBuilder(this)
                .setTitle("告訴我們")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("送出", (d, w) -> {
                    String text = edit.getText() == null ? "" : edit.getText().toString().trim();
                    if (text.isEmpty()) {
                        Toast.makeText(this, "請輸入內容", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, Object> body = new HashMap<>();
                    body.put("category", categories[chosen[0]]);
                    body.put("message", text.length() > 1000 ? text.substring(0, 1000) : text);
                    body.put("appVersion", appVersion());
                    String model = Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE;
                    body.put("deviceModel", model.length() > 60 ? model.substring(0, 60) : model);
                    Api.call(api.feedback(body), this, r -> Toast.makeText(this, "謝謝你的回饋！", Toast.LENGTH_SHORT).show(),
                            Api.toast(this));
                })
                .show();
    }

    private void showLicenses() {
        StringBuilder sb = new StringBuilder("App\n");
        for (String[] l : APP_LICENSES) {
            sb.append("・").append(l[0]).append("：").append(l[1]).append('\n');
        }
        if (backendLicenses != null) {
            sb.append("\n後端\n");
            for (Object o : backendLicenses) {
                if (o instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) o;
                    sb.append("・").append(m.get("name")).append("：").append(m.get("license")).append('\n');
                }
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("開源授權")
                .setMessage(sb.toString().trim())
                .setPositiveButton("關閉", null)
                .show();
    }
}

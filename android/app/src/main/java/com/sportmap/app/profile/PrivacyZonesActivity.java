package com.sportmap.app.profile;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.Zone;
import com.sportmap.app.profile.ProfileModels.ZoneList;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 隱私區域（工作包 B，參考 Strava）：設定住家、公司等位置，區域內的打卡不會讓別人看到精確位置。
 * 免費方案 1 個、Pro 5 個；半徑 200～1600 公尺。
 *
 * Privacy zones (work package B, like Strava): check-ins inside a zone never show their exact location to others.
 * Free plan 1 zone, Pro 5; radius 200–1600 m.
 */
public class PrivacyZonesActivity extends SimplePageActivity {

    private static final int[] RADII = {200, 500, 1000, 1600};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private LinearLayout list;
    private TextView limitNote;
    private Double lastLat;
    private Double lastLng;

    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    readLocationThenAdd();
                } else {
                    showAddDialog();
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("隱私區域");
        content.addView(Pages.notice(this, "在隱私區域內打卡，好友和其他人只會看到「在附近」，不會看到精確位置。你自己還是看得到完整足跡。", true));
        list = Rows.card(this);
        list.setId(R.id.list_privacy_zones);
        content.addView(list);
        limitNote = Pages.note(this, "");
        content.addView(limitNote);

        MaterialButton add = addBottomPrimary("新增隱私區域", 1f);
        add.setId(R.id.btn_add_zone);
        add.setOnClickListener(v -> {
            if (!Pages.requireSignIn(this)) {
                return;
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                readLocationThenAdd();
            } else {
                permission.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        });
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            ZoneList demo = new ZoneList();
            demo.limit = 1;
            Zone home = new Zone();
            home.label = "家（示範）";
            home.latitude = 25.1752;
            home.longitude = 121.4504;
            home.radiusM = 500;
            demo.zones = java.util.Collections.singletonList(home);
            render(demo);
            return;
        }
        Api.call(api.zones(), this, this::render, Api.toast(this));
    }

    private void render(ZoneList zones) {
        list.removeAllViews();
        if (zones.zones == null || zones.zones.isEmpty()) {
            Pages.actionRow(list, "還沒有隱私區域，建議先把住家加進來", R.color.text_secondary, v -> { });
        } else {
            for (Zone z : zones.zones) {
                String sub = "半徑 " + z.radiusM + " 公尺 · " + String.format(Locale.ROOT, "%.4f, %.4f", z.latitude, z.longitude);
                Pages.navRowTwoLine(list, R.drawable.ic_pin_outline, z.label, sub, v -> {
                    if (z.id == 0) {
                        return;
                    }
                    Pages.confirm(this, "刪除「" + z.label + "」", "刪除後，這個區域內的打卡位置會恢復顯示。", "刪除", () ->
                            Api.call(api.deleteZone(z.id), this, r -> {
                                render(r);
                                Pages.saved(this);
                            }, Api.toast(this)));
                });
            }
        }
        int used = zones.zones == null ? 0 : zones.zones.size();
        limitNote.setText("已設定 " + used + " / " + zones.limit + " 個。" + (zones.limit <= 1 ? "升級 Pro 可以設 5 個。" : ""));
    }

    @SuppressLint("MissingPermission")
    private void readLocationThenAdd() {
        LocationServices.getFusedLocationProviderClient(this).getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        lastLat = location.getLatitude();
                        lastLng = location.getLongitude();
                    }
                    showAddDialog();
                })
                .addOnFailureListener(this, e -> showAddDialog());
    }

    private void showAddDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        TextInputLayout label = field("名稱（例如：家、公司）", InputType.TYPE_CLASS_TEXT, "家");
        TextInputLayout lat = field("緯度", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL,
                lastLat == null ? "" : String.format(Locale.ROOT, "%.5f", lastLat));
        TextInputLayout lng = field("經度", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL,
                lastLng == null ? "" : String.format(Locale.ROOT, "%.5f", lastLng));
        box.addView(label);
        box.addView(lat, matchWrap(8));
        box.addView(lng, matchWrap(8));
        box.addView(Pages.note(this, lastLat == null ? "讀不到目前位置，請手動輸入（可從 Google 地圖長按複製）。" : "已帶入你目前的位置。"));
        box.addView(Pages.label(this, "半徑", 13, R.color.text_secondary), matchWrap(10));
        LinearLayout segment = new LinearLayout(this);
        final int[] radius = {500};
        new SegmentGroup(segment, new String[]{"200 m", "500 m", "1 km", "1.6 km"}, 1, i -> radius[0] = RADII[i]);
        box.addView(segment, matchWrap(6));

        new MaterialAlertDialogBuilder(this)
                .setTitle("新增隱私區域")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("新增", (d, w) -> {
                    Double la = number(lat);
                    Double lo = number(lng);
                    if (la == null || lo == null) {
                        Toast.makeText(this, "請輸入正確的緯度與經度", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = textOf(label);
                    Map<String, Object> body = new HashMap<>();
                    body.put("label", name.isEmpty() ? "隱私區域" : name);
                    body.put("latitude", la);
                    body.put("longitude", lo);
                    body.put("radiusM", radius[0]);
                    Api.call(api.addZone(body), this, r -> {
                        render(r);
                        Pages.saved(this);
                    }, e -> {
                        if (e.is("PLAN_LIMIT")) {
                            Pages.confirm(this, "已達上限", e.message, "看看 Pro", () ->
                                    startActivity(new Intent(this, SubscriptionActivity.class)));
                        } else {
                            Api.toast(this).run(e);
                        }
                    });
                })
                .show();
    }

    private TextInputLayout field(String hint, int inputType, String value) {
        TextInputLayout layout = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(inputType == (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL)
                ? inputType | InputType.TYPE_NUMBER_FLAG_SIGNED : inputType);
        edit.setSingleLine(true);
        edit.setText(value);
        layout.addView(edit);
        return layout;
    }

    private static String textOf(TextInputLayout layout) {
        CharSequence s = layout.getEditText() == null ? null : layout.getEditText().getText();
        return s == null ? "" : s.toString().trim();
    }

    private static Double number(TextInputLayout layout) {
        try {
            return Double.parseDouble(textOf(layout));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

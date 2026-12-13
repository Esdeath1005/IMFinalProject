package com.sportmap.app.auth;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileApi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 畫面 24 新手設定 3 步（工作包 A）：① 暱稱與頭像顏色 ② 常玩的運動 ③ 說明後請求定位權限，最後進入地圖。
 * 第 3 步會跳出 Android 系統真正的定位權限詢問。每一步都可以跳過。
 * 已登入時，按「開始點亮地圖」會把暱稱、常玩運動存到後端（PUT /api/me），並標記新手設定完成。
 *
 * Screen 24: three-step onboarding (work package A): (1) nickname and avatar color, (2) favorite sports,
 * (3) location permission with an explanation, then the map. Every step can be skipped.
 * When signed in, the final button saves the nickname and sports to the backend and marks onboarding done.
 */
public class OnboardingActivity extends BaseActivity {

    /** 預設暱稱（註冊、Google 登入後帶進來）/ Default nickname passed in after sign-up or Google sign-in */
    public static final String EXTRA_NAME = "name";

    private static final int[] COLORS = {0xFF2F5D3A, 0xFF2F6DA8, 0xFFA85F32, 0xFF6E3FA0, 0xFF5E6658};
    private static final String[] COLOR_NAMES = {"森林綠", "湖水藍", "大地褐", "山嵐紫", "岩石灰"};
    private static final int[] SPORT_ICONS = {R.drawable.ic_mountain, R.drawable.ic_wave, R.drawable.ic_run, R.drawable.ic_bike};

    private int step = 0;            // 0、1、2 = 三個步驟，3 = 完成 / 0-2 steps, 3 = done
    private int color = 0;
    private String name = "山林小徑";
    private final List<String> sports = new ArrayList<>(List.of("HIKE"));
    private String location = null;  // "yes"、"no"、"later"

    private LinearLayout content;
    private LinearLayout buttons;

    // 系統定位權限詢問 / System location permission prompt
    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> finishWith(granted ? "yes" : "no"));

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String given = getIntent().getStringExtra(EXTRA_NAME);
        if (given == null || given.isEmpty()) {
            given = Session.displayName();
        }
        if (given != null && !given.isEmpty()) {
            name = given.length() > 12 ? given.substring(0, 12) : given;
        }
        setContentView(R.layout.activity_onboarding);
        content = findViewById(R.id.step_content);
        buttons = findViewById(R.id.step_buttons);
        findViewById(R.id.btn_skip_step).setOnClickListener(v -> {
            if (step == 2) {
                finishWith("later");
            } else {
                go(step + 1);
            }
        });
        render();
    }

    private void go(int newStep) {
        step = newStep;
        TransitionManager.beginDelayedTransition(findViewById(R.id.onboarding_root), new Fade().setDuration(180));
        render();
    }

    private void finishWith(String locationResult) {
        location = locationResult;
        go(3);
    }

    private void render() {
        boolean done = step == 3;
        findViewById(R.id.group_progress).setVisibility(done ? View.GONE : View.VISIBLE);
        findViewById(R.id.text_step).setVisibility(done ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.text_step)).setText("第 " + (step + 1) + " 步，共 3 步");
        LinearLayout bars = findViewById(R.id.row_steps);
        bars.removeAllViews();
        for (int i = 0; i < 3; i++) {
            View bar = new View(this);
            bar.setBackground(Ui.rounded(Ui.color(this, i <= step ? R.color.forest_dark : R.color.border), Ui.dp(this, 2)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) {
                lp.setMarginStart(Ui.dp(this, 6));
            }
            bars.addView(bar, lp);
        }

        content.removeAllViews();
        buttons.removeAllViews();
        switch (step) {
            case 0: stepName(); break;
            case 1: stepSports(); break;
            case 2: stepLocation(); break;
            default: stepDone(); break;
        }
    }

    // ===== ① 暱稱與頭像 / Nickname and avatar =====
    private void stepName() {
        content.addView(title("你想被怎麼稱呼？"));
        FrameLayout avatarFrame = new FrameLayout(this);
        TextView avatar = avatarPreview(104);
        avatarFrame.addView(avatar, new FrameLayout.LayoutParams(Ui.dp(this, 104), Ui.dp(this, 104), Gravity.CENTER));
        content.addView(avatarFrame, match(16));

        LinearLayout swatches = new LinearLayout(this);
        swatches.setGravity(Gravity.CENTER);
        for (int i = 0; i < COLORS.length; i++) {
            final int index = i;
            View swatch = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(COLORS[i]);
            bg.setStroke(Ui.dp(this, 3), i == color ? Ui.color(this, R.color.text_primary) : Ui.color(this, R.color.background));
            swatch.setBackground(bg);
            swatch.setContentDescription(COLOR_NAMES[i] + (i == color ? "，已選" : ""));
            swatch.setOnClickListener(v -> {
                color = index;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
            lp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
            swatches.addView(swatch, lp);
        }
        content.addView(swatches, match(14));

        TextView later = text("照片頭像可以之後在「我的 → 編輯個人資料」上傳。", 12, false, R.color.text_secondary);
        later.setGravity(Gravity.CENTER_HORIZONTAL);
        content.addView(later, match(10));

        TextInputLayout nickname = Fields.outlined(this, "暱稱", InputType.TYPE_CLASS_TEXT, false);
        nickname.setId(R.id.field_nickname);
        if (nickname.getEditText() != null) {
            nickname.getEditText().setText(name);
            nickname.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        }
        nickname.setHelperText("好友和排行榜會看到這個名字，之後可以在「我的」修改。");
        Fields.onChange(nickname, () -> {
            name = Fields.text(nickname).trim();
            String initial = name.isEmpty() ? "我" : name.substring(0, 1);
            avatar.setText(initial);
        });
        content.addView(nickname, match(16));
        addNext("下一步", () -> go(1), false);
    }

    private TextView avatarPreview(int sizeDp) {
        TextView avatar = new TextView(this);
        avatar.setText(name.isEmpty() ? "我" : name.substring(0, 1));
        avatar.setGravity(Gravity.CENTER);
        avatar.setTextSize(sizeDp > 80 ? 40 : 20);
        avatar.setTypeface(Typeface.DEFAULT_BOLD);
        avatar.setTextColor(Ui.color(this, R.color.text_on_dark));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(COLORS[color]);
        avatar.setBackground(bg);
        avatar.setContentDescription("頭像預覽");
        return avatar;
    }

    // ===== ② 常玩的運動 / Favorite sports =====
    private void stepSports() {
        content.addView(title("你常玩哪些運動？"));
        TextView sub = text("可以複選，我們會先在地圖上顯示這些地點。", 14, false, R.color.text_secondary);
        content.addView(sub, match(4));
        GridLayout grid = new GridLayout(this);
        grid.setId(R.id.grid_sports);
        grid.setColumnCount(2);
        for (int i = 0; i < Sports.ORDER.length; i++) {
            final String sport = Sports.ORDER[i];
            boolean on = sports.contains(sport);
            FrameLayout card = new FrameLayout(this);
            GradientDrawable bg = Ui.rounded(Ui.color(this, on ? R.color.surface : R.color.background), Ui.dp(this, 18));
            bg.setStroke(Ui.dp(this, 2), Ui.color(this, on ? R.color.forest_dark : R.color.border));
            card.setBackground(bg);
            card.setContentDescription(Sports.label(sport) + (on ? "，已選" : "，未選"));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            ImageView icon = new ImageView(this);
            icon.setImageResource(SPORT_ICONS[i]);
            icon.setBackgroundResource(R.drawable.bg_circle);
            Ui.tintBackground(icon, Sports.color(sport));
            Ui.tint(icon, R.color.text_on_dark);
            int p = Ui.dp(this, 13);
            icon.setPadding(p, p, p, p);
            col.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
            TextView label = text(Sports.label(sport), 16, true, R.color.text_primary);
            label.setGravity(Gravity.CENTER_HORIZONTAL);
            label.setPadding(0, Ui.dp(this, 10), 0, 0);
            col.addView(label);
            card.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (on) {
                ImageView check = new ImageView(this);
                check.setImageResource(R.drawable.ic_check_small);
                check.setBackgroundResource(R.drawable.bg_circle);
                Ui.tintBackground(check, R.color.forest_dark);
                int cp = Ui.dp(this, 4);
                check.setPadding(cp, cp, cp, cp);
                FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.TOP | Gravity.END);
                clp.setMargins(0, Ui.dp(this, 10), Ui.dp(this, 10), 0);
                card.addView(check, clp);
            }
            card.setOnClickListener(v -> {
                if (sports.contains(sport)) {
                    sports.remove(sport);
                } else {
                    sports.add(sport);
                }
                render();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = Ui.dp(this, 132);
            int m = Ui.dp(this, 6);
            lp.setMargins(m, m, m, m);
            grid.addView(card, lp);
        }
        content.addView(grid, match(12));
        addBack();
        addNext("下一步", () -> go(2), true);
    }

    // ===== ③ 定位權限 / Location permission =====
    private void stepLocation() {
        content.addView(title("開啟定位，才能點亮地圖"));
        reason(R.drawable.ic_pin_outline, "GPS 打卡驗證", "確認你真的在地點 200 公尺內，排行榜才公平。");
        reason(R.drawable.ic_nav_map, "顯示附近的地點", "地圖會從你所在的位置開始，找出還沒點亮的地方。");
        reason(R.drawable.ic_shield, "安全分享", "揪團或獨自登山時，可以選擇分享位置給同伴。");
        content.addView(text("我們只在你打卡、或揪團中選擇分享時讀取位置，不會在背景追蹤你。", 12, false, R.color.text_secondary), match(12));
        addBack();
        addNext("允許定位", () -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                finishWith("yes");
            } else {
                permission.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        }, true);
    }

    private void reason(int icon, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(this, 14);
        row.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setBackgroundResource(R.drawable.bg_circle);
        Ui.tint(image, R.color.forest_dark);
        int ip = Ui.dp(this, 8);
        image.setPadding(ip, ip, ip, ip);
        row.addView(image, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(text(title, 15, true, R.color.text_primary));
        TextView d = text(desc, 13, false, R.color.text_secondary);
        d.setLineSpacing(Ui.dp(this, 2), 1f);
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(row, match(12));
    }

    // ===== 完成 / Done =====
    private void stepDone() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(0, Ui.dp(this, 80), 0, 0);
        col.addView(avatarPreview(104), new LinearLayout.LayoutParams(Ui.dp(this, 104), Ui.dp(this, 104)));
        TextView ready = text("準備好了，" + (name.isEmpty() ? "新朋友" : name) + "！", 24, true, R.color.text_primary);
        ready.setId(R.id.text_ready);
        ready.setPadding(0, Ui.dp(this, 16), 0, 0);
        col.addView(ready);
        StringBuilder chosen = new StringBuilder();
        for (String s : sports) {
            if (chosen.length() > 0) {
                chosen.append("、");
            }
            chosen.append(Sports.label(s));
        }
        TextView summary = text("已幫你在地圖上標出 " + (chosen.length() == 0 ? "所有運動" : chosen) + " 的地點。第一次打卡就能拿到「初次點亮」徽章！",
                15, false, R.color.text_secondary);
        summary.setGravity(Gravity.CENTER);
        summary.setLineSpacing(Ui.dp(this, 4), 1f);
        summary.setPadding(0, Ui.dp(this, 8), 0, 0);
        col.addView(summary);
        boolean on = "yes".equals(location);
        TextView tag = text(on ? "定位已開啟" : "定位未開啟，打卡前會再詢問一次", 13, false, R.color.text_primary);
        tag.setId(R.id.text_location_status);
        Ui.verifyTag(tag, on, tag.getText().toString());
        tag.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 12);
        col.addView(tag, tlp);
        content.addView(col);
        addNext("開始點亮地圖", this::saveAndEnter, false);
    }

    /** 已登入：把選擇存到後端再進地圖；存失敗也照樣進地圖 / Save choices when signed in, then open the map either way */
    private void saveAndEnter() {
        if (!Session.isSignedIn()) {
            LoginActivity.goToMain(this);
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        if (!name.isEmpty()) {
            changes.put("displayName", name);
        }
        changes.put("favoriteSports", new ArrayList<>(sports));
        changes.put("onboardingCompleted", true);
        Api.call(ApiClient.create(ProfileApi.class).updateMe(changes), this, me -> {
            Session.updateNames(me.username, me.displayName);
            LoginActivity.goToMain(this);
        }, e -> {
            Toast.makeText(this, "設定沒有存到後端，可以之後在「我的」修改：" + e.message, Toast.LENGTH_LONG).show();
            LoginActivity.goToMain(this);
        });
    }

    // ===== 共用 / Helpers =====

    private TextView title(String s) {
        TextView t = text(s, 24, true, R.color.text_primary);
        t.setPadding(0, Ui.dp(this, 4), 0, 0);
        return t;
    }

    private TextView text(String s, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(this, colorRes));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private LinearLayout.LayoutParams match(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        return lp;
    }

    private void addBack() {
        MaterialButton back = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        back.setId(R.id.btn_step_back);
        back.setText("上一步");
        back.setTextColor(Ui.color(this, R.color.forest));
        back.setStrokeColorResource(R.color.forest);
        back.setCornerRadius(Ui.dp(this, 26));
        back.setTextSize(16);
        back.setOnClickListener(v -> go(step - 1));
        buttons.addView(back, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f));
    }

    private void addNext(String label, Runnable action, boolean afterBack) {
        MaterialButton next = (MaterialButton) getLayoutInflater().inflate(R.layout.item_primary_button, buttons, false);
        next.setId(R.id.btn_step_next);
        next.setText(label);
        next.setTextSize(16);
        next.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), afterBack ? 2f : 1f);
        if (afterBack) {
            lp.setMarginStart(Ui.dp(this, 10));
        }
        buttons.addView(next, lp);
        next.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest_dark)));
    }

    /** 測試用 / For tests */
    public int getStep() {
        return step;
    }
}

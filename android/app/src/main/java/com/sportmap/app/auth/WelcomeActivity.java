package com.sportmap.app.auth;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.map.TaiwanMapView;

import java.util.ArrayList;
import java.util.List;

/**
 * 畫面 21 歡迎介紹（工作包 A）：App 打開的第一個畫面。三頁介紹，最後一頁有
 * 「建立帳號」「登入」「先不註冊，逛逛地圖」。已經登入過（手機裡有 token）就直接進地圖。
 *
 * Screen 21: welcome (work package A), the first screen of the app: three intro pages; the last one offers
 * "Create account", "Log in" and "Browse the map first". Already signed in (a saved token) goes straight to the map.
 */
public class WelcomeActivity extends BaseActivity {

    private static final String[] TITLES = {"點亮你的台灣地圖", "收集徽章與縣市章", "和好友一起出發"};
    private static final String[] DESCS = {
            "登山、路跑、水上、自行車，去過的地方打卡就會亮起來。不是導航，是你的運動收藏。",
            "解鎖稀有徽章、季節限定、22 縣市集章冊，GPS 驗證讓每一枚都算數。",
            "好友排行榜、揪團、團體挑戰，一起把地圖點滿。"};
    private static final int[] BACKGROUNDS = {0xFFEAF0E2, 0xFFF3EEDF, 0xFFE6EDF2};

    private int page = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 已登入：跳過歡迎頁 / Already signed in: skip the welcome pages
        if (Session.isSignedIn() || Session.isOfflineDemo()) {
            LoginActivity.goToMain(this);
            return;
        }
        setContentView(R.layout.activity_welcome);
        findViewById(R.id.btn_skip).setOnClickListener(v -> show(page == 2 ? 0 : 2));
        show(0);
    }

    private void show(int newPage) {
        page = newPage;
        int bg = BACKGROUNDS[page];
        findViewById(R.id.welcome_root).setBackgroundColor(bg);
        getWindow().getDecorView().setBackgroundColor(bg);
        ((TextView) findViewById(R.id.text_welcome_title)).setText(TITLES[page]);
        ((TextView) findViewById(R.id.text_welcome_desc)).setText(DESCS[page]);
        ((TextView) findViewById(R.id.btn_skip)).setText(page == 2 ? "回第一頁" : "略過");

        // 頁面指示點：目前頁是長條 / Page dots: the current page is a long bar
        LinearLayout dots = findViewById(R.id.row_dots);
        dots.removeAllViews();
        for (int i = 0; i < 3; i++) {
            View dot = new View(this);
            dot.setBackground(Ui.rounded(i == page ? Ui.color(this, R.color.forest_dark) : Ui.color(this, R.color.switch_off), Ui.dp(this, 4)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, i == page ? 24 : 8), Ui.dp(this, 8));
            if (i > 0) {
                lp.setMarginStart(Ui.dp(this, 8));
            }
            dots.addView(dot, lp);
        }
        dots.setContentDescription("第 " + (page + 1) + " 頁，共 3 頁");

        FrameLayout frame = findViewById(R.id.frame_illustration);
        frame.removeAllViews();
        View art = page == 0 ? mapArt() : page == 1 ? badgeArt() : socialArt();
        frame.addView(art);
        art.setAlpha(0f);
        art.animate().alpha(1f).setDuration(250).start();

        LinearLayout buttons = findViewById(R.id.group_welcome_buttons);
        buttons.removeAllViews();
        if (page < 2) {
            MaterialButton next = primary("下一步");
            next.setId(R.id.btn_welcome_next);
            next.setOnClickListener(v -> show(page + 1));
            buttons.addView(next);
        } else {
            MaterialButton create = primary("建立帳號");
            create.setId(R.id.btn_go_register);
            create.setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
            buttons.addView(create);

            MaterialButton login = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            login.setId(R.id.btn_go_login);
            login.setText("我已經有帳號，登入");
            login.setTextColor(Ui.color(this, R.color.forest_dark));
            login.setStrokeColorResource(R.color.forest_dark);
            login.setCornerRadius(Ui.dp(this, 26));
            login.setTextSize(16);
            login.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
            llp.topMargin = Ui.dp(this, 10);
            buttons.addView(login, llp);

            TextView guest = new TextView(this);
            guest.setId(R.id.btn_go_guest);
            guest.setText("先不註冊，逛逛地圖");
            guest.setTextColor(Ui.color(this, R.color.forest_dark));
            guest.setTextSize(14);
            guest.setGravity(Gravity.CENTER);
            guest.setPaintFlags(guest.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            guest.setOnClickListener(v -> startActivity(new Intent(this, GuestActivity.class)));
            buttons.addView(guest, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        }
    }

    private MaterialButton primary(String label) {
        MaterialButton b = (MaterialButton) getLayoutInflater().inflate(R.layout.item_primary_button, null, false);
        b.setText(label);
        b.setTextSize(16);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
        return b;
    }

    // 第 1 頁：台灣地圖，部分地點已點亮 / Page 1: Taiwan map with some places lit
    private View mapArt() {
        TaiwanMapView map = new TaiwanMapView(this);
        List<Place> places = DemoData.places();
        List<Boolean> lit = new ArrayList<>();
        for (Place p : places) {
            lit.add(DemoData.LIT_PLACES.contains(p.name));
        }
        map.setPlaces(places, lit);
        map.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return map;
    }

    // 第 2 頁：徽章，已獲得實線、未獲得虛線 / Page 2: badges, solid when earned, dashed when not
    private View badgeArt() {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        int[][] badges = {
                {R.drawable.ic_snow, R.color.rarity_epic, R.color.rarity_epic_bg, 1},
                {R.drawable.ic_mountain, R.color.rarity_rare, R.color.rarity_rare_bg, 1},
                {R.drawable.ic_star, R.color.rarity_legendary, R.color.rarity_legendary_bg, 1},
                {R.drawable.ic_moon, R.color.rarity_common, R.color.rarity_common_bg, 1},
                {R.drawable.ic_pin_outline, R.color.text_secondary, R.color.background, 0},
                {R.drawable.ic_wave, R.color.text_secondary, R.color.background, 0}};
        for (int[] b : badges) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(b[0]);
            Ui.tint(icon, b[1]);
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Ui.color(this, b[2]));
            if (b[3] == 1) {
                ring.setStroke(Ui.dp(this, 3), Ui.color(this, b[1]));
            } else {
                ring.setStroke(Ui.dp(this, 3), Ui.color(this, b[1]), Ui.dp(this, 5), Ui.dp(this, 4));
            }
            icon.setBackground(ring);
            int p = Ui.dp(this, 22);
            icon.setPadding(p, p, p, p);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = Ui.dp(this, 84);
            lp.height = Ui.dp(this, 84);
            int m = Ui.dp(this, 7);
            lp.setMargins(m, m, m, m);
            grid.addView(icon, lp);
        }
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        grid.setLayoutParams(flp);
        grid.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return grid;
    }

    // 第 3 頁：好友動態與團體挑戰 / Page 3: friend activity and a group challenge
    private View socialArt() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(feedRow("阿哲", "點亮了 太魯閣峽谷", 0));
        col.addView(feedRow("小美", "報名了 七星山日出團", 30));
        LinearLayout challenge = new LinearLayout(this);
        challenge.setOrientation(LinearLayout.VERTICAL);
        challenge.setBackgroundResource(R.drawable.bg_dark_card);
        int p = Ui.dp(this, 14);
        challenge.setPadding(p, p, p, p);
        TextView small = text("團體挑戰", 12, false, R.color.text_on_dark);
        small.setAlpha(0.9f);
        challenge.addView(small);
        TextView big = text("合力點亮 30 個地點", 15, true, R.color.text_on_dark);
        big.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
        challenge.addView(big);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressDrawable(getDrawable(R.drawable.bg_progress));
        bar.setMax(30);
        bar.setProgress(18);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.color(this, R.color.surface)));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x40FFFDF8));
        challenge.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 12);
        col.addView(challenge, clp);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(Ui.dp(this, 290), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        col.setLayoutParams(flp);
        return col;
    }

    private View feedRow(String who, String action, int indentDp) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.rounded(Ui.color(this, R.color.surface), Ui.dp(this, 16)));
        int p = Ui.dp(this, 12);
        row.setPadding(p, p, p, p);
        row.addView(Ui.avatar(this, who, DemoData.avatarColor(who), 40, 0));
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(who + " " + action);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, who.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = text("", 14, false, R.color.text_primary);
        t.setText(s);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        row.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        lp.setMarginStart(Ui.dp(this, indentDp));
        row.setLayoutParams(lp);
        return row;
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

    /** 測試用 / For tests */
    public int getPage() {
        return page;
    }
}

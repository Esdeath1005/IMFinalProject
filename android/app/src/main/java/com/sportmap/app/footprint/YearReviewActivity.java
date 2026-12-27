package com.sportmap.app.footprint;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Ui;

/**
 * 畫面 8 年度回顧（工作包 E）：5 頁故事，每頁不同深色底，白字對比都足夠。目前是示範資料。
 * Screen 8: year in review (work package E): a 5-page story; each page has its own dark
 * background with enough contrast for white text. Demo data for now.
 */
public class YearReviewActivity extends BaseActivity {

    private static final int PAGES = 5;
    // 每頁底色：森林綠、湖藍、大地褐、山嵐紫、森林綠 / Page colors: forest, lake blue, earth brown, mist purple, forest
    private static final int[] BACKGROUNDS = {0xFF1F3B26, 0xFF24425E, 0xFF5A3418, 0xFF3E2A5C, 0xFF1F3B26};

    private int page = 0;
    private int currentColor = BACKGROUNDS[0];
    private LinearLayout content;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_year_review);
        content = findViewById(R.id.page_content);
        // 狀態列後面也用同一個底色 / Use the page color behind the status bar too
        getWindow().getDecorView().setBackground(new ColorDrawable(currentColor));
        // 深色底要用白色狀態列圖示 / Light status-bar icons on the dark background
        new androidx.core.view.WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        findViewById(R.id.zone_next).setOnClickListener(v -> next());
        findViewById(R.id.btn_next_page).setOnClickListener(v -> next());
        findViewById(R.id.zone_prev).setOnClickListener(v -> {
            if (page > 0) {
                show(page - 1);
            }
        });
        findViewById(R.id.btn_share_page).setOnClickListener(v ->
                Toast.makeText(this, "分享功能開發中", Toast.LENGTH_SHORT).show());
        show(0);
    }

    private void next() {
        show((page + 1) % PAGES);
    }

    private void show(int newPage) {
        page = newPage;
        animateBackground(BACKGROUNDS[page]);
        ((TextView) findViewById(R.id.text_page)).setText("2026 年度回顧 · " + (page + 1) + " / " + PAGES + " · 示範資料");
        ((MaterialButton) findViewById(R.id.btn_next_page)).setText(page == PAGES - 1 ? "從頭再看" : "下一頁");
        renderProgress();

        content.removeAllViews();
        switch (page) {
            case 0: pageCheckIns(); break;
            case 1: pageDistance(); break;
            case 2: pageFavorite(); break;
            case 3: pageBadges(); break;
            default: pagePhoto(); break;
        }
        // 內容由下往上淡入 / Content fades in from slightly below
        content.setAlpha(0f);
        content.setTranslationY(Ui.dp(this, 16));
        content.animate().alpha(1f).translationY(0f).setDuration(260).start();
    }

    private void animateBackground(int target) {
        View root = findViewById(R.id.review_root);
        ValueAnimator anim = ValueAnimator.ofObject(new ArgbEvaluator(), currentColor, target);
        anim.setDuration(300);
        anim.addUpdateListener(a -> {
            int c = (int) a.getAnimatedValue();
            root.setBackgroundColor(c);
            getWindow().getDecorView().setBackground(new ColorDrawable(c));
        });
        anim.start();
        currentColor = target;
    }

    private void renderProgress() {
        LinearLayout row = findViewById(R.id.row_progress);
        row.removeAllViews();
        for (int i = 0; i < PAGES; i++) {
            View bar = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Ui.dp(this, 2));
            bg.setColor(i <= page ? 0xFFFFFDF8 : 0x4DFFFDF8);
            bar.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) {
                lp.setMarginStart(Ui.dp(this, 4));
            }
            row.addView(bar, lp);
        }
    }

    // ===== 各頁內容（示範資料）/ Page contents (demo data) =====

    private void pageCheckIns() {
        line("這一年，你在台灣", 18, false, 0.9f);
        big("86", "", 96);
        line("次打卡，點亮了 5 個新地點", 22, true, 1f);
        para("登山 24 次、路跑 38 次、自行車 18 次、水上 6 次。");
    }

    private void pageDistance() {
        line("你一共移動了", 18, false, 0.9f);
        big("700", " km", 88);
        TextView sub = line("累積爬升", 18, false, 0.9f);
        ((LinearLayout.LayoutParams) sub.getLayoutParams()).topMargin = Ui.dp(this, 8);
        big("7,820", " m", 56);
        para("差不多等於從海平面爬上 2 座玉山（3,952 m）。");
    }

    private void pageFavorite() {
        line("你最常回去的地方", 18, false, 0.9f);
        big("七星山", "", 56);
        line("去了 9 次", 22, true, 1f);
        rankRow("2. 大佳河濱路跑", "7 次", 16);
        rankRow("3. 日月潭環湖", "4 次", 10);
    }

    private void pageBadges() {
        line("今年的收藏", 18, false, 0.9f);
        big("6", " 枚徽章", 88);
        LinearLayout card = translucentRow(12);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_snow);
        icon.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(icon, R.color.rarity_epic_bg);
        Ui.tint(icon, R.color.rarity_epic);
        int pad = Ui.dp(this, 13);
        icon.setPadding(pad, pad, pad, pad);
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        texts.addView(text("最稀有的一枚", 13, false, 0.9f));
        texts.addView(text("雪季限定 · 史詩", 20, true, 1f));
        card.addView(texts);
        para("集章冊新蓋了台中、南投 2 個縣市章。");
    }

    private void pagePhoto() {
        line("你的年度代表照片", 18, false, 0.9f);
        FrameLayout frame = new FrameLayout(this);
        ImageView photo = new ImageView(this);
        photo.setImageResource(R.drawable.photo_peak);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setBackgroundResource(R.drawable.bg_photo);
        photo.setClipToOutline(true);
        photo.setContentDescription("年度代表照片：合歡山主峰");
        frame.addView(photo, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView caption = text("合歡山主峰 · 2026/01/18", 13, false, 1f);
        GradientDrawable capBg = new GradientDrawable();
        capBg.setColor(0xCC1F3B26);
        capBg.setCornerRadius(Ui.dp(this, 10));
        caption.setBackground(capBg);
        caption.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        FrameLayout.LayoutParams capLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        capLp.setMargins(Ui.dp(this, 12), 0, 0, Ui.dp(this, 12));
        frame.addView(caption, capLp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 260));
        lp.topMargin = Ui.dp(this, 14);
        content.addView(frame, lp);
        TextView end = line("2027 年，下一個點亮哪裡？", 22, true, 1f);
        ((LinearLayout.LayoutParams) end.getLayoutParams()).topMargin = Ui.dp(this, 14);
    }

    // ===== 小工具 / Helpers =====

    private TextView text(String s, int sp, boolean bold, float alpha) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(this, R.color.text_on_dark));
        t.setAlpha(alpha);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private TextView line(String s, int sp, boolean bold, float alpha) {
        TextView t = text(s, sp, bold, alpha);
        content.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    // 超大數字＋較小的單位 / Huge number with a smaller unit
    private void big(String number, String unit, int sp) {
        SpannableStringBuilder s = new SpannableStringBuilder(number + unit);
        if (!unit.isEmpty()) {
            s.setSpan(new AbsoluteSizeSpan(Math.max(24, sp / 3), true), number.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView t = text("", sp, true, 1f);
        t.setText(s);
        t.setIncludeFontPadding(false);
        content.addView(t);
    }

    private void para(String s) {
        TextView t = text(s, 15, false, 0.9f);
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        content.addView(t, lp);
    }

    private LinearLayout translucentRow(int topMarginDp) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x1FFFFDF8);
        bg.setCornerRadius(Ui.dp(this, 14));
        row.setBackground(bg);
        int p = Ui.dp(this, 14);
        row.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topMarginDp);
        content.addView(row, lp);
        return row;
    }

    private void rankRow(String name, String count, int topMarginDp) {
        LinearLayout row = translucentRow(topMarginDp);
        row.addView(text(name, 15, false, 1f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(count, 15, true, 1f));
    }

    /** 測試用：目前頁數 / For tests: the current page */
    public int getPage() {
        return page;
    }
}

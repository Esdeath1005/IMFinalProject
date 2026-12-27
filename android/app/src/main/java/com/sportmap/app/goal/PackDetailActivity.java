package com.sportmap.app.goal;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.Pages;
import com.sportmap.app.social.GroupCreateActivity;

import java.util.Locale;

/**
 * 畫面 33 主題包詳情：故事、任務進度、專屬徽章，下方按鈕開始或去打卡。
 * Screen 33: a pack's story, task progress and badge, with a button to start it or go and check in.
 */
public class PackDetailActivity extends SimplePageActivity {

    public static final String EXTRA_CODE = "pack_code";

    // 找元件用的標籤（測試會用到）/ Tags for finding views (used by tests)
    static final String TAG_START = "pack_start";
    static final String TAG_CHECK_IN = "pack_check_in";
    static final String TAG_SIMULATE = "pack_simulate";

    // 測試時可以換成假的 / Replaced with a fake in tests
    @VisibleForTesting
    static PackApi api = ApiClient.create(PackApi.class);

    private String code;
    // 已經顯示過後端資料；之後連不上時保留 / Backend data has been shown; keep it if a later refresh fails
    private boolean loaded;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("主題包");
        code = getIntent().getStringExtra(EXTRA_CODE);
        if (code == null) {
            code = "body";
        }
        if (Session.isSignedIn()) {
            content.addView(Pages.note(this, "載入中…"));
        }
    }

    // 打卡回來時任務會更新 / Tasks refresh when returning from a check-in
    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.isSignedIn()) {
            showDemo(null);
            return;
        }
        Api.call(api.detail(code), this, this::showBackend, this::showError);
    }

    private void showBackend(PackModels.Detail pack) {
        loaded = true;
        render(pack, false, null);
    }

    private void showError(ApiError e) {
        if (e.is("PACK_NOT_FOUND")) {
            showMessage("這個主題包已經下架，看看其他主題吧。");
        } else if (loaded) {
            Api.toast(this).run(e);
        } else {
            showDemo("暫時拿不到你的進度，先顯示示範資料。");
        }
    }

    private void showDemo(String notice) {
        PackModels.Detail pack = PackDemo.detail(code);
        if (pack == null) {
            showMessage("暫時拿不到這個主題包，請稍後再試。");
        } else {
            render(pack, true, notice);
        }
    }

    private void showMessage(String message) {
        PackUi.showDemoTag(this, false);
        content.removeAllViews();
        bottom.removeAllViews();
        content.addView(Pages.notice(this, message, false));
    }

    private void render(PackModels.Detail pack, boolean demo, String notice) {
        PackUi.showDemoTag(this, demo);
        content.removeAllViews();
        if (notice != null) {
            content.addView(Pages.notice(this, notice, false));
        }
        content.addView(header(pack), matchWrap(notice == null ? 4 : 12));
        if (pack.completed()) {
            boolean earned = pack.badge != null && pack.badge.earned;
            content.addView(Pages.notice(this, earned
                    ? "全部完成，拿到「" + pack.badge.name + "」！"
                    : "任務全部完成了！專屬徽章只認已驗證的打卡，補登的部分要用現場 GPS 或照片再打卡，才能拿到。", earned));
        }
        content.addView(taskCard(pack));
        if (pack.badge != null) {
            content.addView(badgeCard(pack.badge));
        }
        content.addView(groupCard());
        renderButtons(pack, demo);
    }

    private View header(PackModels.Detail pack) {
        int onDark = Ui.color(this, R.color.text_on_dark);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(Ui.color(this, R.color.forest_dark), Ui.dp(this, 16)));
        int p = Ui.dp(this, 16);
        card.setPadding(p, p, p, p);

        LinearLayout head = PackUi.row(this);
        head.addView(PackUi.iconBox(this, pack.icon, 56, ColorUtils.setAlphaComponent(onDark, 36), R.color.text_on_dark));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(Ui.dp(this, 14), 0, 0, 0);
        names.addView(text(pack.audience, 12, false, R.color.text_on_dark));
        names.addView(text(pack.name, 22, true, R.color.text_on_dark));
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);

        TextView story = text(pack.story, 14, false, R.color.text_on_dark);
        story.setLineSpacing(Ui.dp(this, 4), 1f);
        card.addView(story, matchWrap(12));

        LinearLayout progress = PackUi.row(this);
        progress.addView(PackUi.bar(this, pack.doneTasks, pack.totalTasks, 8, ColorUtils.setAlphaComponent(onDark, 64), onDark),
                new LinearLayout.LayoutParams(0, Ui.dp(this, 8), 1f));
        TextView count = text(pack.doneTasks + " / " + pack.totalTasks + " 個任務", 14, true, R.color.text_on_dark);
        count.setPadding(Ui.dp(this, 10), 0, 0, 0);
        progress.addView(count);
        card.addView(progress, matchWrap(12));
        return card;
    }

    private View taskCard(PackModels.Detail pack) {
        LinearLayout card = Rows.card(this);
        card.addView(cardTitle("任務"));
        boolean first = true;
        for (PackModels.Task t : pack.tasks) {
            if (!first) {
                Rows.addDivider(card);
            }
            first = false;
            card.addView(taskRow(t));
        }
        return card;
    }

    private View taskRow(PackModels.Task t) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));

        // 完成是綠底勾勾，還沒完成是空心圓 / A green check when done, an empty circle otherwise
        ImageView mark = new ImageView(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(t.done ? Ui.color(this, R.color.forest) : 0);
        circle.setStroke(Ui.dp(this, 2), Ui.color(this, t.done ? R.color.forest : R.color.switch_off));
        mark.setBackground(circle);
        if (t.done) {
            mark.setImageResource(R.drawable.ic_check_small);
            Ui.tint(mark, R.color.text_on_dark);
            int p = Ui.dp(this, 6);
            mark.setPadding(p, p, p, p);
        }
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout line = new LinearLayout(this);
        line.addView(text(t.title, 15, false, R.color.text_primary),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView count = text(t.done ? "完成" : String.format(Locale.TAIWAN, "%,d / %,d %s", t.current, t.target, t.unit),
                13, false, R.color.text_secondary);
        count.setPadding(Ui.dp(this, 8), 0, 0, 0);
        line.addView(count);
        body.addView(line);
        body.addView(text(t.hint, 12, false, R.color.text_secondary), matchWrap(2));
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        bar.topMargin = Ui.dp(this, 6);
        body.addView(PackUi.bar(this, t.done ? t.target : t.current, t.target, 6, Ui.color(this, R.color.border),
                Ui.color(this, R.color.forest)), bar);
        row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View badgeCard(PackModels.Badge badge) {
        int ink = rarityInk(badge.rarityLabel);
        LinearLayout card = Rows.card(this);
        card.addView(cardTitle("完成可以拿到"));

        LinearLayout row = PackUi.row(this);
        row.setPadding(0, Ui.dp(this, 8), 0, 0);
        ImageView image = new ImageView(this);
        image.setImageResource(PackUi.icon(this, badge.icon));
        Ui.tint(image, ink);
        // 拿到是實線外框，還沒拿到是虛線 / Solid ring when earned, dashed until then
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Ui.color(this, badge.earned ? rarityFill(badge.rarityLabel) : R.color.background));
        if (badge.earned) {
            ring.setStroke(Ui.dp(this, 2), Ui.color(this, ink));
        } else {
            ring.setStroke(Ui.dp(this, 2), Ui.color(this, ink), Ui.dp(this, 5), Ui.dp(this, 4));
        }
        image.setBackground(ring);
        int p = Ui.dp(this, 13);
        image.setPadding(p, p, p, p);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(image, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(text(badge.name, 15, true, R.color.text_primary));
        texts.addView(text(badge.rarityLabel + " · " + (badge.earned ? "已獲得" : "完成全部任務解鎖"), 12, false, ink), matchWrap(2));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        TextView rule = text("從按下「開始」之後的打卡算起。補登也會讓任務前進，但專屬徽章只認已驗證的打卡。",
                12, false, R.color.text_secondary);
        rule.setLineSpacing(Ui.dp(this, 3), 1f);
        rule.setPadding(0, 0, 0, Ui.dp(this, 12));
        card.addView(rule, matchWrap(10));
        return card;
    }

    // 同主題的揪團清單要等第 5 份的 pack_code，先放發起揪團
    // The list of outings with this theme needs share 5's pack_code; for now only offer to create one
    private View groupCard() {
        LinearLayout card = Rows.card(this);
        card.addView(cardTitle("找人一起"));
        TextView link = text("發起揪團", 14, true, R.color.forest);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setMinHeight(Ui.dp(this, 44));
        link.setOnClickListener(v -> startActivity(new Intent(this, GroupCreateActivity.class)));
        card.addView(link);
        return card;
    }

    private void renderButtons(PackModels.Detail pack, boolean demo) {
        bottom.removeAllViews();
        if (!pack.started()) {
            MaterialButton start = addBottomPrimary("開始這個主題", 1);
            start.setTag(TAG_START);
            start.setOnClickListener(v -> start(start, demo));
            return;
        }
        if (demo) {
            MaterialButton simulate = addBottomSecondary(pack.completed() ? "重新示範" : "示範：完成任務", 1);
            simulate.setTag(TAG_SIMULATE);
            simulate.setOnClickListener(v -> render(PackDemo.finishNext(code), true, null));
        }
        MaterialButton checkIn = addBottomPrimary("去打卡", 1);
        checkIn.setTag(TAG_CHECK_IN);
        // 打卡要先選地點，所以回到地圖 / A check-in needs a place first, so go to the map
        checkIn.setOnClickListener(v -> {
            Toast.makeText(this, "在地圖上選一個地點，再按打卡", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        });
    }

    private void start(MaterialButton button, boolean demo) {
        if (demo) {
            render(PackDemo.start(code), true, null);
            return;
        }
        button.setEnabled(false);   // 避免連按 / Avoid double taps
        Api.call(api.start(code), this, this::showBackend, e -> {
            button.setEnabled(true);
            showError(e);
        });
    }

    private TextView cardTitle(String s) {
        TextView t = text(s, 15, true, R.color.text_primary);
        t.setPadding(0, Ui.dp(this, 12), 0, 0);
        return t;
    }

    private static int rarityInk(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare;
            case "史詩": return R.color.rarity_epic;
            case "傳說": return R.color.rarity_legendary;
            default: return R.color.rarity_common;
        }
    }

    private static int rarityFill(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare_bg;
            case "史詩": return R.color.rarity_epic_bg;
            case "傳說": return R.color.rarity_legendary_bg;
            default: return R.color.rarity_common_bg;
        }
    }
}

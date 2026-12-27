package com.sportmap.app.goal;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.graphics.ColorUtils;

import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.Pages;

import java.util.List;

/**
 * 畫面 32 運動清單：進行中、更多主題、已完成的主題包。點一個開啟 PackDetailActivity。
 * Screen 32: packs in progress, more packs and finished packs. Tapping one opens PackDetailActivity.
 */
public class PacksActivity extends SimplePageActivity {

    // 測試時可以換成假的 / Replaced with a fake in tests
    @VisibleForTesting
    static PackApi api = ApiClient.create(PackApi.class);

    // 已經顯示過後端資料；之後連不上時保留，不換成示範資料
    // Backend data has been shown; keep it instead of switching to demo data if a later refresh fails
    private boolean loaded;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("運動清單");
        if (Session.isSignedIn()) {
            content.addView(Pages.note(this, "載入中…"));
        }
    }

    // 從詳情或打卡回來時，進度也會更新 / Also refreshes when returning from the detail or a check-in
    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.isSignedIn()) {
            render(PackDemo.list(), true, null);
            return;
        }
        Api.call(api.list(), this, packs -> {
            loaded = true;
            render(packs, false, null);
        }, e -> {
            if (loaded) {
                Api.toast(this).run(e);
            } else {
                render(PackDemo.list(), true, "暫時拿不到你的進度，先顯示示範資料。");
            }
        });
    }

    private void render(List<PackModels.Summary> packs, boolean demo, String notice) {
        PackUi.showDemoTag(this, demo);
        content.removeAllViews();
        TextView intro = text("選一個適合自己的主題，照任務打卡，完成就拿專屬徽章。", 14, false, R.color.text_secondary);
        intro.setLineSpacing(Ui.dp(this, 4), 1f);
        content.addView(intro, matchWrap(4));
        if (notice != null) {
            content.addView(Pages.notice(this, notice, false));
        }
        if (packs == null || packs.isEmpty()) {
            content.addView(Pages.note(this, "目前沒有上架的主題包。"));
            return;
        }
        boolean heading = false;
        for (PackModels.Summary p : packs) {
            if (p.started() && !p.completed()) {
                heading = section("進行中", heading);
                content.addView(activeCard(p), matchWrap(12));
            }
        }
        heading = false;
        for (PackModels.Summary p : packs) {
            if (!p.started()) {
                heading = section("更多主題", heading);
                content.addView(plainCard(p, p.audience), matchWrap(12));
            }
        }
        heading = false;
        for (PackModels.Summary p : packs) {
            if (p.completed()) {
                heading = section("已完成", heading);
                content.addView(plainCard(p, "完成 " + p.doneTasks + " / " + p.totalTasks + " 個任務"), matchWrap(12));
            }
        }
    }

    // 區塊有內容才加標題 / Add the heading only once, and only when the section has content
    private boolean section(String title, boolean added) {
        if (!added) {
            addSection(content, title);
        }
        return true;
    }

    /** 進行中：深綠卡片，有下一步和進度條 / In progress: dark card with the next step and a bar */
    private View activeCard(PackModels.Summary p) {
        LinearLayout card = clickable(p);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(Ui.color(this, R.color.forest_dark), Ui.dp(this, 16)));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        int onDark = Ui.color(this, R.color.text_on_dark);
        card.addView(head(p, p.nextStep == null ? p.audience : "下一步：" + p.nextStep, 17,
                ColorUtils.setAlphaComponent(onDark, 36), R.color.text_on_dark, R.color.text_on_dark));

        LinearLayout progress = PackUi.row(this);
        progress.addView(PackUi.bar(this, p.doneTasks, p.totalTasks, 8, ColorUtils.setAlphaComponent(onDark, 64), onDark),
                new LinearLayout.LayoutParams(0, Ui.dp(this, 8), 1f));
        TextView count = text(p.doneTasks + " / " + p.totalTasks, 14, true, R.color.text_on_dark);
        count.setPadding(Ui.dp(this, 10), 0, 0, 0);
        progress.addView(count);
        card.addView(progress, matchWrap(10));
        return card;
    }

    private View plainCard(PackModels.Summary p, String subtitle) {
        LinearLayout card = clickable(p);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        card.addView(head(p, subtitle, 16, Ui.color(this, R.color.sage), R.color.forest_dark, R.color.text_primary));
        return card;
    }

    // 圖示＋名稱＋說明＋箭頭 / Icon, name, subtitle and chevron
    private View head(PackModels.Summary p, String subtitle, int nameSp, int boxColor, int iconInk, int ink) {
        LinearLayout row = PackUi.row(this);
        row.addView(PackUi.iconBox(this, p.icon, 44, boxColor, iconInk));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        texts.addView(text(p.name, nameSp, true, ink));
        TextView sub = text(subtitle, 13, false, ink == R.color.text_primary ? R.color.text_secondary : ink);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron);
        Ui.tint(chevron, ink == R.color.text_primary ? R.color.text_secondary : ink);
        row.addView(chevron, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        return row;
    }

    private LinearLayout clickable(PackModels.Summary p) {
        LinearLayout card = new LinearLayout(this);
        card.setTag(p.code);
        card.setOnClickListener(v -> startActivity(new Intent(this, PackDetailActivity.class)
                .putExtra(PackDetailActivity.EXTRA_CODE, p.code)));
        return card;
    }
}

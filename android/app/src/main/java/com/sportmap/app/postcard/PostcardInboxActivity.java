package com.sportmap.app.postcard;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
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

import java.util.List;

/**
 * 畫面 38 明信片收件匣：收到的（運送中的信封＋已送達）和寄出的。2 小時內有 GPS 打卡時，可以從這裡繼續寫。
 * Screen 38, the postcard inbox: received (envelopes in transit and delivered ones) and sent. With a GPS check-in from
 * the last 2 hours, a postcard can also be written from here.
 */
public class PostcardInboxActivity extends SimplePageActivity {

    private final PostcardApi api = ApiClient.create(PostcardApi.class);
    private int tab;                    // 0 收到的、1 寄出的 / 0 received, 1 sent
    private boolean demoSkipped;        // 示範：已經快轉 / Demo: already moved forward
    private final boolean[] loaded = new boolean[2];    // 顯示過後端資料的分頁 / Tabs that have shown backend data
    private int request;                // 換分頁後丟掉舊的結果 / Drops results of an older request
    private TextView demoTag;
    private Intent write;               // 還能寄的打卡 / A check-in that can still send
    private String writeLabel;

    @Override
    protected void onCreate(@Nullable Bundle saved) {
        super.onCreate(saved);
        setPageTitle("明信片");
        demoTag = PostcardDetailActivity.addDemoTag(this);
        TabLayout tabs = new TabLayout(this);
        tabs.setId(R.id.postcard_tabs);
        tabs.setBackgroundColor(Ui.color(this, R.color.background));
        tabs.setSelectedTabIndicatorColor(Ui.color(this, R.color.forest));
        tabs.setTabTextColors(Ui.color(this, R.color.text_secondary), Ui.color(this, R.color.text_primary));
        tabs.addTab(tabs.newTab().setText("收到的"));
        tabs.addTab(tabs.newTab().setText("寄出的"));
        LinearLayout.LayoutParams lp = matchWrap(0);
        lp.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        top.addView(tabs, lp);
        if (saved != null) {
            tab = saved.getInt("tab");
            tabs.selectTab(tabs.getTabAt(tab));
        }
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab t) {
                tab = t.getPosition();
                loaded[tab] = false;
                content.removeAllViews();
                load();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab t) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab t) {
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    // 看完一張回來時，未讀和已讀會更新 / Read states refresh when coming back from a postcard
    @Override
    protected void onResume() {
        super.onResume();
        load();
        if (Session.isSignedIn()) {
            RecentCheckIn.find(this, this, api, (checkIn, intent) -> showWrite(intent, "剛才在" + checkIn.placeName + "打卡，"
                            + PostcardTexts.timeLeftLabel(PostcardTexts.timeLeft(checkIn.checkedInAt, PostcardTexts.now()))),
                    () -> showWrite(null, null), e -> { });
        }
    }

    private void load() {
        int current = ++request;
        if (!Session.isSignedIn()) {
            showDemo(null);
            return;
        }
        if (content.getChildCount() == 0) {
            content.addView(Pages.note(this, "載入中…"));
        }
        Api.call(tab == 0 ? api.inbox() : api.sent(), this, list -> {
            if (current == request) {
                loaded[tab] = true;
                render(list, false, null);
            }
        }, e -> {
            if (current == request) {
                showError(e);
            }
        });
    }

    private void showError(ApiError e) {
        if (loaded[tab]) {
            Api.toast(this).run(e);     // 已經看得到真的資料，不要換成示範的 / Keep the real data on screen
        } else {
            showDemo("暫時讀不到你的明信片，先顯示示範資料。");
        }
    }

    private void showDemo(String notice) {
        render(tab == 0 ? PostcardDemo.inbox(demoSkipped) : PostcardDemo.sent(demoSkipped), true, notice);
    }

    private void render(List<Postcard> list, boolean demo, @Nullable String notice) {
        demoTag.setVisibility(demo ? View.VISIBLE : View.GONE);
        content.removeAllViews();
        if (notice != null) {
            content.addView(Pages.notice(this, notice, false));
        }
        if (tab == 0) {
            renderInbox(list, demo);
        } else {
            renderSent(list);
        }
        renderFooter();
    }

    // ===== 收到的 / Received =====

    private void renderInbox(List<Postcard> list, boolean demo) {
        int waiting = 0;
        boolean canSkip = false;        // 「下次回到這裡」沒辦法快轉 / The next visit cannot be fast-forwarded
        for (Postcard p : list) {
            if (p.inTransit()) {
                waiting++;
                canSkip |= p.deliverAt != null;
            }
        }
        if (waiting > 0) {
            addSection(content, "運送中 " + waiting);
            for (Postcard p : list) {
                if (p.inTransit()) {
                    content.addView(new EnvelopeView(this, p), matchWrap(12));
                }
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView secret = text("送達前看不到內容，連自己也不行。", 13, false, R.color.text_secondary);
            row.addView(secret, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (canSkip) {
                row.addView(fastForwardButton(demo), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48)));
            }
            content.addView(row, matchWrap(10));
        }
        addSection(content, "已送達 " + (list.size() - waiting));
        LinearLayout box = new LinearLayout(this);
        box.setId(R.id.list_postcard_inbox);
        box.setOrientation(LinearLayout.VERTICAL);
        for (Postcard p : list) {
            if (!p.inTransit()) {
                box.addView(inboxRow(p), matchWrap(10));
            }
        }
        content.addView(box, matchWrap(0));
        if (list.size() == waiting) {
            content.addView(Pages.note(this, "還沒有收到明信片。"));
        }
    }

    private MaterialButton fastForwardButton(boolean demo) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setId(R.id.btn_postcard_fast_forward);
        b.setText("示範：快轉一年");
        b.setTextSize(13);
        b.setTextColor(Ui.color(this, R.color.forest));
        b.setStrokeColorResource(R.color.forest);
        b.setOnClickListener(v -> {
            if (demo) {
                demoSkipped = true;
                showDemo(null);
                return;
            }
            b.setEnabled(false);
            Api.call(api.fastForward(366), this, done -> {
                Toast.makeText(this, done.delivered + " 張明信片送達了", Toast.LENGTH_SHORT).show();
                load();
            }, e -> {
                b.setEnabled(true);
                Api.toast(this).run(e);
            });
        });
        return b;
    }

    private View inboxRow(Postcard p) {
        boolean unread = p.openedAt == null;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        int pad = Ui.dp(this, 12);
        row.setPadding(pad, pad, pad, pad);
        PostcardCardView small = new PostcardCardView(this);
        small.bind(p, "", "");
        small.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        small.setCompact();
        PostcardPhoto.load(small, p);
        row.addView(small, new LinearLayout.LayoutParams(Ui.dp(this, 88), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(pad, 0, 0, 0);
        String title = p.toSelf() ? PostcardTexts.pastSelf(p) : p.sender.displayName;
        String where = p.postmark.place + (p.postmark.elevationM == null ? "" : "・" + p.postmark.elevationM + "m");
        String when = p.toSelf() ? PostcardTexts.date(p.deliveredAt) + " 送達" : PostcardTexts.date(p.sentAt);
        words.addView(text(title, 15, unread, R.color.text_primary));
        words.addView(text(where, 13, false, R.color.text_secondary), matchWrap(2));
        words.addView(text(when, 12, false, R.color.text_secondary), matchWrap(2));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (unread) {
            TextView tag = text("未讀", 12, false, R.color.text_primary);
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(Ui.color(this, R.color.status_backfill_dot));
            dot.setSize(Ui.dp(this, 10), Ui.dp(this, 10));
            tag.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
            tag.setCompoundDrawablePadding(Ui.dp(this, 5));
            row.addView(tag);
        }
        row.setContentDescription((unread ? "未讀，" : "") + title + "，" + where + "，" + when);
        row.setOnClickListener(v -> startActivity(PostcardDetailActivity.intent(this, p.id, false)));
        return row;
    }

    // ===== 寄出的 / Sent =====

    private void renderSent(List<Postcard> list) {
        if (list.isEmpty()) {
            content.addView(Pages.note(this, "還沒有寄過明信片。"));
            return;
        }
        LinearLayout box = Rows.card(this);
        box.setId(R.id.list_postcard_sent);
        for (Postcard p : list) {
            if (box.getChildCount() > 0) {
                Rows.addDivider(box);
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            String title = p.toSelf() ? "給未來的自己" : "給" + p.recipient.displayName;
            String sub = (p.inTransit() ? p.fromPlace : p.postmark.place) + "・" + PostcardTexts.date(p.sentAt);
            String state = p.inTransit() ? "運送中" : p.openedAt != null ? "已讀" : "已送達";
            words.addView(text(title, 15, false, R.color.text_primary));
            words.addView(text(sub, 13, false, R.color.text_secondary), matchWrap(2));
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tag = text(state, 12, false, R.color.text_primary);
            tag.setBackgroundResource(R.drawable.bg_tag_sand);
            tag.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
            row.addView(tag);
            row.setContentDescription(title + "，" + sub + "，" + state);
            if (!p.inTransit()) {
                row.setOnClickListener(v -> startActivity(PostcardDetailActivity.intent(this, p.id, true)));
            }
            box.addView(row);
        }
        content.addView(box);
    }

    // ===== 下方：還能寄就繼續寫，不然去找地點 / Footer: write one now, or find a place =====

    private void showWrite(@Nullable Intent intent, @Nullable String label) {
        write = intent;
        writeLabel = label;
        View old = content.findViewWithTag("footer");
        if (old != null) {
            content.removeView(old);
            renderFooter();
        }
    }

    private void renderFooter() {
        LinearLayout footer = new LinearLayout(this);
        footer.setTag("footer");
        footer.setOrientation(LinearLayout.VERTICAL);
        TextView hint = text(write != null ? writeLabel + "。"
                : "想寄明信片？到現場完成 GPS 打卡，2 小時內都能寄。照片打卡和手動補登不能寄。", 13, false, R.color.text_secondary);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        footer.addView(hint, matchWrap(16));
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setId(R.id.btn_postcard_write);
        b.setText(write != null ? "寫明信片" : "看地圖找地點");
        b.setTextSize(15);
        b.setTextColor(Ui.color(this, R.color.forest));
        b.setStrokeColorResource(R.color.forest);
        b.setCornerRadius(Ui.dp(this, 25));
        b.setOnClickListener(v -> startActivity(write != null ? write
                : new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        lp.topMargin = Ui.dp(this, 10);
        footer.addView(b, lp);
        content.addView(footer);
    }
}

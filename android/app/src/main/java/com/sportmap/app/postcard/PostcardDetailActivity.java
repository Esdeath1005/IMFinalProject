package com.sportmap.app.postcard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.map.PlaceDetailActivity;
import com.sportmap.app.profile.Pages;

/**
 * 畫面 39 明信片正反面：翻面、郵戳資料、回信。回信也要在現場，所以沒有 2 小時內的 GPS 打卡時會請他先出發。
 * Screen 39, both sides of a postcard: flip it, read the postmark, answer it. A reply also has to come from the spot, so
 * without a GPS check-in from the last 2 hours the reader is asked to go somewhere first.
 */
public class PostcardDetailActivity extends SimplePageActivity {

    private static final String EXTRA_ID = "postcard_id";
    private static final String EXTRA_SENT = "postcard_sent";

    private final PostcardApi api = ApiClient.create(PostcardApi.class);
    private boolean back;
    private boolean askedReply;         // 按過回信但人不在現場 / Tried to reply while not on site
    private PostcardCardView card;

    /** sentByMe：從「寄出的」打開 / sentByMe: opened from the sent list */
    public static Intent intent(Context c, long id, boolean sentByMe) {
        return new Intent(c, PostcardDetailActivity.class).putExtra(EXTRA_ID, id).putExtra(EXTRA_SENT, sentByMe);
    }

    @Override
    protected void onCreate(@Nullable Bundle saved) {
        super.onCreate(saved);
        setPageTitle("明信片");
        if (saved != null) {
            back = saved.getBoolean("back");
            askedReply = saved.getBoolean("askedReply");
        }
        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        Postcard demo = id < 0 ? PostcardDemo.find(id) : null;
        if (demo != null) {
            addDemoTag(this).setVisibility(View.VISIBLE);
            render(demo);
        } else if (!Session.isSignedIn()) {
            content.addView(Pages.notice(this, "請先登入，才能看明信片。", false));
        } else {
            load(id);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("back", back);
        out.putBoolean("askedReply", askedReply);
    }

    // 讀不到時不能放示範的，會讓人以為是別人真的寫的 / Never show a demo here on failure; it would pass for a real one
    private void load(long id) {
        content.removeAllViews();
        content.addView(Pages.note(this, "載入中…"));
        Api.call(api.open(id), this, this::render, e -> {
            content.removeAllViews();
            content.addView(Pages.notice(this, e.message, false));
            if (!e.is("POSTCARD_NOT_FOUND")) {
                MaterialButton again = addBottomPrimary("再試一次", 1);
                again.setOnClickListener(v -> {
                    bottom.removeAllViews();
                    load(id);
                });
            }
        });
    }

    private void render(Postcard p) {
        content.removeAllViews();
        bottom.removeAllViews();
        if (p.inTransit()) {
            setPageTitle("給自己的明信片");
            content.addView(new EnvelopeView(this, p), matchWrap(12));
            content.addView(Pages.note(this, "送達前看不到內容，連自己也不行。"));
            return;
        }
        boolean mine = !p.toSelf() && getIntent().getBooleanExtra(EXTRA_SENT, false);
        String from = p.toSelf() ? PostcardTexts.pastSelf(p) : p.sender.displayName;
        String to = p.toSelf() ? "未來的自己" : p.recipient.displayName;
        String lead;
        if (p.toSelf()) {
            setPageTitle("給自己的明信片");
            lead = PostcardTexts.past(p) + "的你，在" + p.postmark.place + "寫了一張明信片給你";
        } else if (mine) {
            setPageTitle("給" + to + "的明信片");
            lead = "你從" + p.postmark.place + "寄給" + to + "的明信片";
        } else {
            setPageTitle(from + "的明信片");
            lead = p.postmark.elevationM != null ? "你收到一張來自 " + p.postmark.elevationM + " 公尺的明信片"
                    : from + "從" + p.postmark.place + "寄了一張明信片給你";
        }
        TextView leadView = text(lead, 20, true, R.color.text_primary);
        leadView.setId(R.id.text_postcard_lead);
        leadView.setLineSpacing(Ui.dp(this, 4), 1f);
        content.addView(leadView, matchWrap(12));

        card = new PostcardCardView(this);
        card.setId(R.id.postcard_card);
        card.bind(p, to, from);
        card.showBack(back);
        card.setCameraDistance(getResources().getDisplayMetrics().density * 8000);
        PostcardPhoto.load(card, p);
        content.addView(card, matchWrap(14));

        MaterialButton flip = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        flip.setId(R.id.btn_postcard_flip);
        flip.setText(back ? "翻到正面" : "翻到背面");
        flip.setTextSize(15);
        flip.setTextColor(Ui.color(this, R.color.forest));
        flip.setStrokeColorResource(R.color.forest);
        flip.setIconResource(R.drawable.ic_sync);
        flip.setIconTintResource(R.color.forest);
        flip.setOnClickListener(v -> flip(flip));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 50));
        flp.gravity = Gravity.CENTER_HORIZONTAL;
        flp.topMargin = Ui.dp(this, 10);
        content.addView(flip, flp);
        card.setOnClickListener(v -> flip(flip));

        LinearLayout facts = Rows.card(this);
        String weather = PostcardTexts.weather(p.postmark);
        fact(facts, "地點", p.postmark.place);
        fact(facts, "海拔", p.postmark.elevationM == null ? "" : p.postmark.elevationM + " m");
        if (p.toSelf()) {
            fact(facts, "寄出", PostcardTexts.date(p.sentAt) + (weather.isEmpty() ? "" : "・" + weather));
            fact(facts, "送達", PostcardTexts.date(p.deliveredAt));
        } else {
            fact(facts, "日期", PostcardTexts.date(p.sentAt));
            fact(facts, "天氣", weather);
        }
        content.addView(facts);
        TextView tag = text("", 12, false, R.color.text_primary);
        Ui.verifyTag(tag, true, "GPS 已驗證・本人在現場寄出");
        tag.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 14);
        content.addView(tag, tlp);

        if (p.toSelf()) {
            MaterialButton again = addBottomPrimary("再去一次" + p.postmark.place, 1);
            again.setOnClickListener(v -> {
                Intent i = new Intent(this, PlaceDetailActivity.class).putExtra(PlaceDetailActivity.EXTRA_NAME, p.postmark.place);
                if (p.stamp.placeId != null) {
                    i.putExtra(PlaceDetailActivity.EXTRA_ID, (long) p.stamp.placeId);
                }
                startActivity(i);
            });
        } else if (p.canReply && !mine) {
            renderReply(p);
        }
    }

    // 沒有資料的那一列不顯示 / Rows without data are left out
    private void fact(LinearLayout list, String label, String value) {
        if (value.isEmpty()) {
            return;
        }
        if (list.getChildCount() > 0) {
            Rows.addDivider(list);
        }
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
        row.addView(text(label, 14, false, R.color.text_secondary), new LinearLayout.LayoutParams(Ui.dp(this, 84), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(text(value, 14, false, R.color.text_primary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        list.addView(row);
    }

    // 轉到側面時換另一面 / Swaps sides when the card is edge-on
    private void flip(MaterialButton button) {
        back = !back;
        button.setText(back ? "翻到正面" : "翻到背面");
        PostcardCardView shown = card;
        shown.animate().cancel();
        shown.animate().rotationY(90).setDuration(180).withEndAction(() -> {
            shown.showBack(back);
            shown.setRotationY(-90);
            shown.animate().rotationY(0).setDuration(220).start();
        }).start();
    }

    // ===== 回信 / Replying =====

    private void renderReply(Postcard p) {
        if (askedReply) {
            showGoFirst(p);
            return;
        }
        MaterialButton reply = addBottomPrimary("回一張明信片", 1);
        reply.setId(R.id.btn_postcard_reply);
        reply.setOnClickListener(v -> {
            if (p.id < 0) {
                askFirst(p);
                return;
            }
            reply.setEnabled(false);
            RecentCheckIn.find(this, this, api, (checkIn, write) -> {
                reply.setEnabled(true);
                startActivity(PostcardWriteActivity.asReply(write, p));
            }, () -> askFirst(p), e -> {
                reply.setEnabled(true);
                Api.toast(this).run(e);
            });
        });
    }

    private void askFirst(Postcard p) {
        askedReply = true;
        bottom.removeAllViews();
        showGoFirst(p);
        View scroll = findViewById(R.id.page_scroll);
        scroll.post(() -> ((android.widget.ScrollView) scroll).fullScroll(View.FOCUS_DOWN));
    }

    private void showGoFirst(Postcard p) {
        LinearLayout box = Rows.card(this);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        box.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(text("到現場才能回信", 15, true, R.color.text_primary));
        TextView why = text("在任何一個地點完成 GPS 打卡，2 小時內回到這張明信片，就能寫一張回給" + p.sender.displayName + "。",
                13, false, R.color.text_secondary);
        why.setLineSpacing(Ui.dp(this, 3), 1f);
        box.addView(why, matchWrap(4));
        content.addView(box);
        MaterialButton go = addBottomPrimary("挑一個地點出發", 1);
        go.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)));
    }

    /** 標題列右邊的「示範資料」，先藏起來 / The 示範資料 label in the header, hidden at first */
    static TextView addDemoTag(Activity a) {
        TextView t = Pages.label(a, "示範資料", 12, R.color.text_secondary);
        t.setPadding(0, 0, Ui.dp(a, 8), 0);
        t.setVisibility(View.GONE);
        ((LinearLayout) a.findViewById(R.id.text_page_title).getParent()).addView(t);
        return t;
    }
}

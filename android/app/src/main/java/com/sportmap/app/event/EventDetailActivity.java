package com.sportmap.app.event;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.event.api.EventApi;
import com.sportmap.app.event.api.EventModels.BookmarkRequest;
import com.sportmap.app.event.api.EventModels.DivisionView;
import com.sportmap.app.event.api.EventModels.EventDetail;
import com.sportmap.app.event.api.EventModels.FinishRequest;
import com.sportmap.app.event.api.EventModels.InfoRow;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.trip.TripsActivity;

/**
 * 畫面 30 賽事詳情／完賽點亮（工作包 J，功能 #24）：組別、收藏與提醒、完賽點亮規則。
 * 用 EXTRA_ID 指定哪一場，資料來自後端 GET /api/events/{id}；收藏、提醒和完賽都會存到資料庫，
 * 完賽後好友動態會出現一則「完賽」貼文。「示範：模擬完賽」是開會展示用（還沒有真的 GPS 打卡）。
 * 這些都是示範用的虛構賽事。
 *
 * Screen 30: event detail and finisher check-in (work package J, feature #24). EXTRA_ID selects the event; data
 * comes from GET /api/events/{id}. Bookmark, reminders and finishing are saved, and finishing posts to the
 * friends' feed. The 示範 button simulates finishing for presentations. All events are made up.
 */
public class EventDetailActivity extends SimplePageActivity {

    /** 要開哪一場（賽事 id）/ Which event to open (its id) */
    public static final String EXTRA_ID = "event_id";

    private final EventApi api = ApiClient.create(EventApi.class);

    private EventDetail data = EventDemo.detail();
    private boolean online = false;
    private boolean sending = false;
    private int division = 0;
    private LinearLayout body;
    private LinearLayout divisionRow;
    private TextView divisionNote;
    private LinearLayout finishCard;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("賽事詳情");
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        content.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialButton add = addBottomSecondary("加入我的行程", 1f);
        add.setOnClickListener(v -> startActivity(new Intent(this, TripsActivity.class)));
        MaterialButton official = addBottomPrimary("前往官方報名頁", 1f);
        official.setOnClickListener(v -> ApiCalls.toast(this, "示範賽事沒有官方網站"));

        render();
        load(getIntent().getLongExtra(EXTRA_ID, 3));
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    private void load(long id) {
        ApiCalls.send(api.event(id), this, this::alive, result -> {
            online = true;
            apply(result);
        }, () -> ApiCalls.offline(this));
    }

    // 套用後端回來的資料；已完賽就選到完賽的組別 / Apply backend data; select the finished division
    private void apply(EventDetail result) {
        data = result;
        if (data.finishDivisionId != null) {
            for (int i = 0; i < data.divisions.size(); i++) {
                if (data.divisions.get(i).id == data.finishDivisionId) {
                    division = i;
                }
            }
        }
        if (division >= data.divisions.size()) {
            division = 0;
        }
        render();
    }

    private void render() {
        body.removeAllViews();

        LinearLayout meta = new LinearLayout(this);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(data.sportType));
        meta.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
        TextView m = text(Sports.label(data.sportType) + " · " + data.county + " · 示範資料", 12, false, R.color.text_secondary);
        m.setPadding(Ui.dp(this, 6), 0, 0, 0);
        meta.addView(m);
        body.addView(meta, matchWrap(4));
        body.addView(text(data.name, 24, true, R.color.text_primary), matchWrap(4));
        body.addView(text(data.dateLine, 14, false, R.color.text_secondary), matchWrap(4));

        // 資訊 / Info
        LinearLayout info = Rows.card(this);
        for (int i = 0; i < data.rows.size(); i++) {
            if (i > 0) {
                Rows.addDivider(info);
            }
            InfoRow r = data.rows.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.addView(text(r.label, 14, false, R.color.text_secondary), new LinearLayout.LayoutParams(Ui.dp(this, 72), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(text(r.value, 14, false, R.color.text_primary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            info.addView(row);
        }
        body.addView(info);

        // 組別 / Divisions
        LinearLayout divisionCard = Rows.card(this);
        divisionCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        divisionCard.addView(text("組別", 15, true, R.color.text_primary));
        divisionRow = new LinearLayout(this);
        divisionRow.setId(R.id.row_divisions);
        divisionCard.addView(divisionRow, matchWrap(8));
        divisionNote = text("", 12, false, R.color.text_secondary);
        divisionCard.addView(divisionNote, matchWrap(8));
        body.addView(divisionCard);
        renderDivisions();

        // 收藏與提醒（存到資料庫）/ Bookmark and reminders (saved on the backend)
        LinearLayout reminders = Rows.card(this);
        Rows.addSwitch(reminders, "收藏這場賽事", null, data.bookmarked, on -> saveBookmark(on, null, null));
        Rows.addSwitch(reminders, "報名截止前 3 天提醒我", null, data.remindDeadline, on -> saveBookmark(null, on, null));
        Rows.addSwitch(reminders, "賽前一天提醒我（含天氣）", null, data.remindDayBefore, on -> saveBookmark(null, null, on));
        body.addView(reminders);

        // 完賽點亮 / Finisher check-in
        finishCard = Rows.card(this);
        finishCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        body.addView(finishCard);
        renderFinish();
    }

    // 開提醒時自動收藏；關掉收藏就一起取消 / Turning on a reminder bookmarks the event
    private void saveBookmark(@Nullable Boolean bookmarked, @Nullable Boolean deadline, @Nullable Boolean dayBefore) {
        if (!online) {
            if (bookmarked != null) {
                data.bookmarked = bookmarked;
            }
            if (deadline != null) {
                data.remindDeadline = deadline;
            }
            if (dayBefore != null) {
                data.remindDayBefore = dayBefore;
            }
            return;
        }
        BookmarkRequest r = new BookmarkRequest();
        r.bookmarked = bookmarked;
        r.remindDeadline = deadline;
        r.remindDayBefore = dayBefore;
        ApiCalls.send(api.bookmark(data.id, r), this, this::alive, result -> {
            boolean changedBookmark = result.bookmarked != data.bookmarked;
            data = result;
            if (changedBookmark) {
                ApiCalls.toast(this, result.bookmarked ? "已收藏，會照你的設定提醒" : "已取消收藏");
                render();
            }
        }, null);
    }

    private void renderDivisions() {
        divisionRow.removeAllViews();
        for (int i = 0; i < data.divisions.size(); i++) {
            final int index = i;
            DivisionView d = data.divisions.get(i);
            boolean on = i == division;
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            GradientDrawable bg = Ui.rounded(Ui.color(this, on ? R.color.surface : R.color.background), Ui.dp(this, 14));
            bg.setStroke(Ui.dp(this, 2), Ui.color(this, on ? R.color.forest_dark : R.color.border));
            box.setBackground(bg);
            box.setContentDescription(d.name + (on ? "，已選" : ""));
            TextView name = text(d.name, 15, true, R.color.text_primary);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView fee = text(d.fee, 11, false, R.color.text_secondary);
            fee.setGravity(Gravity.CENTER_HORIZONTAL);
            box.addView(name);
            box.addView(fee);
            box.setOnClickListener(v -> {
                if (data.finished) {
                    ApiCalls.toast(this, "已經完賽，要換組別請先按「重新示範」");
                    return;
                }
                division = index;
                renderDivisions();
                renderFinish();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f);
            if (i > 0) {
                lp.setMarginStart(Ui.dp(this, 6));
            }
            divisionRow.addView(box, lp);
        }
        divisionNote.setText(data.divisions.isEmpty() ? "" : data.divisions.get(division).note);
    }

    private void renderFinish() {
        boolean finished = data.finished;
        finishCard.removeAllViews();
        finishCard.addView(text("完賽點亮", 15, true, R.color.text_primary));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView badge = new ImageView(this);
        badge.setImageResource(R.drawable.ic_flag);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        int ink = Ui.color(this, finished ? R.color.rarity_legendary : R.color.text_secondary);
        ring.setColor(Ui.color(this, finished ? R.color.rarity_legendary_bg : R.color.background));
        if (finished) {
            ring.setStroke(Ui.dp(this, 2), ink);
        } else {
            ring.setStroke(Ui.dp(this, 2), ink, Ui.dp(this, 4), Ui.dp(this, 3));
        }
        badge.setBackground(ring);
        badge.setImageTintList(android.content.res.ColorStateList.valueOf(ink));
        int p = Ui.dp(this, 14);
        badge.setPadding(p, p, p, p);
        row.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(text(data.finisherBadge, 15, true, R.color.text_primary));
        texts.addView(text("賽事限定 · 只有這一天拿得到", 12, false, R.color.rarity_legendary));
        row.addView(texts);
        finishCard.addView(row, matchWrap(8));
        TextView rule = text(data.finisherNote, 13, false, R.color.text_secondary);
        rule.setLineSpacing(Ui.dp(this, 3), 1f);
        finishCard.addView(rule, matchWrap(10));
        if (finished) {
            String message = data.finishText != null ? data.finishText
                    : "完賽！" + data.divisions.get(division).name + " " + EventDemo.demoTime(data.divisions.get(division).name)
                    + "，已獲得「" + data.finisherBadge + "」限定徽章。";
            TextView ok = text(message, 13, false, R.color.status_verified_text);
            ok.setId(R.id.text_finished);
            ok.setBackgroundResource(R.drawable.bg_note_verified);
            int np = Ui.dp(this, 12);
            ok.setPadding(np, Ui.dp(this, 10), np, Ui.dp(this, 10));
            finishCard.addView(ok, matchWrap(10));
        }
        MaterialButton demo = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        demo.setId(R.id.btn_demo_finish);
        demo.setText(finished ? "重新示範" : "示範：模擬完賽");
        demo.setTextColor(Ui.color(this, R.color.forest));
        demo.setStrokeColorResource(R.color.moss);
        demo.setCornerRadius(Ui.dp(this, 18));
        demo.setTextSize(13);
        demo.setOnClickListener(v -> toggleFinish());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
        dlp.topMargin = Ui.dp(this, 10);
        finishCard.addView(demo, dlp);
    }

    private void toggleFinish() {
        if (!online) {
            data.finished = !data.finished;
            data.finishText = null;
            renderFinish();
            return;
        }
        if (sending) {
            return;
        }
        sending = true;
        boolean wasFinished = data.finished;
        long divisionId = data.divisions.get(division).id;
        ApiCalls.send(wasFinished ? api.unfinish(data.id) : api.finish(data.id, new FinishRequest(divisionId)), this,
                this::alive, result -> {
                    sending = false;
                    apply(result);
                    if (!wasFinished) {
                        ApiCalls.toast(this, "完賽點亮！好友動態也會看到");
                    }
                }, () -> sending = false);
    }
}

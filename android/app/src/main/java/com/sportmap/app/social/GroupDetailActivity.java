package com.sportmap.app.social;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.CommentView;
import com.sportmap.app.social.api.SocialModels.GroupDetail;
import com.sportmap.app.social.api.SocialModels.InfoRow;
import com.sportmap.app.social.api.SocialModels.MemberView;
import com.sportmap.app.social.api.SocialModels.TextRequest;

/**
 * 畫面 12 揪團詳情／報名（工作包 H，功能 #27）。用 EXTRA_ID 指定哪一團，資料來自後端 GET /api/groups/{id}。
 * 「報名參加」「取消報名」與留言都會存到資料庫；額滿時後端會拒絕。連不到後端時顯示示範資料，按鈕只在手機上模擬。
 *
 * Screen 12: group-up detail and sign-up (work package H, feature #27). EXTRA_ID selects the group; data comes
 * from GET /api/groups/{id}. Signing up, cancelling and comments are saved; the backend refuses a full group.
 * When the backend is unreachable the demo group is shown and buttons only act locally.
 */
public class GroupDetailActivity extends BaseActivity {

    /** 要開哪一團（揪團 id）/ Which group-up to open (its id) */
    public static final String EXTRA_ID = "group_id";

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private GroupDetail data = SocialDemo.groupDetail();
    private boolean online = false;
    private LinearLayout content;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_detail);
        content = findViewById(R.id.detail_content);
        findViewById(R.id.btn_join).setOnClickListener(v -> toggleJoin());
        findViewById(R.id.btn_share).setOnClickListener(v -> share());
        render();
        load(getIntent().getLongExtra(EXTRA_ID, 1));
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    private void load(long id) {
        ApiCalls.send(api.group(id), this, this::alive, result -> {
            data = result;
            online = true;
            render();
        }, () -> ApiCalls.offline(this));
    }

    // 報名／取消報名 / Sign up or cancel
    private void toggleJoin() {
        if (data.hostIsMe) {
            ApiCalls.toast(this, "你是發起人，不能取消報名");
            return;
        }
        if (!online) {
            // 示範模式：只在手機上切換 / Demo mode: toggle locally only
            if (data.joinedByMe) {
                data.members.removeIf(m -> m.me);
            } else {
                data.members.add(SocialDemo.member("我"));
            }
            data.joinedByMe = !data.joinedByMe;
            render();
            return;
        }
        boolean wasJoined = data.joinedByMe;
        ApiCalls.send(wasJoined ? api.leaveGroup(data.id) : api.joinGroup(data.id), this, this::alive, result -> {
            data = result;
            render();
            ApiCalls.toast(this, wasJoined ? "已取消報名" : "報名成功！發起人會收到通知");
        }, null);
    }

    // 用手機內建的分享（LINE、訊息等）/ Share through the phone's share sheet (LINE, messages, ...)
    private void share() {
        StringBuilder text = new StringBuilder("一起來參加「" + data.title + "」！\n");
        for (InfoRow row : data.rows) {
            if ("時間".equals(row.label) || "集合點".equals(row.label)) {
                text.append(row.label).append("：").append(row.value).append("\n");
            }
        }
        text.append("目前 ").append(data.members.size()).append(" / ").append(data.maxMembers).append(" 人 · 運動地圖 App");
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text.toString());
        startActivity(Intent.createChooser(send, "分享揪團"));
    }

    private void sendComment(EditText input) {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            ApiCalls.toast(this, "請先輸入留言");
            return;
        }
        if (!online) {
            data.comments.add(new CommentView(SocialDemo.member("我"), text, "剛剛"));
            render();
            return;
        }
        ApiCalls.send(api.commentGroup(data.id, new TextRequest(text)), this, this::alive, result -> {
            data = result;
            render();
        }, null);
    }

    private void render() {
        content.removeAllViews();

        // 運動 · 難度、標題、發起人 / Sport · level, title, host
        LinearLayout sport = new LinearLayout(this);
        sport.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(data.sportType));
        sport.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
        TextView sportText = text(Sports.label(data.sportType) + " · " + data.level + (online ? "" : " · 示範資料"),
                12, false, R.color.text_secondary);
        sportText.setPadding(Ui.dp(this, 6), 0, 0, 0);
        sport.addView(sportText);
        content.addView(sport);
        TextView title = text(data.title, 24, true, R.color.text_primary);
        title.setPadding(0, Ui.dp(this, 4), 0, 0);
        content.addView(title);
        LinearLayout host = new LinearLayout(this);
        host.setGravity(Gravity.CENTER_VERTICAL);
        host.setPadding(0, Ui.dp(this, 8), 0, 0);
        host.addView(Ui.avatar(this, data.host.name, ApiCalls.color(data.host.avatarColor), 28, 0));
        TextView hostText = text(data.host.name + " 發起 · 已帶團 " + data.hostGroupCount + " 次", 13, false, R.color.text_primary);
        hostText.setPadding(Ui.dp(this, 8), 0, 0, 0);
        host.addView(hostText);
        content.addView(host);

        // 資訊表 / Info table
        LinearLayout info = card();
        for (int i = 0; i < data.rows.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.addView(text(data.rows.get(i).label, 14, false, R.color.text_secondary), new LinearLayout.LayoutParams(Ui.dp(this, 72), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(text(data.rows.get(i).value, 14, false, R.color.text_primary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            info.addView(row);
            if (i < data.rows.size() - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(Ui.color(this, R.color.divider));
                info.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
            }
        }
        info.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        content.addView(info);

        // 參加成員 / Members
        int count = data.members.size();
        LinearLayout head = new LinearLayout(this);
        head.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));
        head.addView(text("參加成員", 15, true, R.color.text_primary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView countText = text(count + " / " + data.maxMembers + " 人", 13, false, R.color.text_secondary);
        countText.setId(R.id.text_member_count);
        head.addView(countText);
        content.addView(head);
        content.addView(FeedFragment.progressBar(this, count, data.maxMembers, false));
        ChipGroup avatars = new ChipGroup(this);
        avatars.setChipSpacingHorizontal(Ui.dp(this, 8));
        avatars.setChipSpacingVertical(Ui.dp(this, 8));
        for (MemberView m : data.members) {
            avatars.addView(member(m));
        }
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 10);
        content.addView(avatars, alp);

        // 注意事項（警告色）/ Notes (warning colors)
        if (data.notice != null && !data.notice.isEmpty()) {
            TextView note = text("注意事項：" + data.notice, 13, false, R.color.status_backfill_text);
            note.setBackgroundResource(R.drawable.bg_note_backfill);
            note.setLineSpacing(Ui.dp(this, 3), 1f);
            int p = Ui.dp(this, 12);
            note.setPadding(p, p, p, p);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = Ui.dp(this, 14);
            content.addView(note, nlp);
        }

        // 留言 / Comments
        TextView ch = text("留言 · " + data.comments.size(), 15, true, R.color.text_primary);
        ch.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 6));
        content.addView(ch);
        for (CommentView cv : data.comments) {
            content.addView(comment(cv.author.name, cv.body));
        }
        content.addView(commentBox());

        // 報名按鈕：未報名深綠、已報名淡綠框 / Join button: dark green, or outlined light green once joined
        MaterialButton join = findViewById(R.id.btn_join);
        boolean joined = data.joinedByMe;
        boolean full = count >= data.maxMembers;
        String label;
        if (data.hostIsMe) {
            label = "你是發起人";
        } else if (joined) {
            label = "已報名 · 取消報名";
        } else if (full) {
            label = "已額滿";
        } else {
            label = "報名參加";
        }
        join.setText(label);
        join.setEnabled(data.hostIsMe || joined || !full);
        join.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, joined || data.hostIsMe ? R.color.sage : R.color.forest_dark)));
        join.setTextColor(Ui.color(this, joined || data.hostIsMe ? R.color.forest_dark : R.color.text_on_dark));
        join.setStrokeColor(ColorStateList.valueOf(Ui.color(this, R.color.forest)));
        join.setStrokeWidth(joined || data.hostIsMe ? Ui.dp(this, 1) : 0);
    }

    // 留言輸入列 / Comment input row
    private View commentBox() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(this, 10);
        row.setPadding(p, Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        EditText input = new EditText(this);
        input.setHint("問問發起人…");
        input.setTextSize(14);
        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton send = (MaterialButton) LayoutInflater.from(this).inflate(R.layout.item_primary_button, row, false);
        send.setText("送出");
        send.setMinWidth(0);
        send.setMinimumWidth(0);
        send.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        send.setOnClickListener(v -> sendComment(input));
        row.addView(send, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        row.setLayoutParams(lp);
        return row;
    }

    private View member(MemberView m) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(Ui.avatar(this, m.name, ApiCalls.color(m.avatarColor), 40, m.me ? 0xFFB8862B : 0));
        TextView n = text(m.name, 11, false, R.color.text_primary);
        n.setGravity(Gravity.CENTER_HORIZONTAL);
        n.setPadding(0, Ui.dp(this, 4), 0, 0);
        col.addView(n);
        col.setMinimumWidth(Ui.dp(this, 48));
        return col;
    }

    private View comment(String who, String body) {
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(who + "  " + body);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, who.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = text("", 14, false, R.color.text_primary);
        t.setText(s);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return t;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        card.setLayoutParams(lp);
        return card;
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
}

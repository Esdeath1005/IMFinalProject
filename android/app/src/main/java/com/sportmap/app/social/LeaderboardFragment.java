package com.sportmap.app.social;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.LeaderboardView;
import com.sportmap.app.social.api.SocialModels.RankRow;

/**
 * 畫面 10 好友排行榜（工作包 H，功能 #26）：點亮地點／本週距離／本月距離，只算已驗證打卡。
 * 資料來自後端 GET /api/leaderboard（統計在後端用 SQL 算）；連不到後端時顯示示範資料。
 * 最下面的「示範打卡」按鈕是開會展示用：模擬一筆 GPS 打卡或手動補登，看排行榜怎麼變。
 *
 * Screen 10: friend leaderboard (work package H, feature #26): places lit / distance this week / this month,
 * counting verified check-ins only. Data comes from GET /api/leaderboard (aggregated in SQL on the backend);
 * demo data is shown when the backend is unreachable. The demo buttons at the bottom simulate a GPS check-in
 * or a manual back-fill during presentations.
 */
public class LeaderboardFragment extends Fragment {

    private static final String[] METRICS = {"點亮地點", "本週距離", "本月距離"};
    private static final String[] METRIC_KEYS = {"PLACES", "WEEK", "MONTH"};

    // 前三名外框：金、銀、銅；台座由深到淺 / Top-three rings: gold, silver, bronze; podium dark to light
    private static final int[] RINGS = {0xFFB8862B, 0xFF9AA0A6, 0xFFA86B3C};
    private static final int[] BLOCKS = {0xFF1F3B26, 0xFF2F5D3A, 0xFF4F7A58};
    private static final int[] BLOCK_HEIGHTS = {96, 72, 56};

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private LinearLayout list;
    private LinearLayout board;
    private int metric = 0;
    private boolean online = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.list);
        LinearLayout segment = new LinearLayout(requireContext());
        segment.setId(R.id.segment_metric);
        new SegmentGroup(segment, METRICS, 0, position -> {
            metric = position;
            if (online) {
                load();
            } else {
                render(SocialDemo.leaderboard(metric));
            }
        });
        list.addView(segment);
        board = new LinearLayout(requireContext());
        board.setOrientation(LinearLayout.VERTICAL);
        list.addView(board);
        list.addView(demoCard());
        render(SocialDemo.leaderboard(metric));
        load();
    }

    // 向後端拿排行榜 / Load the leaderboard from the backend
    private void load() {
        int asked = metric;
        ApiCalls.send(api.leaderboard(METRIC_KEYS[asked]), requireContext(), this::isAdded, result -> {
            online = true;
            if (asked == metric) {
                render(result);
            }
        }, () -> {
            online = false;
            ApiCalls.offline(requireContext());
        });
    }

    private void render(LeaderboardView data) {
        Context c = requireContext();
        board.removeAllViews();
        board.setAlpha(0f);
        board.animate().alpha(1f).setDuration(180).start();

        TextView note = text("好友圈 " + data.circleSize + " 人 · " + data.period + " · 只計算已驗證的打卡，補登不列入"
                + (online ? "" : " · 示範資料") + " · 點朋友看他的獎章", 12, false, R.color.text_secondary);
        note.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 6));
        board.addView(note);

        // 頒獎台：第 2、1、3 名 / Podium in the order 2nd, 1st, 3rd
        LinearLayout podium = new LinearLayout(c);
        podium.setGravity(Gravity.BOTTOM);
        podium.setPadding(0, Ui.dp(c, 6), 0, 0);
        for (int rank : new int[]{1, 0, 2}) {
            if (rank >= data.rows.size()) {
                continue;
            }
            podium.addView(podiumColumn(data.rows.get(rank), rank), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (rank != 2) {
                podium.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 10), 1));
            }
        }
        board.addView(podium);

        // 第 4 名以後 / Fourth place and below
        LinearLayout rest = new LinearLayout(c);
        rest.setOrientation(LinearLayout.VERTICAL);
        rest.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 6);
        rest.setPadding(p, p, p, p);
        for (int r = 3; r < data.rows.size(); r++) {
            rest.addView(restRow(data.rows.get(r)));
        }
        LinearLayout.LayoutParams restLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        restLp.topMargin = Ui.dp(c, 12);
        board.addView(rest, restLp);

        // 提示：還差多少超越前一名（後端算好）/ Tip: how much more to pass the next person (computed by the backend)
        TextView tipView = text(data.tip, 13, false, R.color.status_verified_text);
        tipView.setId(R.id.text_leader_tip);
        tipView.setBackgroundResource(R.drawable.bg_note_verified);
        int tp = Ui.dp(c, 12);
        tipView.setPadding(tp, tp, tp, tp);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = Ui.dp(c, 12);
        board.addView(tipView, tipLp);
    }

    private View podiumColumn(RankRow row, int rank) {
        Context c = requireContext();
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        String name = row.member.name;
        col.addView(Ui.avatar(c, name, ApiCalls.color(row.member.avatarColor), rank == 0 ? 64 : 52, RINGS[rank]));
        TextView n = text(name, 14, true, R.color.text_primary);
        n.setGravity(Gravity.CENTER_HORIZONTAL);
        n.setPadding(0, Ui.dp(c, 6), 0, 0);
        col.addView(n);
        TextView v = text(row.valueLabel, 13, false, R.color.text_primary);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(v);
        TextView block = text(String.valueOf(rank + 1), 20, true, R.color.text_on_dark);
        block.setGravity(Gravity.CENTER_HORIZONTAL);
        block.setPadding(0, Ui.dp(c, 8), 0, 0);
        float r = Ui.dp(c, 10);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(BLOCKS[rank]);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        block.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, BLOCK_HEIGHTS[rank]));
        lp.topMargin = Ui.dp(c, 6);
        col.addView(block, lp);
        col.setContentDescription("第 " + (rank + 1) + " 名 " + name + " " + row.valueLabel);
        openBadgesOnClick(col, row);
        return col;
    }

    // 自己那一列淡綠底加粗 / The current user's row is light green and bold
    private View restRow(RankRow data) {
        Context c = requireContext();
        String name = data.member.name;
        boolean me = data.member.me;
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(c, 8);
        row.setPadding(p, p, p, p);
        if (me) {
            row.setBackground(Ui.rounded(Ui.color(c, R.color.sage), Ui.dp(c, 10)));
        }
        TextView r = text(String.valueOf(data.rank), 15, true, R.color.text_secondary);
        row.addView(r, new LinearLayout.LayoutParams(Ui.dp(c, 26), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(Ui.avatar(c, name, ApiCalls.color(data.member.avatarColor), 36, 0));
        TextView n = text(name, 15, me, R.color.text_primary);
        n.setPadding(Ui.dp(c, 12), 0, 0, 0);
        row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(data.valueLabel, 15, true, R.color.text_primary));
        openBadgesOnClick(row, data);
        return row;
    }

    /*
     * 點朋友 → 朋友的獎章（畫面 35）。只有有帳號的朋友才有徽章；示範好友沒有帳號就提示一下。
     * Tap a friend → their badges (screen 35). Only friends with an account have badges.
     */
    private void openBadgesOnClick(View view, RankRow row) {
        if (row.member.me) {
            return;
        }
        view.setClickable(true);
        view.setTag("leader_row_" + row.member.name);
        view.setOnClickListener(v -> {
            if (row.member.username == null) {
                ApiCalls.toast(requireContext(), row.member.name + "是示範好友，沒有帳號，所以沒有徽章");
                return;
            }
            startActivity(new android.content.Intent(requireContext(), FriendBadgesActivity.class)
                    .putExtra(FriendBadgesActivity.EXTRA_USERNAME, row.member.username)
                    .putExtra(FriendBadgesActivity.EXTRA_NAME, row.member.name));
        });
    }

    /*
     * 示範打卡卡片（開會展示用）：第 3 份的打卡 API 完成後可以拿掉。
     * Demo check-in card for presentations; remove once share 3's check-in API exists.
     */
    private View demoCard() {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 14);
        card.setPadding(p, p, p, p);
        card.addView(text("示範：模擬一筆打卡", 15, true, R.color.text_primary));
        TextView sub = text("看排行榜怎麼變。GPS 打卡會列入；手動補登不會列入。", 12, false, R.color.text_secondary);
        sub.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 10));
        card.addView(sub);

        LinearLayout buttons = new LinearLayout(c);
        MaterialButton gps = (MaterialButton) LayoutInflater.from(c).inflate(R.layout.item_primary_button, buttons, false);
        gps.setText("GPS 打卡 10 km");
        gps.setOnClickListener(v -> demo(true));
        buttons.addView(gps, new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f));
        buttons.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        MaterialButton manual = new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        manual.setText("手動補登");
        manual.setTextColor(Ui.color(c, R.color.status_backfill_text));
        manual.setOnClickListener(v -> demo(false));
        buttons.addView(manual, new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f));
        card.addView(buttons);

        TextView reset = text("重設示範資料", 13, false, R.color.text_secondary);
        reset.setGravity(Gravity.CENTER_HORIZONTAL);
        reset.setPadding(0, Ui.dp(c, 12), 0, 0);
        reset.setOnClickListener(v -> {
            if (!online) {
                ApiCalls.toast(c, "需要連上後端才能示範");
                return;
            }
            ApiCalls.send(api.demoReset(), c, this::isAdded, r -> {
                ApiCalls.toast(c, r.message);
                load();
            }, null);
        });
        card.addView(reset);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 16);
        card.setLayoutParams(lp);
        return card;
    }

    private void demo(boolean verified) {
        Context c = requireContext();
        if (!online) {
            ApiCalls.toast(c, "需要連上後端才能示範");
            return;
        }
        ApiCalls.send(api.demoActivity(verified), c, this::isAdded, r -> {
            ApiCalls.toast(c, r.message);
            load();
        }, null);
    }

    private TextView text(String s, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(requireContext(), colorRes));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }
}

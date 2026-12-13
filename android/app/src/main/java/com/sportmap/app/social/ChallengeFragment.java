package com.sportmap.app.social;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.ChallengeView;
import com.sportmap.app.social.api.SocialModels.Contribution;

import java.util.List;

/**
 * 畫面 14 團體挑戰（工作包 H，功能 #26）：合力達標的主挑戰、成員貢獻、其他挑戰（可加入）。
 * 資料來自後端 GET /api/challenges：進度、成員貢獻、「照目前速度預計幾號達標」都是後端從已驗證的打卡即時算的。
 * 連不到後端時顯示示範資料。
 *
 * Screen 14: group challenges (work package H, feature #26): the main team goal, member contributions and other
 * challenges that can be joined. Data comes from GET /api/challenges; progress, contributions and the
 * finish-date forecast are computed live by the backend from verified check-ins. Demo data when offline.
 */
public class ChallengeFragment extends Fragment {

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private LinearLayout list;
    private List<ChallengeView> challenges = SocialDemo.challenges();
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
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        ApiCalls.send(api.challenges(), requireContext(), this::isAdded, result -> {
            challenges = result;
            online = true;
            render();
        }, () -> ApiCalls.offline(requireContext()));
    }

    private void render() {
        list.removeAllViews();
        boolean headingAdded = false;
        for (ChallengeView c : challenges) {
            if (c.featured) {
                list.addView(mainChallenge(c));
                list.addView(contributions(c));
            } else {
                if (!headingAdded) {
                    TextView heading = text("其他挑戰", 15, true, R.color.text_primary);
                    heading.setPadding(0, Ui.dp(requireContext(), 16), 0, 0);
                    list.addView(heading);
                    headingAdded = true;
                }
                list.addView(other(c));
            }
        }
    }

    // 主挑戰（深色卡）/ Main challenge (dark card)
    private View mainChallenge(ChallengeView ch) {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_dark_card);
        int p = Ui.dp(c, 16);
        card.setPadding(p, p, p, p);

        LinearLayout top = new LinearLayout(c);
        top.addView(light("合力達標 · " + ch.scopeLabel + " · " + ch.memberCount + " 人", 12, false, 0.9f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(light(ch.statusLabel, 12, false, 0.9f));
        card.addView(top);
        TextView title = light(ch.title, 20, true, 1f);
        title.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 12));
        card.addView(title);
        card.addView(FeedFragment.progressRow(c, (int) Math.round(ch.current), ch.target, true));
        if (ch.forecast != null) {
            TextView forecast = light(ch.forecast, 13, false, 0.9f);
            forecast.setPadding(0, Ui.dp(c, 10), 0, 0);
            card.addView(forecast);
        }

        if (ch.rewardName != null) {
            LinearLayout reward = new LinearLayout(c);
            reward.setGravity(Gravity.CENTER_VERTICAL);
            reward.setBackground(Ui.rounded(0x1FFFFDF8, Ui.dp(c, 12)));
            int rp = Ui.dp(c, 12);
            reward.setPadding(rp, Ui.dp(c, 10), rp, Ui.dp(c, 10));
            ImageView icon = new ImageView(c);
            icon.setImageResource(R.drawable.ic_team);
            icon.setBackgroundResource(R.drawable.bg_circle);
            Ui.tintBackground(icon, R.color.rarity_rare_bg);
            Ui.tint(icon, R.color.rarity_rare);
            int ip = Ui.dp(c, 9);
            icon.setPadding(ip, ip, ip, ip);
            reward.addView(icon, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(Ui.dp(c, 12), 0, 0, 0);
            texts.addView(light("達標後全員獲得", 12, false, 0.9f));
            texts.addView(light(ch.rewardName + (ch.rewardRarity == null ? "" : " · " + ch.rewardRarity), 15, true, 1f));
            reward.addView(texts);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Ui.dp(c, 12);
            card.addView(reward, rlp);
        }
        return card;
    }

    // 成員貢獻長條（單一顏色，自己那列淡綠底）/ Contribution bars (single color; own row highlighted)
    private View contributions(ChallengeView ch) {
        Context c = requireContext();
        LinearLayout card = cardBox();
        card.addView(text("成員貢獻", 15, true, R.color.text_primary));
        TextView sub = text("只計算已驗證的打卡；同一地點只算第一次", 12, false, R.color.text_secondary);
        sub.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 8));
        card.addView(sub);
        if (ch.contributions.isEmpty()) {
            card.addView(text("這個月還沒有人點亮地點", 13, false, R.color.text_secondary));
            return card;
        }
        int max = (int) Math.max(1, Math.round(ch.contributions.get(0).value));
        for (Contribution m : ch.contributions) {
            boolean me = m.member.me;
            int n = (int) Math.round(m.value);
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int p = Ui.dp(c, 6);
            row.setPadding(p, Ui.dp(c, 4), p, Ui.dp(c, 4));
            if (me) {
                row.setBackground(Ui.rounded(Ui.color(c, R.color.sage), Ui.dp(c, 8)));
            }
            row.addView(Ui.avatar(c, m.member.name, ApiCalls.color(m.member.avatarColor), 28, 0));
            TextView name = text(m.member.name, 13, me, R.color.text_primary);
            name.setPadding(Ui.dp(c, 8), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(Ui.dp(c, 52), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout track = new LinearLayout(c);
            View fill = new View(c);
            float r = Ui.dp(c, 4);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(Ui.color(c, R.color.forest));
            bg.setCornerRadii(new float[]{0, 0, r, r, r, r, 0, 0});
            fill.setBackground(bg);
            track.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(c, 12), n));
            track.addView(new View(c), new LinearLayout.LayoutParams(0, Ui.dp(c, 12), Math.max(0, max - n)));
            row.addView(track, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView count = text(String.valueOf(n), 13, true, R.color.text_primary);
            count.setGravity(Gravity.END);
            row.addView(count, new LinearLayout.LayoutParams(Ui.dp(c, 24), ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(row);
        }
        return card;
    }

    // 其他挑戰：已加入顯示進度條，還沒加入顯示「加入」/ Other challenges: progress once joined, otherwise 加入
    private View other(ChallengeView ch) {
        Context c = requireContext();
        LinearLayout card = cardBox();
        card.addView(headerRow(ch.scopeLabel + " · " + ch.memberCount + " 人", ch.statusLabel));
        card.addView(title(ch.title));
        if (ch.joined) {
            card.addView(FeedFragment.progressRow(c, (int) Math.round(ch.current), ch.target, false));
            if (ch.forecast != null) {
                TextView f = text(ch.forecast, 12, false, R.color.text_secondary);
                f.setPadding(0, Ui.dp(c, 6), 0, 0);
                card.addView(f);
            }
        } else {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(text(ch.pitch == null ? "一起完成這個挑戰" : ch.pitch, 13, false, R.color.text_secondary),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            MaterialButton join = (MaterialButton) LayoutInflater.from(c).inflate(R.layout.item_primary_button, row, false);
            join.setId(R.id.btn_join_challenge);
            join.setText("加入");
            ViewGroup.LayoutParams jlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 40));
            join.setMinHeight(Ui.dp(c, 40));
            join.setOnClickListener(v -> join(ch));
            row.addView(join, jlp);
            card.addView(row);
        }
        return card;
    }

    private void join(ChallengeView ch) {
        if (!online) {
            ch.joined = true;
            ch.memberCount++;
            render();
            return;
        }
        ApiCalls.send(api.joinChallenge(ch.id), requireContext(), this::isAdded, updated -> {
            for (int i = 0; i < challenges.size(); i++) {
                if (challenges.get(i).id == updated.id) {
                    challenges.set(i, updated);
                }
            }
            render();
            ApiCalls.toast(requireContext(), "已加入「" + updated.title + "」");
        }, null);
    }

    private LinearLayout headerRow(String left, String right) {
        LinearLayout row = new LinearLayout(requireContext());
        row.addView(text(left, 12, false, R.color.text_secondary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(right, 12, false, R.color.text_secondary));
        return row;
    }

    private TextView title(String s) {
        TextView t = text(s, 16, true, R.color.text_primary);
        t.setPadding(0, Ui.dp(requireContext(), 4), 0, Ui.dp(requireContext(), 8));
        return t;
    }

    private LinearLayout cardBox() {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 12);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView light(String s, int sp, boolean bold, float alpha) {
        TextView t = text(s, sp, bold, R.color.text_on_dark);
        t.setAlpha(alpha);
        return t;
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

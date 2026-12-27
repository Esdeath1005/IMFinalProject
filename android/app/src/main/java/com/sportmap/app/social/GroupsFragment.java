package com.sportmap.app.social;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.GroupSummary;

import java.util.List;

/**
 * 畫面 11 揪團列表（工作包 H，功能 #27）：發起揪團、依運動篩選、揪團卡片（點了看詳情）。
 * 資料來自後端 GET /api/groups?sport=（篩選在後端做）；連不到後端時顯示示範資料。
 *
 * Screen 11: group-up list (work package H, feature #27): create button, sport filter, cards that open the
 * detail. Data comes from GET /api/groups?sport= (filtered on the backend); demo data when offline.
 */
public class GroupsFragment extends Fragment {

    private final SocialApi api = ApiClient.create(SocialApi.class);
    private List<GroupSummary> groups = SocialDemo.groups(null);

    private LinearLayout cards;
    private String sportFilter = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Context c = requireContext();
        LinearLayout list = view.findViewById(R.id.list);

        MaterialButton create = (MaterialButton) LayoutInflater.from(c).inflate(R.layout.item_primary_button, list, false);
        create.setId(R.id.btn_create_group);
        create.setText("發起揪團");
        create.setIconResource(R.drawable.ic_plus);
        create.setOnClickListener(v -> startActivity(new Intent(c, GroupCreateActivity.class)));
        list.addView(create);

        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        ChipGroup chips = new ChipGroup(c);
        chips.setSingleSelection(true);
        chips.setSelectionRequired(true);
        chips.setSingleLine(true);
        chips.setChipSpacingHorizontal(Ui.dp(c, 8));
        addChip(chips, "全部", null, true);
        for (String sport : Sports.ORDER) {
            addChip(chips, Sports.label(sport), sport, false);
        }
        scroll.addView(chips);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollLp.topMargin = Ui.dp(c, 8);
        list.addView(scroll, scrollLp);

        cards = new LinearLayout(c);
        cards.setId(R.id.list_groups);
        cards.setOrientation(LinearLayout.VERTICAL);
        list.addView(cards);
        renderCards();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();   // 發起揪團或報名後回來會重新整理 / Refresh after creating or joining
    }

    // 向後端拿揪團（依目前的運動篩選）/ Load group-ups for the current sport filter
    private void load() {
        String asked = sportFilter;
        ApiCalls.send(api.groups(asked), requireContext(), this::isAdded, result -> {
            if (java.util.Objects.equals(asked, sportFilter)) {
                groups = result;
                renderCards();
            }
        }, () -> {
            ApiCalls.offline(requireContext());
            groups = SocialDemo.groups(sportFilter);
            renderCards();
        });
    }

    private void addChip(ChipGroup group, String label, String sport, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, group, false);
        chip.setText(label);
        chip.setChecked(checked);
        if (sport != null) {
            chip.setChipIconResource(R.drawable.bg_circle);
            chip.setChipIconTint(android.content.res.ColorStateList.valueOf(Ui.color(requireContext(), Sports.color(sport))));
            chip.setChipIconSize(Ui.dp(requireContext(), 8));
            chip.setChipIconVisible(true);
        }
        chip.setOnCheckedChangeListener((b, isChecked) -> {
            if (isChecked) {
                sportFilter = sport;
                groups = SocialDemo.groups(sport);   // 先顯示示範資料，後端回來再換 / Demo first, then the backend's
                renderCards();
                load();
            }
        });
        group.addView(chip);
    }

    private void renderCards() {
        cards.removeAllViews();
        for (GroupSummary g : groups) {
            cards.addView(card(g));
        }
        if (groups.isEmpty()) {
            TextView empty = small("這類運動還沒有揪團，按上面的「發起揪團」開一團吧！", R.color.text_secondary);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(requireContext(), 24), 0, 0);
            cards.addView(empty);
        }
    }

    private View card(GroupSummary g) {
        Context c = requireContext();
        int joined = (int) g.joined;
        int limit = g.maxMembers;
        boolean full = g.full;

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 14);
        card.setPadding(p, p, p, p);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> startActivity(new Intent(c, GroupDetailActivity.class)
                .putExtra(GroupDetailActivity.EXTRA_ID, g.id)));

        // 運動 · 難度 ＋ 狀態標籤 / Sport · level plus status tag
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(c);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(g.sportType));
        top.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8)));
        TextView sport = small(Sports.label(g.sportType) + " · " + g.level
                + (g.packCode == null ? "" : " · 主題包：" + FriendsDemo.packName(g.packCode)), R.color.text_secondary);
        sport.setPadding(Ui.dp(c, 6), 0, 0, 0);
        top.addView(sport, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String statusText = g.joinedByMe ? "已報名" : full ? "已額滿" : "報名中";
        TextView status = small(statusText, R.color.text_primary);
        if (full && !g.joinedByMe) {
            status.setBackgroundResource(R.drawable.bg_tag_sand);
            status.setTextColor(Ui.color(c, R.color.text_secondary));
        } else {
            Ui.verifyTag(status, true, statusText);
        }
        status.setPadding(Ui.dp(c, 8), Ui.dp(c, 2), Ui.dp(c, 8), Ui.dp(c, 2));
        top.addView(status);
        card.addView(top);

        TextView title = new TextView(c);
        title.setText(g.title);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Ui.color(c, R.color.text_primary));
        title.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(title);
        TextView when = small(g.when + " · " + g.meetingPoint, R.color.text_secondary);
        when.setTextSize(13);
        when.setPadding(0, Ui.dp(c, 4), 0, 0);
        card.addView(when);

        // 發起人＋人數進度 / Host and sign-up progress
        LinearLayout bottom = new LinearLayout(c);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, Ui.dp(c, 10), 0, 0);
        bottom.addView(Ui.avatar(c, g.host.name, ApiCalls.color(g.host.avatarColor), 28, 0));
        TextView host = small(g.host.name + " 發起", R.color.text_primary);
        host.setTextSize(13);
        host.setPadding(Ui.dp(c, 8), 0, 0, 0);
        bottom.addView(host, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout progress = FeedFragment.progressRow(c, joined, limit, false);
        bottom.addView(progress, new LinearLayout.LayoutParams(Ui.dp(c, 130), ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(bottom);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 12);
        card.setLayoutParams(lp);
        card.setContentDescription(g.title + "，" + statusText + "，" + joined + " / " + limit + " 人");
        return card;
    }

    private TextView small(String s, int colorRes) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(Ui.color(requireContext(), colorRes));
        return t;
    }
}

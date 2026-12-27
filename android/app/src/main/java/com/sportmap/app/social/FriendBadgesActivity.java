package com.sportmap.app.social;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.BadgeView;
import com.sportmap.app.social.api.SocialModels.FriendView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 畫面 35 朋友的獎章（第二輪，工作包 N3）：選一位朋友，看他已獲得的徽章，篩出「我還沒有」「我也有」；
 * 點一枚徽章看說明和我的進度，可以跳到徽章地圖看相關地點。
 * 朋友的徽章來自第 4 份的 GET /api/users/{username}/achievements，收到 403 就顯示「沒有公開徽章」；
 * 我的徽章來自 GET /api/achievements。連不到後端（或第 4 份的 API 還沒好）時顯示示範資料。
 *
 * Screen 35: a friend's badges (round 2, work package N3): pick a friend, see the badges they earned, filter to
 * "I don't have it" or "I have it too", and open a badge for its description, my progress and the badge map.
 * Friends' badges come from share 4's GET /api/users/{username}/achievements (403 → no public badges); mine from
 * GET /api/achievements. Demo data is shown when the backend, or share 4's API, is not there yet.
 */
public class FriendBadgesActivity extends SimplePageActivity {

    /** 朋友的使用者名稱 / The friend's user name */
    public static final String EXTRA_USERNAME = "username";
    /** 朋友的顯示名稱 / The friend's display name */
    public static final String EXTRA_NAME = "name";

    private static final String[] FILTERS = {"全部", "我還沒有", "我也有"};

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private List<FriendView> friends = FriendsDemo.friends();
    private String username;
    private String name;
    private List<BadgeView> theirs = new ArrayList<>();
    private Map<String, BadgeView> mine = new HashMap<>();
    private boolean hidden = false;        // 對方不公開徽章 / They hide their badges
    private boolean demo = true;           // 顯示的是示範資料 / Showing demo data
    private int filter = 0;
    private ChipGroup friendChips;
    private LinearLayout body;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("朋友的獎章");
        username = getIntent().getStringExtra(EXTRA_USERNAME);
        name = getIntent().getStringExtra(EXTRA_NAME);
        if (username == null) {
            username = friends.get(0).username;
            name = friends.get(0).name;
        }

        // 朋友切換 / Friend picker
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        friendChips = new ChipGroup(this);
        friendChips.setSingleSelection(true);
        friendChips.setSelectionRequired(true);
        friendChips.setSingleLine(true);
        scroll.addView(friendChips);
        content.addView(scroll);

        LinearLayout segment = new LinearLayout(this);
        segment.setTag("friend_badge_filter");
        new SegmentGroup(segment, FILTERS, 0, position -> {
            filter = position;
            render();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 8);
        content.addView(segment, slp);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        content.addView(body);

        renderFriends();
        showDemo();
        loadFriends();
        loadMine();
        loadTheirs();
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    // 朋友名單（只有有帳號的朋友才看得到徽章）/ Friends with an account; only they have badges
    private void loadFriends() {
        ApiCalls.sendWithStatus(api.friends(), this::alive, list -> {
            List<FriendView> withAccount = new ArrayList<>();
            for (FriendView f : list) {
                if (f.hasAccount && f.username != null) {
                    withAccount.add(f);
                }
            }
            if (!withAccount.isEmpty()) {
                friends = withAccount;
                renderFriends();
            }
        }, status -> { });
    }

    private void loadMine() {
        ApiCalls.sendWithStatus(api.myAchievements(), this::alive, a -> {
            mine.clear();
            for (BadgeView b : a.badges) {
                mine.put(b.code, b);
            }
            render();
        }, status -> { });
    }

    private void loadTheirs() {
        String asked = username;
        ApiCalls.sendWithStatus(api.userAchievements(asked), this::alive, a -> {
            if (!asked.equals(username)) {
                return;
            }
            theirs = new ArrayList<>();
            for (BadgeView b : a.badges) {
                if (b.earned) {
                    theirs.add(b);   // 只顯示對方已獲得的 / Only what they earned
                }
            }
            hidden = false;
            demo = false;
            render();
        }, status -> {
            if (!asked.equals(username)) {
                return;
            }
            if (status == 403) {
                // 對方在隱私設定把徽章改成只有自己看得到 / They set badges to private
                hidden = true;
                demo = false;
                theirs = new ArrayList<>();
                render();
            } else if (status == 0) {
                ApiCalls.offline(this);
            } else {
                // 第 4 份的「別人的徽章」API 還沒合併進來 / Share 4's API for others' badges is not merged yet
                ApiCalls.toast(this, "朋友徽章的 API（第 4 份）還沒好，先顯示示範資料");
            }
        });
    }

    private void showDemo() {
        demo = true;
        hidden = "bear_hike".equals(username);
        theirs = hidden ? new ArrayList<>() : FriendsDemo.friendBadges(username);
        if (mine.isEmpty()) {
            for (BadgeView b : FriendsDemo.myBadges()) {
                mine.put(b.code, b);
            }
        }
        render();
    }

    private void renderFriends() {
        friendChips.removeAllViews();
        for (FriendView f : friends) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip, friendChips, false);
            chip.setText(f.name);
            chip.setChecked(f.username != null && f.username.equals(username));
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked && !f.username.equals(username)) {
                    username = f.username;
                    name = f.name;
                    showDemo();
                    loadTheirs();
                }
            });
            friendChips.addView(chip);
        }
    }

    private void render() {
        body.removeAllViews();
        String who = name == null ? "朋友" : name;

        // 頭像、名字 / Avatar and name
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
        head.addView(Ui.avatar(this, who, colorOf(username), 52, 0));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(text(who + " 的徽章", 18, true, R.color.text_primary));
        texts.addView(text("@" + username + (demo ? " · 示範資料" : ""), 12, false, R.color.text_secondary));
        head.addView(texts);
        body.addView(head);

        if (hidden) {
            LinearLayout card = Rows.card(this);
            int p = Ui.dp(this, 16);
            card.setPadding(p, p, p, p);
            TextView t = text(who + "沒有公開徽章", 16, true, R.color.text_primary);
            t.setTag("friend_badges_hidden");
            card.addView(t);
            card.addView(text("對方在隱私設定把徽章改成只有自己看得到。", 13, false, R.color.text_secondary));
            body.addView(card);
            return;
        }

        // 已獲得／我也有／我還沒有 / Counts
        int both = 0;
        for (BadgeView b : theirs) {
            if (iHave(b)) {
                both++;
            }
        }
        LinearLayout stats = new LinearLayout(this);
        stats.addView(stat(who + "已獲得", String.valueOf(theirs.size())), weight());
        stats.addView(stat("我也有", String.valueOf(both)), weight());
        TextView missing = stat("我還沒有", String.valueOf(theirs.size() - both));
        missing.setTag("friend_badges_missing_count");
        stats.addView(missing, weight());
        body.addView(stats);

        // 徽章列表 / Badge list
        LinearLayout grid = Rows.card(this);
        grid.setTag("friend_badges_list");
        int shown = 0;
        for (BadgeView b : theirs) {
            boolean have = iHave(b);
            if ((filter == 1 && have) || (filter == 2 && !have)) {
                continue;
            }
            grid.addView(badgeRow(b, have));
            shown++;
        }
        if (shown == 0) {
            TextView none = text(filter == 1 ? "你已經有" + who + "全部的徽章了！" : "這裡還沒有徽章", 13, false,
                    R.color.text_secondary);
            none.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), 0, Ui.dp(this, 14));
            grid.addView(none);
        }
        body.addView(grid);
    }

    private boolean iHave(BadgeView b) {
        BadgeView m = mine.get(b.code);
        return m != null && m.earned;
    }

    private View badgeRow(BadgeView b, boolean have) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 12);
        row.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
        row.setClickable(true);
        row.setOnClickListener(v -> detail(b, have));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes(b.icon));
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Ui.color(this, rarityBg(b.rarityLabel)));
        icon.setBackground(ring);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.color(this, rarityInk(b.rarityLabel))));
        int ip = Ui.dp(this, 10);
        icon.setPadding(ip, ip, ip, ip);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        texts.addView(text(b.name, 15, true, R.color.text_primary));
        texts.addView(text(b.rarityLabel + " · " + b.description, 12, false, R.color.text_secondary));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tag = text(have ? "我也有" : "我還沒有", 12, true, have ? R.color.status_verified_text : R.color.forest);
        int tp = Ui.dp(this, 8);
        tag.setPadding(tp, Ui.dp(this, 3), tp, Ui.dp(this, 3));
        tag.setBackground(Ui.rounded(Ui.color(this, have ? R.color.sage : R.color.background), Ui.dp(this, 10)));
        row.addView(tag);
        return row;
    }

    // 徽章說明：他已獲得、我的進度、看地圖 / Badge detail: they earned it, my progress, open the map
    private void detail(BadgeView b, boolean have) {
        BadgeView m = mine.get(b.code);
        String my = have ? "已獲得" : m != null && m.target > 0 ? "進度 " + m.current + " / " + m.target : "還沒開始";
        String who = name == null ? "朋友" : name;
        new MaterialAlertDialogBuilder(this)
                .setTitle(b.name + "（" + b.rarityLabel + "）")
                .setMessage(b.description + "\n\n" + who + "：已獲得\n我：" + my)
                .setPositiveButton("在地圖上看哪些地點有關", (d, w) -> openBadgeMap(b))
                .setNegativeButton("關閉", null)
                .show();
    }

    /*
     * 徽章地圖（畫面 34）是第 2 份做的 map.BadgeMapActivity。還沒合併進來時用名稱找不到，就提示一下，不會閃退。
     * The badge map (screen 34) is share 2's map.BadgeMapActivity; if it is not merged yet, show a note instead.
     */
    private void openBadgeMap(BadgeView b) {
        try {
            Class<?> map = Class.forName("com.sportmap.app.map.BadgeMapActivity");
            startActivity(new Intent(this, map).putExtra("badge_code", b.code));
        } catch (ClassNotFoundException | android.content.ActivityNotFoundException e) {
            ApiCalls.toast(this, "徽章地圖由第 2 份製作中");
        }
    }

    private TextView stat(String label, String value) {
        TextView t = text(value + "\n" + label, 13, false, R.color.text_primary);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(this, 10);
        t.setPadding(p, p, p, p);
        return t;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3), 0);
        return lp;
    }

    private int colorOf(String user) {
        for (FriendView f : friends) {
            if (f.username != null && f.username.equals(user) && f.avatarColor != null) {
                return ApiCalls.color(f.avatarColor);
            }
        }
        return ApiCalls.color("#5E6658");
    }

    // 和成就頁相同的對照（AchievementsFragment.iconRes 只限同資料夾使用）/ Same mapping as the achievements screen
    static int iconRes(String key) {
        if (key == null) {
            return R.drawable.ic_star;
        }
        switch (key) {
            case "pin": return R.drawable.ic_pin_outline;
            case "mountain": return R.drawable.ic_mountain;
            case "snow": return R.drawable.ic_snow;
            case "moon": return R.drawable.ic_moon;
            case "bike": return R.drawable.ic_bike;
            case "wave": return R.drawable.ic_wave;
            case "sun": return R.drawable.ic_sun;
            case "run": return R.drawable.ic_run;
            case "flag": return R.drawable.ic_flag;
            case "target": return R.drawable.ic_target;
            case "route": return R.drawable.ic_route;
            default: return R.drawable.ic_star;
        }
    }

    static int rarityInk(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare;
            case "史詩": return R.color.rarity_epic;
            case "傳說": return R.color.rarity_legendary;
            default: return R.color.rarity_common;
        }
    }

    static int rarityBg(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare_bg;
            case "史詩": return R.color.rarity_epic_bg;
            case "傳說": return R.color.rarity_legendary_bg;
            default: return R.color.rarity_common_bg;
        }
    }
}

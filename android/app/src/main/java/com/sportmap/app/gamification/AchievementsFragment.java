package com.sportmap.app.gamification;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.gamification.GamificationModels.Badge;
import com.sportmap.app.gamification.GamificationModels.Stamp;
import com.sportmap.app.gamification.GamificationModels.Title;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 4 成就（工作包 G）：徽章、集章冊、稱號三個分頁。
 * 先顯示示範資料，再向後端查 GET /api/achievements、/api/stamps、/api/titles，查到就換成從打卡算出來的真資料。
 * 點已擁有的稱號會換上它（PUT /api/me/title）；點徽章會顯示怎麼拿到。
 *
 * Screen 4: achievements (work package G) with badges, stamp book and titles tabs.
 * Shows demo data first, then loads GET /api/achievements, /api/stamps and /api/titles, which are computed from
 * check-ins. Tapping an owned title equips it (PUT /api/me/title); tapping a badge shows how to earn it.
 */
public class AchievementsFragment extends Fragment {

    private LinearLayout content;
    private LinearLayout summary;
    private TextView currentTitle;
    private int tab;

    // 目前顯示的資料，一開始是示範資料 / Data on screen; starts as demo data
    private List<Badge> badges = demoBadges();
    private List<Stamp> stamps = demoStamps();
    private List<Title> titles = demoTitles();
    // 上方三格的數字；示範資料用 UI 原型的數字 / Summary-box numbers; the prototype's numbers for demo data
    private int badgeEarned = 14;
    private int badgeTotal = 60;
    private int stampDone = 6;
    private int stampTotal = 22;
    private int titleOwned = 4;
    private int titleTotal = 18;
    private boolean fromBackend;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_achievements, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        content = view.findViewById(R.id.content);
        summary = view.findViewById(R.id.row_summary);
        currentTitle = view.findViewById(R.id.text_current_title);
        showSummary();

        TabLayout tabs = view.findViewById(R.id.tabs);
        tabs.addTab(tabs.newTab().setText("徽章"));
        tabs.addTab(tabs.newTab().setText("集章冊"));
        tabs.addTab(tabs.newTab().setText("稱號"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab t) {
                tab = t.getPosition();
                showTab(true);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab t) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab t) {
            }
        });
        showTab(true);
        load();
    }

    // ===== 向後端查三種資料 / Load the three kinds of data from the backend =====
    private void load() {
        GamificationApi api = ApiClient.create(GamificationApi.class);
        api.achievements().enqueue(new Callback<GamificationModels.Achievements>() {
            @Override
            public void onResponse(@NonNull Call<GamificationModels.Achievements> call,
                                   @NonNull Response<GamificationModels.Achievements> response) {
                if (isAdded() && response.isSuccessful() && response.body() != null) {
                    applyAchievements(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<GamificationModels.Achievements> call, @NonNull Throwable t) {
                // 連不到後端：保留示範資料 / Backend unreachable: keep the demo data
            }
        });
        api.stamps().enqueue(new Callback<GamificationModels.Stamps>() {
            @Override
            public void onResponse(@NonNull Call<GamificationModels.Stamps> call,
                                   @NonNull Response<GamificationModels.Stamps> response) {
                if (isAdded() && response.isSuccessful() && response.body() != null) {
                    applyStamps(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<GamificationModels.Stamps> call, @NonNull Throwable t) {
            }
        });
        api.titles().enqueue(new Callback<GamificationModels.Titles>() {
            @Override
            public void onResponse(@NonNull Call<GamificationModels.Titles> call,
                                   @NonNull Response<GamificationModels.Titles> response) {
                if (isAdded() && response.isSuccessful() && response.body() != null) {
                    applyTitles(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<GamificationModels.Titles> call, @NonNull Throwable t) {
            }
        });
    }

    // 套用後端資料（測試也會直接呼叫）/ Apply backend data (tests call these directly)

    public void applyAchievements(GamificationModels.Achievements a) {
        badges = a.badges;
        badgeEarned = a.earned;
        badgeTotal = a.total;
        fromBackend = true;
        refresh(0);
    }

    public void applyStamps(GamificationModels.Stamps s) {
        stamps = s.stamps;
        stampDone = s.stamped;
        stampTotal = s.total;
        fromBackend = true;
        refresh(1);
    }

    public void applyTitles(GamificationModels.Titles t) {
        titles = t.titles;
        titleOwned = t.owned;
        titleTotal = t.total;
        fromBackend = true;
        refresh(2);
    }

    // 某個分頁的資料變了：更新上方統計，正在看那一頁就重畫 / Data of one tab changed: update the summary, redraw if shown
    private void refresh(int changedTab) {
        if (content == null) {
            return;
        }
        showSummary();
        if (tab == changedTab) {
            showTab(false);
        }
    }

    // 上方三格統計，第一格深色 / Three summary boxes, the first one dark
    private void showSummary() {
        summary.removeAllViews();
        // 上方「目前稱號 · ○○」跟著使用中的稱號 / The "current title" line follows the equipped title
        String equipped = null;
        for (Title t : titles) {
            if (t.equipped) {
                equipped = t.name;
            }
        }
        currentTitle.setText("目前稱號 · " + (equipped == null ? "還沒有稱號" : equipped));
        addSummary(summary, "徽章", String.valueOf(badgeEarned), "/ " + badgeTotal, true);
        addSummary(summary, "集章縣市", String.valueOf(stampDone), "/ " + stampTotal, false);
        addSummary(summary, "稱號", String.valueOf(titleOwned), "/ " + titleTotal, false);
    }

    private void addSummary(LinearLayout row, String label, String value, String total, boolean dark) {
        Context c = requireContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(dark ? R.drawable.bg_dark_card : R.drawable.bg_card);
        int pad = Ui.dp(c, 12);
        box.setPadding(pad, Ui.dp(c, 10), pad, Ui.dp(c, 10));
        TextView l = new TextView(c);
        l.setText(label);
        l.setTextSize(11);
        l.setTextColor(Ui.color(c, dark ? R.color.text_on_dark : R.color.text_secondary));
        TextView v = new TextView(c);
        v.setText(value + " " + total);
        v.setTextSize(18);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(Ui.color(c, dark ? R.color.text_on_dark : R.color.text_primary));
        box.addView(l);
        box.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (row.getChildCount() > 0) {
            lp.setMarginStart(Ui.dp(c, 8));
        }
        row.addView(box, lp);
    }

    private void showTab(boolean fade) {
        // 切換分頁時淡入 / Fade in when switching tabs
        if (fade) {
            content.setAlpha(0f);
            content.animate().alpha(1f).setDuration(180).start();
        }
        content.removeAllViews();
        if (tab == 0) {
            showBadges();
        } else if (tab == 1) {
            showStamps();
        } else {
            showTitles();
        }
    }

    // ===== 徽章 / Badges =====
    private void showBadges() {
        GridLayout grid = grid(3);
        Context c = requireContext();
        for (Badge b : badges) {
            View tile = LayoutInflater.from(c).inflate(R.layout.item_badge_tile, grid, false);
            int ink = rarityInk(b.rarityLabel);

            ImageView icon = tile.findViewById(R.id.image_icon);
            icon.setImageResource(iconRes(b.icon));
            Ui.tint(icon, ink);
            // 已獲得：實線圓框＋稀有度底色；未獲得：虛線圓框 / Earned: solid ring with tint; not yet: dashed ring
            icon.setBackground(ring(Ui.color(c, b.earned ? rarityBg(b.rarityLabel) : R.color.background),
                    Ui.color(c, ink), !b.earned));

            // 還沒獲得的徽章稍微淡一點（UI 原型 opacity 0.85）/ Badges not earned yet are slightly faded, as in the prototype
            tile.setAlpha(b.earned ? 1f : 0.85f);
            ((TextView) tile.findViewById(R.id.text_name)).setText(b.name);
            TextView rarityText = tile.findViewById(R.id.text_rarity);
            rarityText.setText(b.rarityLabel);
            rarityText.setTextColor(Ui.color(c, ink));
            ProgressBar progress = tile.findViewById(R.id.progress);
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.color(c, ink)));
            progress.setMax(Math.max(1, b.target));
            progress.setProgress(b.earned ? b.target : b.current);
            ((TextView) tile.findViewById(R.id.text_progress)).setText(b.earned ? "已獲得" : b.current + " / " + b.target);
            tile.setContentDescription(b.name + "，" + b.rarityLabel + "，" + (b.earned ? "已獲得" : b.current + " / " + b.target));
            // 點徽章：說明怎麼拿到 / Tap a badge: explain how to earn it
            tile.setOnClickListener(v -> Toast.makeText(c, badgeHint(b), Toast.LENGTH_LONG).show());
            addToGrid(grid, tile);
        }
        content.addView(grid);
    }

    static String badgeHint(Badge b) {
        StringBuilder s = new StringBuilder(b.name);
        if (b.description != null) {
            s.append("：").append(b.description);
        }
        if (b.earned && b.unlockedAt != null && b.unlockedAt.length() >= 10) {
            s.append("（").append(b.unlockedAt.substring(0, 10).replace('-', '/')).append(" 獲得）");
        } else if (!"普通".equals(b.rarityLabel)) {
            s.append("（補登的打卡不算）");
        }
        return s.toString();
    }

    // 後端的圖示代碼 → 圖示（徽章地圖也會用）/ Backend icon key to drawable (also used by the badge map)
    public static int iconRes(String key) {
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

    public static int rarityInk(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare;
            case "史詩": return R.color.rarity_epic;
            case "傳說": return R.color.rarity_legendary;
            default: return R.color.rarity_common;
        }
    }

    public static int rarityBg(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "稀有": return R.color.rarity_rare_bg;
            case "史詩": return R.color.rarity_epic_bg;
            case "傳說": return R.color.rarity_legendary_bg;
            default: return R.color.rarity_common_bg;
        }
    }

    // ===== 集章冊 / Stamp book =====
    private void showStamps() {
        TextView hint = new TextView(requireContext());
        hint.setText("在縣市內任一地點打卡，就能蓋上該縣市的章。");
        hint.setTextAppearance(R.style.TextAppearance_SportMap_Secondary);
        hint.setPadding(0, 0, 0, Ui.dp(requireContext(), 10));
        content.addView(hint);

        GridLayout grid = grid(4);
        float[] rotations = {-6f, 4f, -2f, 7f, -4f, 2f};
        Context c = requireContext();
        for (int i = 0; i < stamps.size(); i++) {
            Stamp st = stamps.get(i);
            boolean stamped = st.stamped;
            LinearLayout stamp = new LinearLayout(c);
            stamp.setOrientation(LinearLayout.VERTICAL);
            stamp.setGravity(Gravity.CENTER);
            stamp.setBackground(ring(Ui.color(c, stamped ? R.color.status_backfill_bg : R.color.background),
                    Ui.color(c, stamped ? R.color.status_backfill_dot : R.color.switch_off), !stamped));
            stamp.setRotation(stamped ? rotations[i % rotations.length] : 0f);
            TextView name = new TextView(c);
            name.setGravity(Gravity.CENTER);
            name.setText(st.label);
            name.setTextSize(14);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setTextColor(Ui.color(c, stamped ? R.color.status_backfill_text : R.color.text_secondary));
            stamp.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (stamped) {
                TextView d = new TextView(c);
                d.setGravity(Gravity.CENTER);
                d.setText(stampDate(st.stampedAt));
                d.setTextSize(10);
                d.setTextColor(Ui.color(c, R.color.status_backfill_text));
                stamp.addView(d, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (st.placeName != null) {
                    stamp.setOnClickListener(v -> Toast.makeText(c, st.label + "：" + stampDate(st.stampedAt)
                            + " 在" + st.placeName + "蓋章", Toast.LENGTH_SHORT).show());
                }
            }
            stamp.setContentDescription(st.label + (stamped ? "，已蓋章" : "，尚未蓋章"));
            addToGrid(grid, stamp);
            // 正方形：寬度算好後讓高度等於寬度 / Keep it square: height follows width
            stamp.post(() -> {
                ViewGroup.LayoutParams lp = stamp.getLayoutParams();
                lp.height = stamp.getWidth();
                stamp.setLayoutParams(lp);
            });
        }
        content.addView(grid);
    }

    /** 「2025-03-02T06:15:00」→「25.03」；示範資料本來就是「25.03」/ To yy.MM; demo data is already yy.MM */
    static String stampDate(String at) {
        if (at == null) {
            return "";
        }
        if (at.length() >= 7 && at.charAt(4) == '-') {
            return at.substring(2, 4) + "." + at.substring(5, 7);
        }
        return at;
    }

    // ===== 稱號 / Titles =====
    private void showTitles() {
        Context c = requireContext();
        for (Title t : titles) {
            View row = LayoutInflater.from(c).inflate(R.layout.item_title_row, content, false);
            boolean equipped = t.equipped;
            boolean locked = !t.owned;
            if (equipped) {
                row.setBackgroundResource(R.drawable.bg_card_selected);
            }
            TextView name = row.findViewById(R.id.text_name);
            name.setText(t.name);
            name.setTextColor(Ui.color(c, locked ? R.color.text_secondary : R.color.text_primary));
            // 還沒解鎖的顯示進度 / Locked titles show their progress
            String condition = t.condition;
            if (locked && t.target > 1) {
                condition += "（" + t.current + " / " + t.target + "）";
            }
            ((TextView) row.findViewById(R.id.text_condition)).setText(condition);
            TextView state = row.findViewById(R.id.text_state);
            String stateText = equipped ? "使用中" : (locked ? "未解鎖" : "已擁有");
            state.setText(stateText);
            if (equipped) {
                state.setBackgroundResource(R.drawable.bg_tag_verified);
                Ui.tintBackground(state, R.color.forest);
                state.setTextColor(Ui.color(c, R.color.text_on_dark));
            } else if (locked) {
                state.setBackgroundResource(R.drawable.bg_tag_sand);
                state.setTextColor(Ui.color(c, R.color.text_secondary));
            } else {
                Ui.verifyTag(state, true, stateText);
                // 點已擁有的稱號就換上 / Tap an owned title to equip it
                row.setOnClickListener(v -> equip(t));
            }
            content.addView(row);
        }
    }

    // 換稱號：有後端就存到後端，沒有就只改畫面 / Equip a title: saved on the backend when there is one
    private void equip(Title t) {
        Context c = requireContext();
        if (!fromBackend || t.code == null) {
            for (Title other : titles) {
                other.equipped = other == t;
            }
            showSummary();
            showTab(false);
            Toast.makeText(c, "已換上稱號「" + t.name + "」（示範資料）", Toast.LENGTH_SHORT).show();
            return;
        }
        ApiClient.create(GamificationApi.class).equip(new GamificationModels.EquipRequest(t.code))
                .enqueue(new Callback<GamificationModels.Titles>() {
                    @Override
                    public void onResponse(@NonNull Call<GamificationModels.Titles> call,
                                           @NonNull Response<GamificationModels.Titles> response) {
                        if (!isAdded()) {
                            return;
                        }
                        if (response.isSuccessful() && response.body() != null) {
                            applyTitles(response.body());
                            Toast.makeText(c, "已換上稱號「" + t.name + "」", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(c, "還沒有這個稱號", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<GamificationModels.Titles> call, @NonNull Throwable error) {
                        if (isAdded()) {
                            Toast.makeText(c, "連不到後端，稱號沒有換", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    // ===== 示範資料（連不到後端時顯示）/ Demo data, shown without a backend =====

    private static List<Badge> demoBadges() {
        List<Badge> list = new ArrayList<>();
        // 名稱、稀有度、圖示、目前進度、目標 / name, rarity, icon, current, target
        list.add(new Badge("初次點亮", "普通", "pin", 1, 1));
        list.add(new Badge("百岳初登", "稀有", "mountain", 1, 1));
        list.add(new Badge("雪季限定", "史詩", "snow", 1, 1));
        list.add(new Badge("夜行者", "普通", "moon", 1, 1));
        list.add(new Badge("北部制霸", "稀有", "star", 7, 10));
        list.add(new Badge("環島騎士", "傳說", "bike", 3, 10));
        list.add(new Badge("海洋之子", "稀有", "wave", 1, 5));
        list.add(new Badge("晨跑達人", "普通", "sun", 12, 20));
        list.add(new Badge("縣市旅人", "史詩", "pin", 6, 19));
        return list;
    }

    private static List<Stamp> demoStamps() {
        String[] counties = {"基隆", "台北", "新北", "桃園", "新竹市", "新竹縣", "苗栗", "台中", "彰化", "南投", "雲林",
                "嘉義市", "嘉義縣", "台南", "高雄", "屏東", "宜蘭", "花蓮", "台東", "澎湖", "金門", "連江"};
        // 已蓋章的縣市與日期 / Stamped counties and dates
        java.util.Map<String, String> got = new java.util.HashMap<>();
        got.put("台北", "25.03");
        got.put("新北", "25.08");
        got.put("台中", "26.01");
        got.put("南投", "26.01");
        got.put("花蓮", "25.10");
        got.put("宜蘭", "24.07");
        List<Stamp> list = new ArrayList<>();
        for (String county : counties) {
            list.add(new Stamp(county, got.get(county)));
        }
        return list;
    }

    private static List<Title> demoTitles() {
        List<Title> list = new ArrayList<>();
        list.add(new Title(null, "北台灣山友", "在北部登山點亮 5 個地點", true, true));
        list.add(new Title(null, "雪地行者", "雪季在 3000 m 以上打卡", true, false));
        list.add(new Title(null, "破曉跑者", "清晨 6 點前路跑打卡 10 次", true, false));
        list.add(new Title(null, "環島騎士", "自行車點亮東西部各 3 個地點", false, false));
        list.add(new Title(null, "南方海人", "在南部水上運動打卡 5 次", false, false));
        return list;
    }

    // ===== 共用 / Shared =====

    // 建立 N 欄的格子版面 / Create an N-column grid
    private GridLayout grid(int columns) {
        GridLayout grid = new GridLayout(requireContext());
        grid.setColumnCount(columns);
        grid.setUseDefaultMargins(false);
        return grid;
    }

    // 平均分配欄寬，格子間留 5dp / Equal column widths with 5dp gaps
    private void addToGrid(GridLayout grid, View child) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        int m = Ui.dp(requireContext(), 5);
        lp.setMargins(m, m, m, m);
        grid.addView(child, lp);
    }

    // 圓框：dashed=true 時是虛線（未取得）/ Circle ring; dashed when not earned yet
    private GradientDrawable ring(int fill, int stroke, boolean dashed) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        int w = Ui.dp(requireContext(), 2);
        if (dashed) {
            d.setStroke(w, stroke, Ui.dp(requireContext(), 4), Ui.dp(requireContext(), 3));
        } else {
            d.setStroke(w, stroke);
        }
        return d;
    }
}

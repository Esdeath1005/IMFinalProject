package com.sportmap.app.map;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.gamification.AchievementsFragment;
import com.sportmap.app.gamification.GamificationApi;
import com.sportmap.app.gamification.GamificationModels.Badge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 畫面 34 徽章地圖（工作包 C）：選一枚徽章，地圖只強調有關的地點。打勾 = 已算進徽章，加號 = 還可以去，小點 = 無關。
 * 哪些地點有關由後端計算（BadgePlacesApi，第 4 份）；拿不到時顯示 BadgeMapDemo 並標「示範資料」。
 * EXTRA_CODE 可以指定先選哪一枚。
 *
 * Screen 34: badge map (work package C). Pick a badge and the map highlights only the related places: check = counts,
 * plus = still to visit, small dot = unrelated. The backend decides which places relate (BadgePlacesApi, share 4);
 * without it BadgeMapDemo is shown, labeled 示範資料. EXTRA_CODE selects the badge to open with.
 */
public class BadgeMapActivity extends BaseActivity {

    public static final String EXTRA_CODE = "badge_code";

    private TaiwanMapView map;
    private List<Place> places = DemoData.places();
    private List<Badge> badges = BadgeMapDemo.badges();
    private boolean demo = true;
    // 使用者想看的徽章；後端回來時用它，避免先點的蓋掉後點的 / The badge the user wants, so a late answer cannot replace a newer choice
    private String wanted;
    private BadgePlacesApi.BadgePlaces shown;
    @Nullable
    private Place selected;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_badge_map);
        map = findViewById(R.id.badge_map_view);
        map.setOnPinClickListener(this::select);
        legend(R.id.legend_counted, 12, R.color.forest, false);
        legend(R.id.legend_candidate, 12, R.color.text_secondary, true);
        legend(R.id.legend_unrelated, 6, R.color.moss, false);
        findViewById(R.id.btn_view_badge_place).setOnClickListener(v -> openPlace());
        wanted = getIntent().getStringExtra(EXTRA_CODE);
        showBadge(BadgeMapDemo.places(wanted));
    }

    // 每次回到畫面都重新查，打完卡回來就會更新 / Reload on every return, so a new check-in shows
    @Override
    protected void onStart() {
        super.onStart();
        if (!Session.isSignedIn()) {
            return;   // 沒登入就看示範 / Signed out: keep the demo
        }
        Api.call(ApiClient.create(PlaceApi.class).listPlaces(), this, list -> {
            if (list != null && !list.isEmpty()) {
                showBackendPlaces(list);
            }
        }, e -> { });
        Api.call(ApiClient.create(GamificationApi.class).achievements(), this, body -> {
            if (body != null && body.badges != null && !body.badges.isEmpty()) {
                loadPlaces(codeIn(body.badges, wanted), body.badges);
            }
        }, e -> { });
    }

    /** 地點換成後端的，徽章不變（測試也會用）/ Switch to the backend's places, same badge (also used by tests) */
    void showBackendPlaces(List<Place> list) {
        places = list;
        showBadge(shown);
    }

    private static String codeIn(List<Badge> list, @Nullable String code) {
        for (Badge b : list) {
            if (b.code.equals(code)) {
                return code;
            }
        }
        return list.get(0).code;
    }

    // 查一枚徽章的地點；成功才把整個畫面換成後端的資料 / Load one badge's places; only then switch the screen to backend data
    private void loadPlaces(String code, List<Badge> all) {
        wanted = code;
        Api.call(ApiClient.create(BadgePlacesApi.class).places(code), this, body -> {
            if (body != null && body.places != null && code.equals(wanted)) {
                showBackend(all, body);
            }
        }, e -> {
            if (!demo && code.equals(wanted)) {
                wanted = shown.code;
                Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** 換成後端的資料（測試也會用）/ Switch to backend data (also used by tests) */
    public void showBackend(List<Badge> all, BadgePlacesApi.BadgePlaces data) {
        demo = false;
        badges = all;
        showBadge(data);
    }

    // 點徽章：示範模式直接換，否則問後端 / Tapping a badge: switch at once in demo mode, else ask the backend
    private void pick(Badge b) {
        selected = null;   // 換徽章（或再點一次）就取消選中的地點 / Picking a badge clears the selected place
        if (demo) {
            wanted = b.code;
            showBadge(BadgeMapDemo.places(b.code));
        } else {
            loadPlaces(b.code, badges);
        }
    }

    private void showBadge(BadgePlacesApi.BadgePlaces data) {
        boolean sameBadge = shown != null && shown.code.equals(data.code);
        long keep = sameBadge && selected != null ? selected.id : -1;
        shown = data;   // 不改 wanted：畫面先顯示別枚時，還是要查使用者想看的那枚 / wanted stays, so the requested badge is still loaded
        selected = null;
        findViewById(R.id.text_demo_label).setVisibility(demo ? View.VISIBLE : View.GONE);
        showChips();

        ((TextView) findViewById(R.id.text_badge_name)).setText(data.name);
        TextView rarity = findViewById(R.id.text_badge_rarity);
        rarity.setText(data.rarityLabel);
        rarity.setTextColor(Ui.color(this, AchievementsFragment.rarityInk(data.rarityLabel)));
        ((TextView) findViewById(R.id.text_badge_progress)).setText(data.earned ? "已獲得"
                : String.format(Locale.US, "%,d / %,d", data.current, data.target));
        ((TextView) findViewById(R.id.text_badge_description)).setText(data.description);
        ProgressBar progress = findViewById(R.id.progress_badge);
        progress.setMax(Math.max(1, data.target));
        progress.setProgress(data.earned ? progress.getMax() : data.current);

        List<Place> related = new ArrayList<>();
        List<Boolean> lit = new ArrayList<>();
        List<Place> others = new ArrayList<>();
        for (Place p : places) {
            BadgePlacesApi.Item item = itemFor(p.id);
            if (item == null) {
                others.add(p);
            } else {
                related.add(p);
                lit.add(item.lit);
                if (p.id == keep) {
                    selected = p;
                }
            }
        }
        map.setBadgePlaces(related, lit, others);
        map.setSelected(selected);
        showHint();
    }

    @Nullable
    private BadgePlacesApi.Item itemFor(long placeId) {
        for (BadgePlacesApi.Item item : shown.places) {
            if (item.placeId == placeId) {
                return item;
            }
        }
        return null;
    }

    private void showChips() {
        LinearLayout row = findViewById(R.id.row_badge_chips);
        row.removeAllViews();
        for (Badge b : badges) {
            boolean on = b.code.equals(shown.code);
            int ink = Ui.color(this, AchievementsFragment.rarityInk(b.rarityLabel));

            LinearLayout chip = new LinearLayout(this);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 14), 0);
            GradientDrawable bg = Ui.rounded(Ui.color(this, R.color.surface), Ui.dp(this, 22));
            bg.setStroke(Ui.dp(this, on ? 2 : 1), Ui.color(this, on ? R.color.forest_dark : R.color.border));
            chip.setBackground(bg);
            chip.setSelected(on);
            chip.setOnClickListener(v -> pick(b));

            ImageView icon = new ImageView(this);
            icon.setImageResource(AchievementsFragment.iconRes(b.icon));
            Ui.tint(icon, AchievementsFragment.rarityInk(b.rarityLabel));
            int pad = Ui.dp(this, 7);
            icon.setPadding(pad, pad, pad, pad);
            // 已獲得：實線＋底色；未獲得：虛線 / Earned: solid ring with tint; not yet: dashed ring
            GradientDrawable ring = Ui.rounded(Ui.color(this, b.earned ? AchievementsFragment.rarityBg(b.rarityLabel)
                    : R.color.background), Ui.dp(this, 16));
            if (b.earned) {
                ring.setStroke(Ui.dp(this, 2), ink);
            } else {
                ring.setStroke(Ui.dp(this, 2), ink, Ui.dp(this, 4), Ui.dp(this, 3));
            }
            icon.setBackground(ring);
            chip.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));

            TextView name = new TextView(this);
            name.setText(b.name);
            name.setTextSize(13);
            name.setTextColor(Ui.color(this, R.color.text_primary));
            name.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.setMarginStart(Ui.dp(this, 8));
            chip.addView(name, nlp);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
            lp.setMarginEnd(Ui.dp(this, 8));
            row.addView(chip, lp);
        }
    }

    private void select(Place p) {
        selected = p;
        showHint();
    }

    // 下方卡片：選了地點就介紹地點，否則說明還差多少 / Bottom card: the selected place, else what is still missing
    private void showHint() {
        String title;
        String text;
        if (selected != null) {
            BadgePlacesApi.Item item = itemFor(selected.id);
            title = selected.name;
            text = selected.county + " · " + Sports.label(selected.sportType)
                    + (selected.elevationM != null ? String.format(Locale.US, " · %,d m", selected.elevationM) : "")
                    + " · " + (item != null && item.lit ? "已算進「" + shown.name + "」"
                    : shown.earned ? "還可以去" : "去這裡會前進一步");
        } else if (shown.earned) {
            title = "這枚徽章已經拿到了";
            text = shown.anyPlace ? "任何地點都可以，重點是徽章的條件。" : "地圖上打勾的就是幫你拿到它的地點。";
        } else {
            int left = Math.max(0, shown.target - shown.current);
            title = "個地點".equals(shown.unit) ? "再去 " + left + " 個地點就能拿到"
                    : String.format(Locale.US, "還差 %,d%s就能拿到", left, shown.unit == null ? " " : " " + shown.unit);
            int open = 0;
            for (BadgePlacesApi.Item item : shown.places) {
                open += item.lit ? 0 : 1;
            }
            text = shown.anyPlace ? "任何地點都可以，重點是徽章的條件。"
                    : open == 0 ? "有關的地點都去過了，再去一次也算。"
                    : "地圖上還有 " + open + " 個地點可以選，點「＋」看是哪裡。";
        }
        ((TextView) findViewById(R.id.text_hint_title)).setText(title);
        ((TextView) findViewById(R.id.text_hint)).setText(text);
        findViewById(R.id.btn_view_badge_place).setVisibility(selected != null ? View.VISIBLE : View.GONE);
    }

    private void openPlace() {
        if (selected == null) {
            return;
        }
        startActivity(new Intent(this, PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_ID, selected.id)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, selected.name)
                .putExtra(PlaceDetailActivity.EXTRA_COUNTY, selected.county)
                .putExtra(PlaceDetailActivity.EXTRA_SPORT, selected.sportType)
                .putExtra(PlaceDetailActivity.EXTRA_LIT, MapFragment.isLitNow(selected)));
    }

    private void legend(int id, int sizeDp, int colorRes, boolean hollow) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Ui.color(this, hollow ? R.color.surface : colorRes));
        if (hollow) {
            dot.setStroke(Ui.dp(this, 2), Ui.color(this, colorRes));
        }
        dot.setSize(Ui.dp(this, sizeDp), Ui.dp(this, sizeDp));
        ((TextView) findViewById(id)).setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
    }
}

package com.sportmap.app.map;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInActivity;
import com.sportmap.app.checkin.CheckInApi;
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
import com.sportmap.app.gamification.GamificationModels;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 2 地點詳情（工作包 C）。
 * 先用地圖傳來的資料和示範資料立刻顯示，再向後端 GET /api/places/{id} 拿海拔、距離、難度並更新畫面；
 * 連不到後端就維持示範資料。今日天氣來自 GET /api/weather（中央氣象署鄉鎮預報；沒有授權碼時顯示「—」）。
 * 造訪紀錄來自 GET /api/checkins（第 3 份）；「加入願望」用 /api/wishes（第 3 份，WishSheet）；徽章來自
 * GET /api/achievements/for-place/{id}（第 4 份）。沒登入或拿不到時顯示示範資料並標示。
 *
 * Screen 2: place detail (work package C).
 * Shows the map's data and demo details at once, then loads elevation, distance and difficulty from
 * GET /api/places/{id}; keeps the demo details if the backend is unreachable. Today's weather comes from
 * GET /api/weather (CWA township forecast; the demo value stays without a key). Visits come from GET /api/checkins
 * (share 3), the wish button uses /api/wishes (share 3, WishSheet) and badges come from
 * GET /api/achievements/for-place/{id} (share 4). Signed out or without an answer, labeled demo data is shown.
 */
public class PlaceDetailActivity extends BaseActivity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_COUNTY = "county";
    public static final String EXTRA_SPORT = "sport";
    public static final String EXTRA_LIT = "lit";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_place_detail);

        Intent intent = getIntent();
        String name = valueOr(intent.getStringExtra(EXTRA_NAME), "合歡山主峰");
        // 只給名稱時（例如從日誌打開），用名稱找地點，不要預設成第 1 個地點
        // With only a name (e.g. from a journal), find the place by name instead of defaulting to place 1
        Place byName = intent.hasExtra(EXTRA_ID) ? null : findByName(name);
        String county = valueOr(intent.getStringExtra(EXTRA_COUNTY), byName != null ? byName.county : "南投縣");
        String sport = valueOr(intent.getStringExtra(EXTRA_SPORT), byName != null ? byName.sportType : "HIKE");
        boolean lit = intent.getBooleanExtra(EXTRA_LIT, true);

        long id = intent.hasExtra(EXTRA_ID) ? intent.getLongExtra(EXTRA_ID, 1) : (byName != null ? byName.id : -1);

        // 先用地圖傳來的資料，加上同 id 的示範資料 / Start with the map's data plus the demo details for this id
        Place start = DemoData.place(id);
        if (start == null || !name.equals(start.name)) {
            start = new Place();
            start.id = id;
        }
        start.name = name;
        start.county = county;
        start.sportType = sport;
        showDetails(start);
        if (id > 0) {
            loadDetails(id);
            loadWeather(id);
        }
        placeId = id;
        placeName = name;
        showLitTag(lit);
        if (Session.isSignedIn()) {
            showVisits(new ArrayList<>(), lit);   // 真的紀錄在 onStart 載入 / Real visits load in onStart
        } else {
            showDemoVisits(lit);
        }
        showBadges(BadgeMapDemo.forPlace(id), true);
        findViewById(R.id.link_badge_map).setOnClickListener(v ->
                startActivity(new Intent(this, BadgeMapActivity.class).putExtra(BadgeMapActivity.EXTRA_CODE, firstBadge)));
        wish = new WishSheet(this, findViewById(R.id.btn_wish), id, name);

        findViewById(R.id.btn_check_in).setOnClickListener(v ->
                startActivity(new Intent(this, CheckInActivity.class).putExtra(CheckInActivity.EXTRA_PLACE_NAME, name)));
        // 規劃這個地點的行程 / Plan a trip to this place
        findViewById(R.id.btn_plan_trip).setOnClickListener(v ->
                startActivity(new Intent(this, com.sportmap.app.trip.TripPlanActivity.class)
                        .putExtra(com.sportmap.app.trip.TripPlanActivity.EXTRA_PLACE_ID, placeId)));
    }

    private long placeId;        // 不知道是哪個地點時是 -1 / -1 when the place is unknown
    private String placeName;
    private String firstBadge;   // 「在地圖上看」先打開這一枚 / The badge the map link opens
    private WishSheet wish;

    // 每次回到畫面都重新查，打完卡回來就會多一筆 / Reload on every return, so a new check-in shows
    @Override
    protected void onStart() {
        super.onStart();
        if (!Session.isSignedIn()) {
            return;
        }
        Api.call(ApiClient.create(VisitsApi.class).checkIns(), this, all -> {
            List<CheckInApi.Entry> here = new ArrayList<>();
            for (CheckInApi.Entry e : all == null ? new ArrayList<CheckInApi.Entry>() : all) {
                // 只知道名稱時（例如從日誌打開後台新增的地點）用名稱比對 / With only a name (e.g. a place added in the back office), match by name
                if (placeId > 0 ? e.placeId == placeId : placeName.equals(e.placeName)) {
                    here.add(e);
                }
            }
            showLitTag(!here.isEmpty());
            showVisits(here, false);
            if (placeId <= 0 && !here.isEmpty()) {
                foundPlace(here.get(0).placeId);
            }
        }, e -> {
            ((TextView) findViewById(R.id.text_visits_title)).setText("造訪紀錄");
            clearVisits();
            addVisit("讀不到造訪紀錄", e.message, true, "").setVisibility(View.GONE);
        });
        if (placeId > 0) {
            loadBadgesAndWish();
        }
    }

    // 從打卡紀錄知道是哪個地點了，補上詳細資料、天氣、徽章和願望 / The check-ins tell which place it is: load the rest
    private void foundPlace(long id) {
        placeId = id;
        loadDetails(id);
        loadWeather(id);
        wish = new WishSheet(this, findViewById(R.id.btn_wish), id, placeName);
        loadBadgesAndWish();
    }

    private void loadBadgesAndWish() {
        Api.call(ApiClient.create(BadgePlacesApi.class).forPlace(placeId), this, body -> {
            if (body != null && body.badges != null) {
                showBadges(body.badges, false);
            }
        }, e -> { });   // 第 4 份還沒好（404）就維持示範 / Keep the demo until share 4 builds it (404)
        wish.load();
    }

    private void showLitTag(boolean lit) {
        TextView litTag = findViewById(R.id.text_lit_tag);
        if (lit) {
            // 與原型相同：深綠底、白字、打勾 / Same as the prototype: dark green, white text, check mark
            litTag.setText("已點亮");
            litTag.setBackgroundResource(R.drawable.bg_tag_verified);
            Ui.tintBackground(litTag, R.color.forest_dark);
            litTag.setTextColor(Ui.color(this, R.color.text_on_dark));
            litTag.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_small, 0, 0, 0);
            litTag.setCompoundDrawablePadding(Ui.dp(this, 6));
        } else {
            litTag.setText("尚未造訪");
            litTag.setBackgroundResource(R.drawable.bg_tag_sand);
            litTag.setBackgroundTintList(null);
            litTag.setTextColor(Ui.color(this, R.color.text_primary));
            litTag.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
        }
    }

    private void showDemoVisits(boolean lit) {
        if (!lit) {
            showVisits(new ArrayList<>(), false);
            return;
        }
        clearVisits();
        ((TextView) findViewById(R.id.text_visits_title)).setText("造訪紀錄 · 3 次（示範資料）");
        addVisit("2026/01/18", "雪季登頂，拍了 12 張照片", true, "GPS 已驗證");
        addVisit("2025/10/05", "和登山社一起，日出", true, "GPS 已驗證");
        addVisit("2024/07/12", "用舊照片補登", false, "補登");
    }

    /**
     * 顯示我在這裡的打卡，新的在前（測試也會用）。loading = 知道來過，但紀錄還沒載入。
     * Shows my check-ins here, newest first (also used by tests). loading = known to be visited, records not loaded yet.
     */
    public void showVisits(List<CheckInApi.Entry> visits, boolean loading) {
        clearVisits();
        TextView title = findViewById(R.id.text_visits_title);
        if (visits.isEmpty()) {
            title.setText(loading ? "造訪紀錄" : "造訪紀錄 · 0 次");
            View tag = addVisit(loading ? "讀取中…" : "還沒來過", loading ? "" : "打卡後就會點亮這個地點", true, "未點亮");
            tag.setVisibility(loading ? View.GONE : View.VISIBLE);
            return;
        }
        title.setText("造訪紀錄 · " + visits.size() + " 次");
        for (CheckInApi.Entry e : visits) {
            String note = e.journalTitle != null && !e.journalTitle.isEmpty() ? e.journalTitle : "第 " + e.visitNumber + " 次造訪";
            String tag = !e.verified ? "補登" : "PHOTO".equals(e.method) ? "照片已驗證" : "GPS 已驗證";
            String date = e.checkedInAt != null && e.checkedInAt.length() >= 10 ? e.checkedInAt.substring(0, 10).replace('-', '/') : "";
            addVisit(date, note, e.verified, tag);
        }
    }

    private void clearVisits() {
        ((LinearLayout) findViewById(R.id.list_visits)).removeAllViews();
    }

    /** 顯示最多 2 枚徽章（測試也會用）/ Shows up to 2 badges (also used by tests) */
    public void showBadges(List<GamificationModels.Badge> badges, boolean demo) {
        findViewById(R.id.text_badges_demo).setVisibility(demo ? View.VISIBLE : View.INVISIBLE);
        LinearLayout row = findViewById(R.id.row_badges);
        row.removeAllViews();
        firstBadge = badges.isEmpty() ? null : badges.get(0).code;
        for (int i = 0; i < Math.min(2, badges.size()); i++) {
            GamificationModels.Badge b = badges.get(i);
            String state = b.earned ? "已獲得" : String.format(Locale.US, "%,d / %,d", b.current, b.target);
            addBadge(b.name, b.rarityLabel + " · " + state, AchievementsFragment.iconRes(b.icon),
                    AchievementsFragment.rarityInk(b.rarityLabel), AchievementsFragment.rarityBg(b.rarityLabel));
        }
    }

    // 有真的預報才顯示，不放假的數字 / Shown only when there is a real forecast; never a made-up value
    private String todayWeather = "—";
    private Place shownPlace;

    // 接下來 24 小時的第一筆預報 / The first entry of the next 24 hours
    private void loadWeather(long id) {
        ApiClient.create(com.sportmap.app.trip.WeatherApi.class).forecast(id, null)
                .enqueue(new Callback<com.sportmap.app.trip.Weather>() {
                    @Override
                    public void onResponse(@NonNull Call<com.sportmap.app.trip.Weather> call,
                                           @NonNull Response<com.sportmap.app.trip.Weather> response) {
                        com.sportmap.app.trip.Weather w = response.body();
                        if (isFinishing() || w == null || w.demo || w.hours.isEmpty()) {
                            return;   // 沒有真的預報 / No real forecast
                        }
                        com.sportmap.app.trip.Weather.Hour now = w.hours.get(0);
                        todayWeather = (now.temperature != null ? now.temperature + "°C " : "")
                                + (now.weather != null ? now.weather : "");
                        showDetails(shownPlace);
                    }

                    @Override
                    public void onFailure(@NonNull Call<com.sportmap.app.trip.Weather> call, @NonNull Throwable t) {
                        // 連不到後端：維持「—」/ Backend unreachable: keep the dash
                    }
                });
    }

    // 向後端拿這個地點的詳細資料 / Load this place's details from the backend
    private void loadDetails(long id) {
        ApiClient.create(PlaceApi.class).getPlace(id).enqueue(new Callback<Place>() {
            @Override
            public void onResponse(@NonNull Call<Place> call, @NonNull Response<Place> response) {
                if (!isFinishing() && response.isSuccessful() && response.body() != null) {
                    showDetails(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<Place> call, @NonNull Throwable t) {
                // 連不到後端：保留示範資料，地圖頁已經提示過 / Backend unreachable: keep the demo details; the map already said so
            }
        });
    }

    // 標題與「海拔、步道、難度、天氣」四格 / Title and the elevation, route, difficulty and weather boxes
    private void showDetails(Place p) {
        shownPlace = p;
        ((TextView) findViewById(R.id.text_name)).setText(p.name);
        StringBuilder subtitle = new StringBuilder(p.county);
        if (p.township != null) {
            subtitle.append(" · ").append(p.township);
        }
        subtitle.append(" · ").append(Sports.label(p.sportType));
        if (p.baiyueRank != null) {
            subtitle.append(" · 百岳 #").append(p.baiyueRank);
        }
        ((TextView) findViewById(R.id.text_subtitle)).setText(subtitle);

        ((LinearLayout) findViewById(R.id.row_stats)).removeAllViews();
        if (p.elevationM != null) {
            addStat("海拔", String.format(Locale.US, "%,d m", p.elevationM));
        }
        if (p.distanceKm != null) {
            addStat("HIKE".equals(p.sportType) ? "步道" : "路線", formatKm(p.distanceKm));
        }
        if (p.difficulty != null) {
            addStat("難度", p.difficulty);
        }
        // 天氣：後端有中央氣象署資料才有數字 / Weather: a value only when the backend has the CWA forecast
        addStat("今日天氣", todayWeather);
    }

    // 30.0 顯示成「30 km」，2.2 顯示成「2.2 km」/ Show 30.0 as "30 km" and 2.2 as "2.2 km"
    static String formatKm(double km) {
        if (km == Math.rint(km)) {
            return String.format(Locale.US, "%d km", (long) km);
        }
        return String.format(Locale.US, "%.1f km", km);
    }

    /** 依名稱找示範地點，找不到回 null / Find a demo place by name, or null */
    @Nullable
    static Place findByName(String name) {
        for (Place p : DemoData.places()) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }

    private static String valueOr(String value, String fallback) {
        return value != null ? value : fallback;
    }

    private void addStat(String label, String value) {
        LinearLayout row = findViewById(R.id.row_stats);
        View box = LayoutInflater.from(this).inflate(R.layout.item_stat_box, row, false);
        ((TextView) box.findViewById(R.id.text_label)).setText(label);
        ((TextView) box.findViewById(R.id.text_value)).setText(value);
        spaced(row, box);
    }

    // 回傳右邊的標籤，需要時可以藏起來 / Returns the tag on the right so it can be hidden
    private View addVisit(String date, String note, boolean verified, String tag) {
        LinearLayout list = findViewById(R.id.list_visits);
        View item = LayoutInflater.from(this).inflate(R.layout.item_visit, list, false);
        ((TextView) item.findViewById(R.id.text_date)).setText(date);
        ((TextView) item.findViewById(R.id.text_note)).setText(note);
        Ui.verifyTag(item.findViewById(R.id.text_tag), verified, tag);
        Ui.tintBackground(item.findViewById(R.id.dot), verified ? R.color.forest : R.color.status_backfill_dot);
        list.addView(item);
        return item.findViewById(R.id.text_tag);
    }

    private void addBadge(String name, String rarity, int icon, int ink, int tint) {
        LinearLayout row = findViewById(R.id.row_badges);
        View card = LayoutInflater.from(this).inflate(R.layout.item_badge_card, row, false);
        ImageView image = card.findViewById(R.id.image_icon);
        image.setImageResource(icon);
        Ui.tint(image, ink);
        Ui.tintBackground(image, tint);
        ((TextView) card.findViewById(R.id.text_name)).setText(name);
        TextView rarityText = card.findViewById(R.id.text_rarity);
        rarityText.setText(rarity);
        rarityText.setTextColor(Ui.color(this, ink));
        spaced(row, card);
    }

    // 同一列的格子之間留 8dp / 8dp gap between items in a row
    private void spaced(LinearLayout row, View child) {
        if (row.getChildCount() > 0) {
            ((ViewGroup.MarginLayoutParams) child.getLayoutParams()).setMarginStart(Ui.dp(this, 8));
        }
        row.addView(child);
    }
}

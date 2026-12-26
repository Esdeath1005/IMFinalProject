package com.sportmap.app.trip;

import android.content.res.ColorStateList;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.GroupCreateActivity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 27 規劃行程（工作包 I）：路線、時間（自動算預計下山時間）、天氣、裝備清單、同行人、緊急聯絡人。
 * 從地點詳情按「規劃行程」會帶入那個地點（EXTRA_PLACE_ID），沒帶就是合歡山主峰。
 * 預估時間依運動不同（見 estimateMinutes，後端 TripTimes 用同一套公式）；地點沒有距離、爬升資料時讓使用者自己填。
 * 「儲存行程」第一次 POST /api/trips 新增，之後（或從 EXTRA_TRIP_ID 打開的已存行程）PUT 更新同一筆。
 * 天氣來自 GET /api/weather；裝備清單項目、好友名單目前是示範資料（好友等第 5 份）。
 *
 * Screen 27: trip planning (work package I): route, time (return time calculated automatically), weather,
 * gear checklist, companions and an emergency contact. Opened from a place detail it plans that place
 * (EXTRA_PLACE_ID), otherwise Hehuan main peak. The estimate depends on the sport (see estimateMinutes; the
 * backend TripTimes uses the same formulas); the user fills in distance or climb the place has no data for.
 * "Save" POSTs to /api/trips the first time, then (or for a saved trip opened with EXTRA_TRIP_ID) PUTs the same
 * trip. Weather comes from GET /api/weather; the gear items and friend list are still demo data (friends wait
 * for share 5).
 */
public class TripPlanActivity extends SimplePageActivity {

    /** 要規劃哪個地點（places.id），沒給就是合歡山主峰 / Which place to plan (places.id); Hehuan main peak if absent */
    public static final String EXTRA_PLACE_ID = "place_id";
    /**
     * 打開已儲存、還沒出發的行程（trips.id）：帶入它的內容，儲存會更新同一筆。
     * Open a saved trip that has not started (trips.id): its details are filled in and saving updates it.
     */
    public static final String EXTRA_TRIP_ID = "trip_id";

    private static final int START_MINUTES = 5 * 60;   // 05:00 出發 / 05:00 start
    private static final int DEFAULT_WATER_MINUTES = 90;   // 水上活動預設 90 分 / Default water activity: 90 min

    // 各運動的平均速度（公里／小時），與後端 TripTimes 相同 / Speeds in km/h, the same as the backend TripTimes
    static final double HIKE_KMH = 2.0;
    static final double RUN_KMH = 8.0;
    static final double BIKE_KMH = 15.0;

    // 目前規劃的地點與路線數字 / The place being planned and its route numbers
    private Place place;
    private double distanceKm;       // 登山是來回距離 / Round trip for hikes
    private int climbM;
    private int durationMinutes = DEFAULT_WATER_MINUTES;   // 只有水上用 / Water sports only
    private LinearLayout routeCard;
    private TextView estimateValue;
    private TextView returnLabel;
    private TextView weatherTitle;

    // 裝備：名稱、是否因天氣建議 / Gear: name, suggested because of the weather
    private static final String[][] GEAR = {{"頭燈＋備用電池", "0"}, {"保暖層（羽絨衣）", "1"}, {"手套、毛帽", "1"}, {"冰爪", "1"},
            {"雨衣", "0"}, {"水 1.5 L", "0"}, {"行動糧", "0"}, {"行動電源", "0"}};
    private final boolean[] packed = {true, true, true, false, false, true, true, false};
    private final String[] friends = {"小美", "大熊", "阿哲", "小安"};
    private final boolean[] going = {true, true, false, false};

    private int rest = 30;
    // 緊急聯絡人，預設是原型上的媽媽 / Emergency contact; defaults to the prototype's 媽媽 (mom)
    private String contactName = "媽媽";
    @Nullable
    private String contactPhone = "0912-345-678";
    @Nullable
    private Long contactUserId = null;
    // 已經存進後端的行程 id，還沒存是 -1 / Id of the trip once saved on the backend, -1 before
    private long savedTripId = -1;
    private MaterialButton saveButton;
    // 打開的已儲存行程；它的距離、爬升優先於地點的預設值 / The saved trip being edited; its route numbers win over the place's
    @Nullable
    private Trip loadedTrip;
    private final List<MaterialCheckBox> gearBoxes = new ArrayList<>();
    private ChipGroup restChips;
    private MaterialButton changePlace;
    // 選地點用的清單：先用示範地點，後端回來再換成最新的 / Places for the picker: demo places until the backend answers
    private List<Place> allPlaces = DemoData.places();
    private boolean placesLoaded = false;
    // 選單開著時，清單更新要重畫 / Redraws the open picker when the list updates
    @Nullable
    private Runnable refreshPicker;
    private TextInputEditText dateField;
    private TextInputEditText timeField;
    private TextView returnTime;
    private TextView gearCount;
    private LinearLayout friendRow;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        long tripId = getIntent().getLongExtra(EXTRA_TRIP_ID, -1);
        setPageTitle(tripId > 0 ? "編輯行程" : "規劃行程");

        // 先用示範資料顯示，再向後端拿最新的地點資料 / Show demo data first, then load the place from the backend
        long placeId = getIntent().getLongExtra(EXTRA_PLACE_ID, 1);
        place = DemoData.place(placeId);
        if (place == null) {
            place = DemoData.place(1);
        }
        routeCard = card("地點與路線");
        // 標題列右邊放「更換」，不擠到路線名稱 / 更換 sits at the right of the title row, leaving the route name room
        TextView routeTitle = (TextView) routeCard.getChildAt(0);
        routeCard.removeViewAt(0);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(routeTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        changePlace = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        changePlace.setId(R.id.btn_change_place);
        changePlace.setText("更換地點");
        changePlace.setTextSize(13);
        changePlace.setTextColor(Ui.color(this, R.color.forest));
        changePlace.setStrokeColorResource(R.color.moss);
        changePlace.setCornerRadius(Ui.dp(this, 18));
        changePlace.setOnClickListener(v -> choosePlace());
        header.addView(changePlace, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        routeCard.addView(header, 0);
        content.addView(routeCard);
        usePlace(place);
        content.addView(timeCard());
        content.addView(weatherCard());
        content.addView(gearCard());
        content.addView(friendsCard());
        content.addView(contactCard());
        loadWeather();

        MaterialButton save = addBottomSecondary("儲存行程", 1f);
        saveButton = save;
        save.setId(R.id.btn_save_trip);
        save.setOnClickListener(v -> save(save));
        MaterialButton go = addBottomPrimary("出發並開啟安全分享", 2f);
        go.setId(R.id.btn_start_trip);
        go.setOnClickListener(v -> go(go));
        if (tripId > 0) {
            savedTripId = tripId;
            loadTrip(tripId);
        } else {
            loadPlace(placeId);
        }
    }

    // ===== 打開已儲存的行程 / Open a saved trip =====
    private void loadTrip(long tripId) {
        ApiClient.create(TripApi.class).getTrip(tripId).enqueue(new Callback<Trip>() {
            @Override
            public void onResponse(@NonNull Call<Trip> call, @NonNull Response<Trip> response) {
                if (isFinishing()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    applyTrip(response.body());
                } else {
                    // 行程不在了（例如已刪除）：當成新行程，儲存會新增一筆 / Trip gone (e.g. deleted): treat as new, saving adds one
                    savedTripId = -1;
                    setPageTitle("規劃行程");
                    if (saveButton != null) {
                        saveButton.setText(saveLabel());
                    }
                    Toast.makeText(TripPlanActivity.this, "找不到這個行程（" + response.code() + "），改成規劃新行程", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<Trip> call, @NonNull Throwable t) {
                if (!isFinishing()) {
                    Toast.makeText(TripPlanActivity.this, "連不到後端，沒辦法打開這個行程", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /**
     * 把已儲存的行程填進畫面：地點、日期時間、休息、同行人、裝備、聯絡人（測試也會直接呼叫）。
     * Fill the screen with a saved trip: place, date and time, rest, companions, gear and contact (tests call it too).
     */
    public void applyTrip(Trip t) {
        loadedTrip = t;
        savedTripId = t.id;
        Place p = DemoData.place(t.placeId);
        if (p == null) {
            p = new Place();
            p.id = t.placeId;
            p.name = t.placeName;
            p.county = t.county;
            p.sportType = t.sportType;
        }
        if (t.startAt != null && t.startAt.length() >= 16) {
            LocalDateTime start = LocalDateTime.parse(t.startAt);
            dateField.setText(start.getYear() + "/" + start.getMonthValue() + "/" + start.getDayOfMonth());
            timeField.setText(hhmm(start.getHour() * 60 + start.getMinute()));
        }
        int[] options = {0, 30, 60};
        for (int i = 0; i < options.length; i++) {
            if (options[i] == t.restMinutes) {
                ((Chip) restChips.getChildAt(i)).setChecked(true);
            }
        }
        rest = t.restMinutes;
        // 同行人：名字在清單裡的就勾起來 / Companions: tick the friends named in the trip
        List<String> names = t.companions == null ? new ArrayList<>() : java.util.Arrays.asList(t.companions.split("、"));
        for (int i = 0; i < friends.length; i++) {
            going[i] = names.contains(friends[i]);
        }
        renderFriends();
        // 裝備：有記錄勾了哪幾項就照著勾，舊資料只有數量就勾前面幾項 / Gear: tick the saved items, or the first N for older data
        boolean[] items = gearFromTrip(t.gearItems, t.gearPacked, GEAR.length);
        for (int i = 0; i < gearBoxes.size(); i++) {
            gearBoxes.get(i).setChecked(items[i]);
        }
        if (t.contactName != null) {
            contactName = t.contactName;
            contactPhone = t.contactPhone;
            contactUserId = t.contactUserId;
            renderContact();
        }
        usePlace(p);
        loadPlace(t.placeId);
        if (saveButton != null) {
            saveButton.setText("儲存變更");
        }
    }

    /** "0,1,5" → 第 0、1、5 項是 true；沒有就勾前 packed 項 / "0,1,5" marks items 0, 1 and 5; without it, the first N */
    public static boolean[] gearFromTrip(@Nullable String gearItems, int packedCount, int total) {
        boolean[] out = new boolean[total];
        if (gearItems != null && !gearItems.trim().isEmpty()) {
            for (String part : gearItems.split(",")) {
                try {
                    int i = Integer.parseInt(part.trim());
                    if (i >= 0 && i < total) {
                        out[i] = true;
                    }
                } catch (NumberFormatException ignored) {
                    // 壞掉的資料略過 / Skip broken entries
                }
            }
            return out;
        }
        for (int i = 0; i < Math.min(packedCount, total); i++) {
            out[i] = true;
        }
        return out;
    }

    // 已儲存的行程是「儲存變更」，新的是「儲存行程」/ 儲存變更 for a saved trip, 儲存行程 for a new one
    private String saveLabel() {
        return savedTripId > 0 ? "儲存變更" : "儲存行程";
    }

    // 勾了的裝備索引，例如 "0,1,5" / Indexes of packed items, e.g. "0,1,5"
    private String gearItemsText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < packed.length; i++) {
            if (packed[i]) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(i);
            }
        }
        return sb.toString();
    }

    private void loadPlace(long placeId) {
        ApiClient.create(PlaceApi.class).getPlace(placeId).enqueue(new Callback<Place>() {
            @Override
            public void onResponse(@NonNull Call<Place> call, @NonNull Response<Place> response) {
                if (!isFinishing() && response.isSuccessful() && response.body() != null) {
                    usePlace(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<Place> call, @NonNull Throwable t) {
                // 連不到後端：用示範資料 / Backend unreachable: keep the demo data
            }
        });
    }

    // 換成這個地點：帶入距離、爬升，重畫路線卡 / Switch to this place: take its distance and climb, redraw the route card
    private void usePlace(Place p) {
        place = p;
        boolean hike = "HIKE".equals(p.sportType);
        // 登山的地點距離是單程，行程要原路來回 / A hike's place distance is one way; the trip goes there and back
        distanceKm = p.distanceKm == null ? 0 : (hike ? p.distanceKm * 2 : p.distanceKm);
        climbM = hike && p.climbM != null ? p.climbM : 0;
        if (loadedTrip != null && loadedTrip.placeId == p.id) {
            // 已儲存的行程用它自己的數字（可能是使用者填的）/ A saved trip keeps its own numbers (maybe typed by the user)
            distanceKm = loadedTrip.distanceKm;
            climbM = loadedTrip.climbM;
            if (loadedTrip.durationMinutes != null) {
                durationMinutes = loadedTrip.durationMinutes;
            }
        }
        renderRoute();
        loadElevation();
        loadWeather();
        if (returnLabel != null) {
            returnLabel.setText(hike ? "預計下山時間" : "預計結束時間");
        }
        updateReturn();
    }

    /** 走路時間（分鐘）＝ 距離 ÷ 2 km/h ＋ 每 300 m 爬升 30 分 / Walking minutes = distance / 2 km/h + 30 min per 300 m */
    static int walkingMinutes(double km, int climbM) {
        return (int) Math.round(km / HIKE_KMH * 60 + climbM / 300.0 * 30);
    }

    /**
     * 依運動估算活動分鐘數（不含休息），與後端 TripTimes.estimateMinutes 相同。
     * 登山用走路公式；路跑每小時 8 km；自行車每小時 15 km；水上直接用自己填的分鐘數。
     *
     * Estimated activity minutes for a sport, rest not included; the same as the backend TripTimes.estimateMinutes.
     * Hikes use the walking formula, running 8 km/h, cycling 15 km/h, and water sports the minutes entered.
     */
    public static int estimateMinutes(String sport, double km, int climbM, int durationMinutes) {
        switch (sport == null ? "" : sport) {
            case "HIKE":
                return walkingMinutes(km, climbM);
            case "RUN":
                return (int) Math.round(km / RUN_KMH * 60);
            case "BIKE":
                return (int) Math.round(km / BIKE_KMH * 60);
            default:
                return durationMinutes;
        }
    }

    private int estimate() {
        return estimateMinutes(place.sportType, distanceKm, climbM, durationMinutes);
    }

    private boolean isWater() {
        return "WATER".equals(place.sportType);
    }

    static String hhmm(int minutes) {
        return String.format(Locale.US, "%02d:%02d", (minutes / 60) % 24, minutes % 60);
    }

    /**
     * 把「2026/12/19」和「05:00」組成出發時間；格式不對回 null。
     * Combine "2026/12/19" and "05:00" into a start time; null if either is malformed.
     */
    @Nullable
    public static LocalDateTime parseStart(String date, String time) {
        try {
            LocalDate d = LocalDate.parse(date.trim(), DateTimeFormatter.ofPattern("yyyy/M/d"));
            LocalTime t = LocalTime.parse(time.trim(), DateTimeFormatter.ofPattern("H:mm"));
            return LocalDateTime.of(d, t);
        } catch (DateTimeParseException | NullPointerException e) {
            return null;
        }
    }

    // ===== 儲存 / Save =====
    private void save(MaterialButton button) {
        save(button, null);
    }

    private interface SavedListener {
        void onSaved(Trip trip);
    }

    // 填寫的內容有問題就回傳提示文字，沒問題回 null / A message when the form is not ready, or null
    @Nullable
    private String formProblem() {
        if (parseStart(fieldText(dateField), fieldText(timeField)) == null) {
            return "日期請填 2026/12/19，時間請填 05:00 的格式";
        }
        if (isWater() ? durationMinutes <= 0 : distanceKm <= 0) {
            return isWater() ? "請填活動時間" : "請填距離";
        }
        return null;
    }

    // 已經存過就更新同一筆，不會多出一筆 / Once saved, saving again updates the same trip instead of adding one
    private void save(MaterialButton button, @Nullable SavedListener then) {
        String problem = formProblem();
        if (problem != null) {
            Toast.makeText(this, problem, Toast.LENGTH_SHORT).show();
            return;
        }
        LocalDateTime start = parseStart(fieldText(dateField), fieldText(timeField));
        TripRequest request = new TripRequest();
        request.placeId = place.id;
        request.title = place.name + " " + start.getMonthValue() + "/" + start.getDayOfMonth();
        request.startAt = start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        request.distanceKm = isWater() ? 0 : distanceKm;
        request.climbM = climbM;
        request.durationMinutes = isWater() ? durationMinutes : null;
        request.restMinutes = rest;
        request.companions = companionsText();
        request.gearPacked = packedCount();
        request.gearTotal = GEAR.length;
        request.contactName = contactName;
        request.contactPhone = contactPhone;
        request.contactUserId = contactUserId;
        request.gearItems = gearItemsText();

        boolean update = savedTripId > 0;
        button.setEnabled(false);
        button.setText("儲存中…");
        TripApi api = ApiClient.create(TripApi.class);
        (update ? api.updateTrip(savedTripId, request) : api.createTrip(request)).enqueue(new Callback<Trip>() {
            @Override
            public void onResponse(@NonNull Call<Trip> call, @NonNull Response<Trip> response) {
                if (isFinishing()) {
                    return;   // 畫面已關閉 / The screen is gone
                }
                if (response.isSuccessful() && response.body() != null) {
                    savedTripId = response.body().id;
                    if (then != null) {
                        then.onSaved(response.body());
                        return;
                    }
                    button.setEnabled(true);
                    button.setText("已儲存");
                    Toast.makeText(TripPlanActivity.this, update ? "已更新這個行程" : "行程已儲存，可以在「我的行程」看到",
                            Toast.LENGTH_SHORT).show();
                } else {
                    failed(button, "儲存失敗（" + response.code() + "），請檢查填寫的內容");
                }
            }

            @Override
            public void onFailure(@NonNull Call<Trip> call, @NonNull Throwable t) {
                if (!isFinishing()) {
                    failed(button, "連不到後端，行程沒有存起來");
                }
            }
        });
    }

    private void failed(MaterialButton button, String message) {
        button.setEnabled(true);
        button.setText(button.getId() == R.id.btn_start_trip ? "出發並開啟安全分享" : saveLabel());
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // ===== 出發：先存行程，再通知後端出發，然後打開行進中畫面 / Go: save, tell the backend we start, open the on-trip screen =====
    private void go(MaterialButton button) {
        String problem = formProblem();
        if (problem != null) {
            Toast.makeText(this, problem, Toast.LENGTH_SHORT).show();
            return;
        }
        // 先存（新的就新增，已存過就更新），再出發 / Save first (create or update), then start
        save(button, trip -> startTrip(button, trip.id));
    }

    private void startTrip(MaterialButton button, long tripId) {
        button.setEnabled(false);
        button.setText("出發中…");
        ApiClient.create(TripApi.class).start(tripId).enqueue(new Callback<Trip>() {
            @Override
            public void onResponse(@NonNull Call<Trip> call, @NonNull Response<Trip> response) {
                if (isFinishing()) {
                    return;   // 畫面已關閉，不要再開行進中畫面 / The screen is gone; do not open the on-trip screen
                }
                button.setEnabled(true);
                button.setText("出發並開啟安全分享");
                if (response.isSuccessful()) {
                    startActivity(new Intent(TripPlanActivity.this, TripLiveActivity.class)
                            .putExtra(TripLiveActivity.EXTRA_TRIP_ID, tripId));
                } else {
                    failed(button, "出發失敗（" + response.code() + "）");
                }
            }

            @Override
            public void onFailure(@NonNull Call<Trip> call, @NonNull Throwable t) {
                if (!isFinishing()) {
                    failed(button, "連不到後端，沒辦法開始安全分享");
                }
            }
        });
    }

    private static String fieldText(@Nullable TextInputEditText field) {
        return field == null || field.getText() == null ? "" : field.getText().toString();
    }

    // 有勾選的同行人，用「、」連起來；沒有就是 null / Selected companions joined by 、, or null
    @Nullable
    private String companionsText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < friends.length; i++) {
            if (going[i]) {
                if (sb.length() > 0) {
                    sb.append("、");
                }
                sb.append(friends[i]);
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private int packedCount() {
        int n = 0;
        for (boolean b : packed) {
            if (b) {
                n++;
            }
        }
        return n;
    }

    // ===== 路線 / Route =====
    // 起點名稱；沒有資料的登山路線寫「登山口」/ Trailhead names; other hikes say 登山口 (trailhead)
    private static String trailhead(Place p) {
        return p.id == 1 ? "松雪樓" : "登山口";
    }

    // 依地點與運動重畫路線卡 / Redraw the route card for the current place and sport
    private void renderRoute() {
        LinearLayout card = routeCard;
        card.removeViews(1, card.getChildCount() - 1);   // 留下標題 / Keep the title
        boolean hike = "HIKE".equals(place.sportType);
        profileBox = null;
        profileChart = null;

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView route = new ImageView(this);
        route.setImageResource(R.drawable.ic_route);
        route.setBackground(Ui.rounded(0xFFEAF0E2, Ui.dp(this, 10)));
        Ui.tint(route, R.color.forest_dark);
        int p = Ui.dp(this, 12);
        route.setPadding(p, p, p, p);
        row.addView(route, new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 56)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        TextView name = text(hike ? trailhead(place) + " → " + place.name : place.name, 16, true, R.color.text_primary);
        name.setId(R.id.text_route_name);
        t.addView(name);
        String kind = hike ? "原路來回" : isWater() ? "水上活動" : "完整路線";
        t.addView(text(kind + " · " + place.county + (place.township != null ? place.township : ""), 12, false, R.color.text_secondary));
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);
        if (changePlace != null) {
            changePlace.setContentDescription("更換地點，目前是 " + place.name);
        }

        // 沒有資料的欄位讓使用者自己填 / Let the user fill in what the place has no data for
        boolean needDistance = !isWater() && place.distanceKm == null;
        boolean needClimb = hike && place.climbM == null;
        if (isWater()) {
            card.addView(numberField("活動時間（分鐘）", String.valueOf(durationMinutes), false, R.id.input_duration,
                    v -> durationMinutes = (int) v), matchWrap(12));
        }
        if (needDistance || needClimb) {
            LinearLayout inputs = new LinearLayout(this);
            if (needDistance) {
                inputs.addView(numberField(hike ? "來回距離（km）" : "距離（km）", distanceKm > 0 ? formatKm(distanceKm).replace(" km", "") : "", true, R.id.input_distance,
                        v -> distanceKm = v), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (needClimb) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (needDistance) {
                    lp.setMarginStart(Ui.dp(this, 10));
                }
                inputs.addView(numberField("爬升（m）", climbM > 0 ? String.valueOf(climbM) : "", false, R.id.input_climb, v -> climbM = (int) v), lp);
            }
            card.addView(inputs, matchWrap(12));
            card.addView(text("這個地點還沒有" + (needDistance && needClimb ? "距離和爬升" : needDistance ? "距離" : "爬升")
                    + "資料，請自己填。", 12, false, R.color.text_secondary), matchWrap(4));
        }

        LinearLayout stats = new LinearLayout(this);
        if (!isWater()) {
            stats.addView(statBox(hike ? "來回距離" : "距離", formatKm(distanceKm)));
        }
        if (hike) {
            stats.addView(statBox("爬升", "+" + climbM + " m"));
        }
        View estimateBox = statBox(isWater() ? "活動時間" : "預估時間", "");
        estimateValue = (TextView) ((LinearLayout) estimateBox).getChildAt(1);
        estimateValue.setId(R.id.text_estimate);
        stats.addView(estimateBox);
        card.addView(stats, matchWrap(12));
        updateEstimate();

        String how = hike ? "預估方式：平地每小時 2 km，每爬升 300 m 多加 30 分鐘。"
                : "RUN".equals(place.sportType) ? "預估方式：路跑每小時 8 km。"
                : "BIKE".equals(place.sportType) ? "預估方式：自行車每小時 15 km。"
                : "水上活動依海況差很多，請自己填預計活動時間。";
        card.addView(text(how, 12, false, R.color.text_secondary), matchWrap(8));
        if (hike) {
            profileBox = new LinearLayout(this);
            profileBox.setOrientation(LinearLayout.VERTICAL);
            card.addView(profileBox, matchWrap(0));
            renderProfile();
            MaterialButton add = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            add.setText("＋ 加入下一個地點（例如 石門山）");
            add.setTextColor(Ui.color(this, R.color.forest));
            add.setStrokeColorResource(R.color.moss);
            add.setCornerRadius(Ui.dp(this, 18));
            add.setTextSize(13);
            add.setOnClickListener(v -> Toast.makeText(this, "多地點路線開發中", Toast.LENGTH_SHORT).show());
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
            alp.topMargin = Ui.dp(this, 8);
            card.addView(add, alp);
        }
    }

    // ===== 爬升剖面圖 / Elevation profile =====
    private LinearLayout profileBox;
    private ElevationProfileView profileChart;
    private ElevationProfile profile;
    private TextView profileAt;
    private SeekBar profileSeek;
    @Nullable
    private ElevationApi.Route route;   // 後端的沿途海拔，只給 route.placeId 那個地點用 / Route points, valid for route.placeId only
    private long routeAskedFor = -1;

    // 向後端拿這座山的沿途海拔；沒有資料或連不到，就維持用距離和爬升推估的線
    // Ask the backend for this hike's route points; without data or a connection the estimated curve stays
    private void loadElevation() {
        if (!"HIKE".equals(place.sportType) || routeAskedFor == place.id) {
            return;
        }
        long id = place.id;
        routeAskedFor = id;
        Api.call(ApiClient.create(ElevationApi.class).route(id), this, body -> {
            if (body != null && id == place.id) {
                showElevation(body);
            }
        }, e -> routeAskedFor = -1);
    }

    /** 換成後端的沿途海拔（測試也會用）/ Use the backend's route points (also used by tests) */
    public void showElevation(ElevationApi.Route loaded) {
        route = loaded;
        renderProfile();
    }

    // 依目前的距離和爬升重畫剖面圖；資料不夠就不顯示 / Redraw the profile for the current distance and climb; hidden without data
    private void renderProfile() {
        if (profileBox == null) {
            return;
        }
        ElevationApi.Route own = route != null && route.placeId == place.id ? route : null;
        profile = ElevationProfile.of(own, distanceKm / 2, climbM, place.elevationM);
        profileBox.removeAllViews();
        profileChart = null;
        if (profile == null) {
            return;
        }
        View divider = new View(this);
        divider.setBackgroundColor(Ui.color(this, R.color.divider));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        dlp.topMargin = Ui.dp(this, 14);
        profileBox.addView(divider, dlp);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text("爬升剖面圖 · 上山", 14, true, R.color.text_primary),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView kind = text(profile.estimated ? "示意，非實測" : "依路標海拔", 11, false, R.color.text_secondary);
        kind.setId(R.id.text_profile_kind);
        header.addView(kind);
        profileBox.addView(header, matchWrap(12));

        profileAt = text("", 13, true, R.color.text_primary);
        profileAt.setId(R.id.text_profile_at);
        profileBox.addView(profileAt, matchWrap(6));

        profileChart = new ElevationProfileView(this);
        profileChart.setId(R.id.chart_profile);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 136));
        clp.topMargin = Ui.dp(this, 4);
        profileBox.addView(profileChart, clp);

        profileSeek = new SeekBar(this);
        profileSeek.setId(R.id.seek_profile);
        profileSeek.setMax(100);
        profileSeek.setProgress(50);
        profileSeek.setContentDescription("拖動看沿途海拔和時間");
        profileSeek.setProgressTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest_dark)));
        profileSeek.setThumbTintList(ColorStateList.valueOf(Ui.color(this, R.color.forest_dark)));
        profileBox.addView(profileSeek, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        profileSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                updateProfile();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        // 直接在圖上拖動也可以 / Dragging on the chart works too
        profileChart.setOnMoveListener(f -> profileSeek.setProgress((int) Math.round(f * 100)));

        TextView note = text(profileNote(), 12, false, R.color.text_secondary);
        note.setId(R.id.text_profile_note);
        profileBox.addView(note, matchWrap(0));
        updateProfile();
    }

    private String profileNote() {
        String rest = "時間不含休息。";
        int end = profile.steepestEnd();
        if (end < 0) {
            return String.format(Locale.US, "這條路線還沒有沿途海拔，線條是用距離和爬升推估的。全程平均坡度 %d%%。%s",
                    Math.round(profile.averageGrade()), rest);
        }
        return String.format(Locale.US, "深綠粗線是最陡的一段：%.1f–%.1f km，平均坡度 %d%%。%s\n資料來源：%s",
                profile.pointAt(end - 1) * profile.upKm, profile.pointAt(end) * profile.upKm,
                Math.round(profile.grade(end)), rest, profile.source);
    }

    // 更新標記位置的海拔與預計到達時間 / Update the elevation and arrival time at the marker
    private void updateProfile() {
        if (profileChart == null) {
            return;
        }
        LocalDateTime start = parseStart("2026/1/1", timeField == null ? hhmm(START_MINUTES) : fieldText(timeField));
        int startMinutes = start == null ? -1 : start.getHour() * 60 + start.getMinute();
        double f = profileSeek.getProgress() / 100.0;
        profileChart.setProfile(profile, startMinutes);
        profileChart.setPosition(f);
        String at = ElevationProfileView.km(f * profile.upKm) + " · "
                + (profile.absolute ? "海拔 " : "比登山口高 ") + ElevationProfileView.meters(profile, profile.heightAt(f)).replace("+", "")
                + " · 約 " + ElevationProfileView.clock(startMinutes, profile.minutesAt(f)) + " 到";
        profileAt.setText(at);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            profileSeek.setStateDescription(at);   // TalkBack 念海拔和時間，不念百分比 / TalkBack reads the elevation and time, not a percentage
        }
    }

    private interface NumberListener {
        void onNumber(double value);
    }

    // 數字輸入框，改了就重算時間 / A number field that recomputes the times when edited
    private TextInputLayout numberField(String hint, String value, boolean decimal, int id, NumberListener listener) {
        int type = InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0);
        TextInputLayout layout = field(hint, value, type);
        EditText edit = layout.getEditText();
        edit.setId(id);
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                double v;
                try {
                    v = Double.parseDouble(s.toString().trim());
                } catch (NumberFormatException e) {
                    v = 0;   // 空白或亂填當 0 / Blank or invalid counts as 0
                }
                listener.onNumber(Math.max(0, v));
                updateEstimate();
                renderProfile();
                updateReturn();
            }
        });
        return layout;
    }

    // 4.4 → 「4.4 km」，30.0 → 「30 km」/ 4.4 → "4.4 km", 30.0 → "30 km"
    static String formatKm(double km) {
        if (km == Math.rint(km)) {
            return String.format(Locale.US, "%d km", (long) km);
        }
        return String.format(Locale.US, "%.1f km", km);
    }

    private void updateEstimate() {
        if (estimateValue != null) {
            int minutes = estimate();
            estimateValue.setText((minutes / 60) + " 時 " + (minutes % 60) + " 分");
        }
    }

    private View statBox(String label, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackgroundResource(R.drawable.bg_box);
        box.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        TextView l = text(label, 11, false, R.color.text_secondary);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView v = text(value, 15, true, R.color.text_primary);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(l);
        box.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        box.setLayoutParams(lp);
        return box;
    }

    // ===== 時間 / Time =====
    private View timeCard() {
        LinearLayout card = card("時間");
        LinearLayout row = new LinearLayout(this);
        TextInputLayout dateLayout = field("日期", "2026/12/19", InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        dateField = (TextInputEditText) dateLayout.getEditText();
        row.addView(dateLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(Ui.dp(this, 10));
        TextInputLayout timeLayout = field("出發", hhmm(START_MINUTES), InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_TIME);
        timeField = (TextInputEditText) timeLayout.getEditText();
        row.addView(timeLayout, tlp);
        card.addView(row, matchWrap(4));
        card.addView(text("休息時間", 13, false, R.color.text_secondary), matchWrap(12));
        ChipGroup rests = new ChipGroup(this);
        restChips = rests;
        rests.setId(R.id.chips_rest);
        rests.setSingleSelection(true);
        rests.setSelectionRequired(true);
        rests.setChipSpacingHorizontal(Ui.dp(this, 6));
        int[] options = {0, 30, 60};
        for (int option : options) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, rests, false);
            chip.setText(option == 0 ? "不休息" : "+" + option + " 分");
            chip.setChecked(option == rest);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    rest = option;
                    updateReturn();
                }
            });
            rests.addView(chip);
        }
        card.addView(rests, matchWrap(6));

        LinearLayout result = new LinearLayout(this);
        result.setGravity(Gravity.CENTER_VERTICAL);
        result.setBackgroundResource(R.drawable.bg_note_verified);
        result.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        returnLabel = text("HIKE".equals(place.sportType) ? "預計下山時間" : "預計結束時間", 13, false, R.color.status_verified_text);
        result.addView(returnLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        returnTime = text("", 20, true, R.color.status_verified_text);
        returnTime.setId(R.id.text_return_time);
        returnTime.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        result.addView(returnTime);
        card.addView(result, matchWrap(12));
        // 改出發時間時，預計下山時間跟著變 / Update the return time as the start time is edited
        timeField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateReturn();
                if (lastWeather != null) {
                    showWeather(lastWeather);   // 出發時間變了，換顯示的時段 / Show the hours around the new start time
                }
            }
        });
        // 改日期就重新查天氣 / A new date means a new forecast
        dateField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                loadWeather();
            }
        });
        updateReturn();
        return card;
    }

    private void updateReturn() {
        updateProfile();   // 出發時間變了，剖面圖的時間跟著變 / The profile's times follow the start time
        if (returnTime == null) {
            return;   // 時間卡片還沒建立 / The time card is not built yet
        }
        LocalDateTime start = parseStart("2026/1/1", fieldText(timeField));
        if (start == null) {
            returnTime.setText("--:--");   // 時間還沒填好 / Time not filled in yet
            return;
        }
        int startMinutes = start.getHour() * 60 + start.getMinute();
        returnTime.setText(hhmm(startMinutes + estimate() + rest));
    }

    private TextInputLayout field(String hint, String value, int type) {
        TextInputLayout layout = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(type);
        edit.setText(value);
        layout.addView(edit);
        return layout;
    }

    // ===== 選地點 / Choose a place =====

    /**
     * 依關鍵字（名稱、縣市、鄉鎮，台／臺都可以）和運動篩選地點；sport 是 null 代表全部。
     * Filter places by text (name, county or township; 台 and 臺 both match) and sport; a null sport means all.
     */
    public static List<Place> filterPlaces(List<Place> places, @Nullable String query, @Nullable String sport) {
        String q = query == null ? "" : query.trim().replace('臺', '台');
        List<Place> out = new ArrayList<>();
        for (Place p : places) {
            if (sport != null && !sport.equals(p.sportType)) {
                continue;
            }
            String text = (p.name + " " + p.county + " " + (p.township != null ? p.township : "")).replace('臺', '台');
            if (q.isEmpty() || text.contains(q)) {
                out.add(p);
            }
        }
        return out;
    }

    // 馬上打開選單，同時向後端拿最新地點 / Open the picker at once and fetch the latest places meanwhile
    private void choosePlace() {
        showPlaceSheet();
        if (placesLoaded) {
            return;
        }
        ApiClient.create(PlaceApi.class).listPlaces().enqueue(new Callback<List<Place>>() {
            @Override
            public void onResponse(@NonNull Call<List<Place>> call, @NonNull Response<List<Place>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    allPlaces = response.body();
                    placesLoaded = true;
                    if (refreshPicker != null && !isFinishing()) {
                        refreshPicker.run();
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Place>> call, @NonNull Throwable t) {
                // 連不到後端：繼續用示範地點 / Backend unreachable: keep the demo places
            }
        });
    }

    // 下方滑出的選單：搜尋、運動篩選、地點清單 / Bottom sheet: search, sport filter and the place list
    private void showPlaceSheet() {
        com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 16));
        box.setBackgroundColor(Ui.color(this, R.color.background));
        box.addView(text("選擇地點", 18, true, R.color.text_primary));

        TextInputLayout searchLayout = field("搜尋山名、地點或縣市", "", InputType.TYPE_CLASS_TEXT);
        TextInputEditText search = (TextInputEditText) searchLayout.getEditText();
        search.setId(R.id.input_place_search);
        box.addView(searchLayout, matchWrap(10));

        ChipGroup sports = new ChipGroup(this);
        sports.setSingleSelection(true);
        sports.setSelectionRequired(true);
        sports.setChipSpacingHorizontal(Ui.dp(this, 6));
        box.addView(sports, matchWrap(6));

        LinearLayout list = new LinearLayout(this);
        list.setId(R.id.list_place_choices);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        // 清單最多佔畫面 55% 高，鍵盤出來也看得到 / The list takes at most 55% of the screen, so it fits above the keyboard
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxHeight));

        final String[] sport = {null};
        Runnable refresh = () -> renderPlaceChoices(list, filterPlaces(allPlaces, fieldText(search), sport[0]), sheet);
        String[] codes = {null, "HIKE", "WATER", "RUN", "BIKE"};
        for (String code : codes) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, sports, false);
            chip.setText(code == null ? "全部" : com.sportmap.app.common.ui.Sports.label(code));
            chip.setChecked(code == null);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    sport[0] = code;
                    refresh.run();
                }
            });
            sports.addView(chip);
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refresh.run();
            }
        });
        refresh.run();
        refreshPicker = refresh;
        sheet.setOnDismissListener(d -> refreshPicker = null);
        sheet.setContentView(box);
        sheet.show();
    }

    private void renderPlaceChoices(LinearLayout list, List<Place> places, android.app.Dialog sheet) {
        list.removeAllViews();
        if (places.isEmpty()) {
            TextView none = text("找不到符合的地點", 14, false, R.color.text_secondary);
            none.setPadding(0, Ui.dp(this, 16), 0, 0);
            list.addView(none);
            return;
        }
        for (Place p : places) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(this, 56));
            row.setClickable(true);
            row.setFocusable(true);
            android.util.TypedValue ripple = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
            row.setBackgroundResource(ripple.resourceId);
            View dot = new View(this);
            dot.setBackgroundResource(R.drawable.bg_circle);
            Ui.tintBackground(dot, com.sportmap.app.common.ui.Sports.color(p.sportType));
            row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10)));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
            texts.addView(text(p.name, 15, p.id == place.id, R.color.text_primary));
            String sub = p.county + (p.township != null ? p.township : "") + " · "
                    + com.sportmap.app.common.ui.Sports.label(p.sportType)
                    + (p.baiyueRank != null ? " · 百岳 #" + p.baiyueRank : "")
                    + (p.id == place.id ? " · 目前選擇" : "");
            texts.addView(text(sub, 12, false, R.color.text_secondary));
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setContentDescription(p.name + "，" + sub);
            row.setOnClickListener(v -> {
                sheet.dismiss();
                switchPlace(p);
            });
            list.addView(row);
        }
    }

    // 換地點：要再按一次儲存；已儲存的行程會更新成新地點 / New place: save again; a saved trip is updated to it
    private void switchPlace(Place p) {
        if (p.id == place.id) {
            return;
        }
        loadedTrip = null;   // 換了地點就用新地點的預設數字 / A new place brings its own default numbers
        if (saveButton != null) {
            saveButton.setEnabled(true);
            saveButton.setText(saveLabel());
        }
        usePlace(p);
        loadPlace(p.id);
    }

    // ===== 天氣 / Weather =====
    private LinearLayout weatherBody;
    @Nullable
    private Weather lastWeather;

    private View weatherCard() {
        LinearLayout card = card("天氣預報 · " + place.name);
        weatherTitle = (TextView) card.getChildAt(0);
        weatherBody = new LinearLayout(this);
        weatherBody.setId(R.id.weather_body);
        weatherBody.setOrientation(LinearLayout.VERTICAL);
        card.addView(weatherBody, matchWrap(4));
        weatherBody.addView(text("讀取天氣中…", 13, false, R.color.text_secondary));
        return card;
    }

    // 依地點和日期向後端拿天氣 / Ask the backend for the weather at this place on the chosen date
    private void loadWeather() {
        if (weatherBody == null) {
            return;
        }
        LocalDateTime start = parseStart(fieldText(dateField), "00:00");
        if (start == null) {
            return;   // 日期還沒填好 / The date is not filled in yet
        }
        weatherTitle.setText("天氣預報 · " + place.name + " " + start.getMonthValue() + "/" + start.getDayOfMonth());
        final long forPlace = place.id;
        final String forDate = start.toLocalDate().toString();
        ApiClient.create(WeatherApi.class).forecast(forPlace, forDate).enqueue(new Callback<Weather>() {
            @Override
            public void onResponse(@NonNull Call<Weather> call, @NonNull Response<Weather> response) {
                // 只用最新一次的結果 / Ignore answers for an older place or date
                LocalDateTime now = parseStart(fieldText(dateField), "00:00");
                if (isFinishing() || place.id != forPlace || now == null || !forDate.equals(now.toLocalDate().toString())) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    showWeather(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<Weather> call, @NonNull Throwable t) {
                if (!isFinishing()) {
                    showWeather(offlineWeather());
                }
            }
        });
    }

    /** 連不到後端時的示範天氣（與後端示範資料相同）/ Demo weather when the backend is down (same as the backend's) */
    public static Weather offlineWeather() {
        Weather w = new Weather();
        w.demo = true;
        w.note = "連不到後端";
        int[][] h = {{5, -2}, {6, -1}, {7, 0}, {8, 3}, {9, 5}, {10, 7}};
        String[] sky = {"晴", "晴", "晴", "晴", "多雲", "多雲"};
        for (int i = 0; i < h.length; i++) {
            Weather.Hour hour = new Weather.Hour();
            hour.time = String.format(Locale.US, "2026-12-19T%02d:00:00", h[i][0]);
            hour.temperature = h[i][1];
            hour.weather = sky[i];
            hour.rainChance = 10;
            w.hours.add(hour);
        }
        return w;
    }

    /**
     * 涵蓋出發時間的那一筆：時間不晚於出發的最後一筆（比完整的日期時間，前一晚的時段才不會搞混）；都比出發晚就取第一筆。
     * The entry covering the start: the last one not later than the start (comparing full date-times, so the evening
     * before is not confused with the same evening); the first one if every entry is later.
     */
    public static int coveringIndex(List<Weather.Hour> all, String startAt) {
        int found = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).time.compareTo(startAt) <= 0) {
                found = i;
            }
        }
        return found;
    }

    /**
     * 從涵蓋出發時間的那一筆開始最多取 6 筆（後面不夠就往前補）。startAt 例如 "2026-12-19T05:00:00"。
     * Up to 6 entries from the one covering the start (earlier ones fill a short tail). startAt like "2026-12-19T05:00:00".
     */
    public static List<Weather.Hour> pickHours(List<Weather.Hour> all, String startAt) {
        int from = Math.max(0, Math.min(coveringIndex(all, startAt), all.size() - 6));
        return all.subList(from, Math.min(all.size(), from + 6));
    }

    /**
     * 時段標籤：逐時的寫「05 時」，12 小時一段的登山預報寫「白天」或「夜間」。
     * Cell label: "05 時" for hourly data, 白天 (day) or 夜間 (night) for 12-hour mountain periods.
     */
    public static String hourLabel(Weather.Hour h, int periodHours) {
        if (periodHours >= 12) {
            return h.hour() >= 6 && h.hour() < 18 ? "白天" : "夜間";
        }
        return String.format(Locale.US, "%02d 時", h.hour());
    }

    /**
     * 這些時段裡最低的溫度（有最低溫用最低溫）；結冰提醒看它 ≤ 0°C。沒有資料回 null。
     * The lowest temperature over these entries (using each minimum when known); the ice warning fires at ≤ 0°C.
     */
    @Nullable
    public static Integer lowestTemperature(List<Weather.Hour> hours) {
        Integer lowest = null;
        for (Weather.Hour h : hours) {
            Integer t = h.coldest();
            if (t != null && (lowest == null || t < lowest)) {
                lowest = t;
            }
        }
        return lowest;
    }

    /** 天氣圖示：晚上晴天用月亮 / Weather icon; clear nights use the moon */
    public static int weatherIcon(Weather.Hour h) {
        String w = h.weather == null ? "" : h.weather;
        if (w.contains("雪")) {
            return R.drawable.ic_snow;
        }
        if (w.contains("雲") || w.contains("陰") || w.contains("雨")) {
            return R.drawable.ic_cloud;
        }
        return h.hour() < 6 || h.hour() >= 18 ? R.drawable.ic_moon : R.drawable.ic_sun;
    }

    private void showWeather(Weather w) {
        lastWeather = w;
        weatherBody.removeAllViews();
        LocalDateTime start = parseStart(fieldText(dateField), fieldText(timeField));
        List<Weather.Hour> shown = pickHours(w.hours, start != null ? start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "");
        if (shown.isEmpty()) {
            TextView none = text(w.note != null ? w.note : "沒有預報資料", 13, false, R.color.text_secondary);
            none.setId(R.id.text_weather_summary);
            weatherBody.addView(none);
            return;
        }
        LinearLayout hours = new LinearLayout(this);
        int maxRain = 0;
        for (Weather.Hour hour : shown) {
            int temp = hour.temperature != null ? hour.temperature : 0;
            // 用最低溫判斷冷不冷，平均 1°C 的夜晚最低可能已經結冰 / Judge by the minimum: a 1°C average night can still freeze
            boolean cold = hour.coldest() != null && hour.coldest() <= 0;
            if (hour.rainChance != null) {
                maxRain = Math.max(maxRain, hour.rainChance);
            }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(Ui.rounded(cold ? 0xFFE6EDF2 : Ui.color(this, R.color.background), Ui.dp(this, 10)));
            cell.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            TextView t = text(hourLabel(hour, w.periodHours), 11, false, R.color.text_secondary);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(t);
            ImageView icon = new ImageView(this);
            icon.setImageResource(weatherIcon(hour));
            Ui.tint(icon, cold ? R.color.sport_water : R.color.status_backfill_dot);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
            ilp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            cell.addView(icon, ilp);
            TextView tv = text(hour.temperature != null ? temp + "°" : "—", 14, true, R.color.text_primary);
            tv.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(tv);
            cell.setContentDescription(hour.hour() + " 點 " + (hour.weather != null ? hour.weather + " " : "")
                    + (hour.temperature != null ? temp + " 度" : ""));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
            hours.addView(cell, lp);
        }
        weatherBody.addView(hours);
        String kind = w.periodHours >= 12 ? "登山預報（" + w.area + "）" : "鄉鎮預報（" + w.area + "）";
        String summary = w.demo
                ? "降雨 " + maxRain + "% · 示範資料" + (w.note != null ? "（" + w.note + "）" : "")
                : "最高降雨機率 " + maxRain + "% · 資料來源：中央氣象署 " + kind
                        + (w.fetchedAt != null && w.fetchedAt.length() >= 16 ? "（" + w.fetchedAt.substring(11, 16) + " 更新）" : "");
        TextView line = text(summary, 13, false, R.color.text_primary);
        line.setId(R.id.text_weather_summary);
        weatherBody.addView(line, matchWrap(10));
        Integer lowest = lowestTemperature(shown);
        if (lowest != null && lowest <= 0) {
            TextView warn = text("最低 " + lowest + "°C，步道可能結冰，建議帶「冰爪」。", 13, false, R.color.status_backfill_text);
            warn.setId(R.id.text_weather_warning);
            warn.setBackgroundResource(R.drawable.bg_note_backfill);
            int p = Ui.dp(this, 12);
            warn.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
            weatherBody.addView(warn, matchWrap(8));
        }
    }

    // ===== 裝備 / Gear =====
    private View gearCard() {
        LinearLayout card = card("裝備清單");
        gearCount = text("", 13, false, R.color.text_secondary);
        gearCount.setId(R.id.text_gear_count);
        card.addView(gearCount, matchWrap(0));
        for (int i = 0; i < GEAR.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            MaterialCheckBox box = new MaterialCheckBox(this);
            box.setText(GEAR[i][0]);
            box.setTextSize(15);
            box.setTextColor(Ui.color(this, R.color.text_primary));
            box.setButtonTintList(getColorStateList(R.color.checkbox_tint));
            box.setChecked(packed[i]);
            gearBoxes.add(box);
            box.setOnCheckedChangeListener((b, checked) -> {
                packed[index] = checked;
                updateGear();
            });
            row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if ("1".equals(GEAR[i][1])) {
                TextView tag = text("因天氣建議", 11, false, R.color.status_backfill_text);
                tag.setBackgroundResource(R.drawable.bg_tag_backfill);
                tag.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2));
                row.addView(tag);
            }
            card.addView(row);
        }
        updateGear();
        return card;
    }

    private void updateGear() {
        gearCount.setText("已準備 " + packedCount() + " / " + GEAR.length);
    }

    // ===== 同行人 / Companions =====
    private View friendsCard() {
        LinearLayout card = card("同行人");
        friendRow = new LinearLayout(this);
        card.addView(friendRow, matchWrap(4));
        renderFriends();
        TextView link = text("想找更多人？改成公開揪團", 13, true, R.color.forest);
        link.setMinHeight(Ui.dp(this, 44));
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setOnClickListener(v -> startActivity(new Intent(this, GroupCreateActivity.class)));
        card.addView(link, matchWrap(4));
        return card;
    }

    private void renderFriends() {
        friendRow.removeAllViews();
        for (int i = 0; i < friends.length; i++) {
            final int index = i;
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView avatar = Ui.avatar(this, friends[i], DemoData.avatarColor(friends[i]), 44, going[i] ? Ui.color(this, R.color.forest_dark) : 0);
            avatar.setAlpha(going[i] ? 1f : 0.5f);
            col.addView(avatar);
            TextView n = text(friends[i], 12, false, R.color.text_primary);
            n.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(n);
            col.setContentDescription(friends[i] + (going[i] ? "，同行" : "，未邀請"));
            col.setOnClickListener(v -> {
                going[index] = !going[index];
                renderFriends();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 60), ViewGroup.LayoutParams.WRAP_CONTENT);
            friendRow.addView(col, lp);
        }
    }

    // ===== 緊急聯絡人 / Emergency contact =====
    private LinearLayout contactRow;

    private View contactCard() {
        LinearLayout card = card("緊急聯絡人");
        contactRow = new LinearLayout(this);
        contactRow.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(contactRow, matchWrap(4));
        renderContact();
        TextView note = text("出發後過了預計下山時間會先提醒你，30 分鐘內沒回應才通知聯絡人。聯絡人是 App 好友會收到 App 通知；"
                + "不管是不是好友，管理後台都會留紀錄。", 12, false, R.color.text_secondary);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        card.addView(note, matchWrap(10));
        return card;
    }

    private void renderContact() {
        contactRow.removeAllViews();
        boolean friend = contactUserId != null;
        TextView avatar = Ui.avatar(this, contactName.substring(0, 1),
                friend ? DemoData.avatarColor(contactName) : Ui.color(this, R.color.sand), 40, 0);
        if (!friend) {
            avatar.setTextColor(Ui.color(this, R.color.text_primary));
        }
        contactRow.addView(avatar);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        TextView name = text(contactName, 15, false, R.color.text_primary);
        name.setId(R.id.text_contact_name);
        t.addView(name);
        t.addView(text(friend ? "App 好友 · 逾時會收到 App 通知" : maskPhone(contactPhone) + " · 不是 App 好友，逾時紀錄在後台",
                12, false, R.color.text_secondary));
        contactRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton change = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        change.setId(R.id.btn_change_contact);
        change.setText("更換");
        change.setTextColor(Ui.color(this, R.color.text_primary));
        change.setStrokeColorResource(R.color.border);
        change.setCornerRadius(Ui.dp(this, 17));
        change.setOnClickListener(v -> chooseContact());
        contactRow.addView(change, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
    }

    /** 0912-345-678 → 0912-***-678，畫面上不顯示完整電話 / Hide the middle of the phone number on screen */
    static String maskPhone(@Nullable String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? "沒有電話" : phone;
        }
        return phone.substring(0, 4) + "-***-" + phone.substring(phone.length() - 3);
    }

    /**
     * 示範：好友的使用者 id。登入（第 1 份）和好友（第 5 份）做好前，好友依 DemoData.FRIENDS 的順序給 id 2、3、4…
     * Demo: friends' user ids. Until sign-in (share 1) and friends (share 5) exist, friends get ids 2, 3, 4…
     * in DemoData.FRIENDS order.
     */
    static long demoFriendUserId(String friend) {
        for (int i = 0; i < DemoData.FRIENDS.length; i++) {
            if (DemoData.FRIENDS[i].equals(friend)) {
                return i + 2;
            }
        }
        return -1;
    }

    // 選聯絡人：好友，或自己輸入姓名電話 / Pick a contact: a friend, or type a name and phone
    private void chooseContact() {
        List<String> options = new ArrayList<>();
        for (String f : DemoData.FRIENDS) {
            if (!"我".equals(f)) {
                options.add(f + "（App 好友）");
            }
        }
        options.add("輸入其他人的姓名和電話…");
        new MaterialAlertDialogBuilder(this)
                .setTitle("緊急聯絡人")
                .setItems(options.toArray(new String[0]), (dialog, which) -> {
                    if (which == options.size() - 1) {
                        typeContact();
                    } else {
                        String friend = options.get(which).replace("（App 好友）", "");
                        contactName = friend;
                        contactPhone = null;
                        contactUserId = demoFriendUserId(friend);
                        renderContact();
                    }
                })
                .show();
    }

    private void typeContact() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        form.setPadding(p, Ui.dp(this, 8), p, 0);
        TextInputLayout nameLayout = field("姓名", "", InputType.TYPE_CLASS_TEXT);
        TextInputLayout phoneLayout = field("手機", "", InputType.TYPE_CLASS_PHONE);
        form.addView(nameLayout);
        form.addView(phoneLayout, matchWrap(8));
        new MaterialAlertDialogBuilder(this)
                .setTitle("輸入緊急聯絡人")
                .setView(form)
                .setNegativeButton("取消", null)
                .setPositiveButton("確定", (dialog, which) -> {
                    String name = fieldText((TextInputEditText) nameLayout.getEditText()).trim();
                    String phone = fieldText((TextInputEditText) phoneLayout.getEditText()).trim();
                    if (name.isEmpty() || phone.isEmpty()) {
                        Toast.makeText(this, "姓名和手機都要填", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    contactName = name.length() > 20 ? name.substring(0, 20) : name;
                    contactPhone = phone.length() > 20 ? phone.substring(0, 20) : phone;
                    contactUserId = null;
                    renderContact();
                })
                .show();
    }

    private LinearLayout card(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(this, 14);
        card.setPadding(p, p, p, p);
        TextView t = text(title, 15, true, R.color.text_primary);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(t);
        card.setLayoutParams(matchWrap(12));
        return card;
    }
}

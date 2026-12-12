package com.sportmap.app.trip;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.event.EventDetailActivity;
import com.sportmap.app.footprint.JournalActivity;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 26 我的行程（工作包 I）：規劃新行程、即將出發（含天氣摘要與裝備進度）、已完成。
 * 行程從後端 GET /api/trips 載入，連不到後端時顯示示範行程（與後端 TripSeeder 相同）。
 * 長按行程卡片可以刪除（先確認）。每張卡片的天氣摘要用行程的地點和出發日期向 GET /api/weather 查；
 * 賽事卡片是工作包 J 的示範資料。
 *
 * Screen 26: my trips (work package I): plan a trip, upcoming trips with weather and gear progress, and
 * completed trips. Trips load from GET /api/trips, falling back to demo trips (same as the backend
 * TripSeeder). Long-press a trip to delete it after a confirmation. Each card's weather line comes from
 * GET /api/weather for the trip's place and start date; the event card is package J's demo data.
 */
public class TripListFragment extends Fragment {

    private static final String[] WEEKDAYS = {"週一", "週二", "週三", "週四", "週五", "週六", "週日"};
    // 卡片裡天氣摘要的標記，查到預報後找到它們更新 / Tags of a card's weather views, updated when the forecast arrives
    private static final String TAG_WEATHER_TEXT = "weather_text";
    private static final String TAG_WEATHER_ICON = "weather_icon";

    private LinearLayout list;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.list);
        // 先顯示示範行程，畫面不會空白；後端回來再換掉 / Show demo trips first so the screen is never blank
        render(demoTrips());
    }

    // 每次回到這頁都重新載入，剛規劃的行程才會出現 / Reload whenever the page shows, so a new trip appears
    @Override
    public void onResume() {
        super.onResume();
        loadTrips();
    }

    private void loadTrips() {
        ApiClient.create(TripApi.class).listTrips().enqueue(new Callback<List<Trip>>() {
            @Override
            public void onResponse(@NonNull Call<List<Trip>> call, @NonNull Response<List<Trip>> response) {
                if (isAdded() && response.isSuccessful() && response.body() != null) {
                    render(response.body());
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Trip>> call, @NonNull Throwable t) {
                // 連不到後端：保留示範行程 / Backend unreachable: keep the demo trips
            }
        });
    }

    private void render(List<Trip> trips) {
        Context c = requireContext();
        list.removeAllViews();

        MaterialButton plan = (MaterialButton) LayoutInflater.from(c).inflate(R.layout.item_primary_button, list, false);
        plan.setId(R.id.btn_plan_new);
        plan.setText("規劃新行程");
        plan.setIconResource(R.drawable.ic_plus);
        plan.setOnClickListener(v -> startActivity(new Intent(c, TripPlanActivity.class)));
        list.addView(plan);

        list.addView(heading("即將出發"));
        LinearLayout upcomingList = new LinearLayout(c);
        upcomingList.setId(R.id.list_upcoming_trips);
        upcomingList.setOrientation(LinearLayout.VERTICAL);
        list.addView(upcomingList);
        for (Trip t : trips) {
            if (!t.isDone()) {
                // 天氣摘要先顯示「讀取中」，loadCardWeather 查到預報再換掉 / The weather line says loading until loadCardWeather fills it
                View card = upcoming(t.title, t.sportType, withText(t.companions), whenText(t),
                        statusLabel(t.status), false, "讀取天氣中…",
                        "裝備 " + t.gearPacked + "/" + t.gearTotal, TripPlanActivity.class);
                loadCardWeather(card, t);
                if (t.isUnderWay()) {
                    // 出發中的行程打開行進中畫面 / A trip under way opens the on-trip screen
                    card.setOnClickListener(v -> startActivity(new Intent(c, TripLiveActivity.class)
                            .putExtra(TripLiveActivity.EXTRA_TRIP_ID, t.id)));
                } else {
                    // 還沒出發的行程打開「規劃行程」並帶入它的內容 / A planned trip opens the plan screen with its details
                    card.setOnClickListener(v -> startActivity(new Intent(c, TripPlanActivity.class)
                            .putExtra(TripPlanActivity.EXTRA_TRIP_ID, t.id)));
                }
                enableDelete(card, t);
                upcomingList.addView(card);
            }
        }
        // 示範資料：收藏的賽事（工作包 J）/ Demo data: a bookmarked event (package J)
        upcomingList.addView(upcoming("淡水河岸半程馬拉松", "RUN", "自己", "2027/1/10 週日 06:30 起跑",
                "賽事", true, "預報 25 天後提供", "裝備 2/6", EventDetailActivity.class));

        list.addView(heading("已完成"));
        LinearLayout doneList = new LinearLayout(c);
        doneList.setId(R.id.list_done_trips);
        doneList.setOrientation(LinearLayout.VERTICAL);
        list.addView(doneList);
        for (Trip t : trips) {
            if (t.isDone()) {
                View row = done(t.title, doneText(t), t.sportType);
                enableDelete(row, t);
                doneList.addView(row);
            }
        }
    }

    // ===== 卡片天氣 / Card weather =====

    // 用行程的地點和出發日期查預報，回來後更新這張卡片 / Fetch the forecast for the trip's place and date, then update its card
    private void loadCardWeather(View card, Trip t) {
        if (t.startAt == null || t.startAt.length() < 10) {
            return;
        }
        String date = t.startAt.substring(0, 10);
        TextView text = card.findViewWithTag(TAG_WEATHER_TEXT);
        ImageView icon = card.findViewWithTag(TAG_WEATHER_ICON);
        ApiClient.create(WeatherApi.class).forecast(t.placeId, date).enqueue(new Callback<Weather>() {
            @Override
            public void onResponse(@NonNull Call<Weather> call, @NonNull Response<Weather> response) {
                if (!isAdded() || response.body() == null) {
                    return;
                }
                Weather w = response.body();
                text.setText(weatherSummary(w, t.startAt));
                if (!w.hours.isEmpty()) {
                    icon.setImageResource(TripPlanActivity.weatherIcon(w.hours.get(TripPlanActivity.coveringIndex(w.hours, t.startAt))));
                }
            }

            @Override
            public void onFailure(@NonNull Call<Weather> call, @NonNull Throwable error) {
                if (isAdded()) {
                    text.setText("連不到後端，沒有天氣資料");
                }
            }
        });
    }

    /**
     * 卡片上的一行天氣：出發時段的天氣、當天最低～最高溫、最高降雨機率，例如「多雲時晴 6～10°C · 降雨 30%」。
     * 示範資料會標出來；沒有預報（太遠）就顯示說明。
     * One weather line for a card: conditions at the start time, the day's low to high, and the highest chance
     * of rain, e.g. 「多雲時晴 6～10°C · 降雨 30%」. Demo data says so; with no forecast (too far ahead) it explains why.
     */
    public static String weatherSummary(Weather w, String startAt) {
        if (w.hours == null || w.hours.isEmpty()) {
            return w.periodHours >= 12 ? "出發前 1 週內提供預報" : "出發前 3 天內提供預報";
        }
        Integer low = null;
        Integer high = null;
        int rain = 0;
        for (Weather.Hour h : w.hours) {
            Integer cold = h.coldest();
            if (cold != null && (low == null || cold < low)) {
                low = cold;
            }
            if (h.temperature != null && (high == null || h.temperature > high)) {
                high = h.temperature;
            }
            if (h.rainChance != null) {
                rain = Math.max(rain, h.rainChance);
            }
        }
        Weather.Hour atStart = w.hours.get(TripPlanActivity.coveringIndex(w.hours, startAt));
        String sky = atStart.weather != null ? atStart.weather + " " : "";
        String temps = low == null ? "" : (low.equals(high) || high == null ? low + "°C" : low + "～" + high + "°C");
        return sky + temps + " · 降雨 " + rain + "%" + (w.demo ? " · 示範資料" : "");
    }

    // ===== 長按刪除 / Long press to delete =====
    private void enableDelete(View card, Trip t) {
        card.setOnLongClickListener(v -> {
            confirmDelete(t);
            return true;
        });
        // 讓讀螢幕軟體也知道可以長按刪除 / Tell screen readers that a long press deletes
        card.setContentDescription(t.title + "，長按可刪除");
    }

    private void confirmDelete(Trip t) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("刪除行程？")
                .setMessage("「" + t.title + "」會從我的行程移除，刪除後無法復原。")
                .setNegativeButton("取消", null)
                .setPositiveButton("刪除", (dialog, which) -> deleteTrip(t))
                .show();
    }

    private void deleteTrip(Trip t) {
        ApiClient.create(TripApi.class).deleteTrip(t.id).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
                if (!isAdded()) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "已刪除「" + t.title + "」", Toast.LENGTH_SHORT).show();
                    loadTrips();
                } else {
                    Toast.makeText(requireContext(), "刪除失敗（" + response.code() + "）", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable error) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), "連不到後端，沒辦法刪除", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    // ===== 文字格式（測試會用）/ Text formats (used by tests) =====

    /** 「和小美、大熊」，沒有同行人就是「自己」/ "With …", or 自己 (alone) when there are no companions */
    public static String withText(@Nullable String companions) {
        return companions == null || companions.trim().isEmpty() ? "自己" : "和" + companions;
    }

    /** 「12/19 週六 05:00 出發 · 預計 08:13 下山」；登山以外寫「結束」/ Start and planned return; 結束 (end) for non-hikes */
    public static String whenText(Trip t) {
        LocalDateTime start = LocalDateTime.parse(t.startAt);
        LocalDateTime back = LocalDateTime.parse(t.returnAt);
        return start.getMonthValue() + "/" + start.getDayOfMonth() + " " + WEEKDAYS[start.getDayOfWeek().getValue() - 1]
                + " " + TripPlanActivity.hhmm(start.getHour() * 60 + start.getMinute()) + " 出發 · 預計 "
                + TripPlanActivity.hhmm(back.getHour() * 60 + back.getMinute()) + ("HIKE".equals(t.sportType) ? " 下山" : " 結束");
    }

    /** 「10/04 · 2 時 30 分」/ Date and duration of a finished trip */
    public static String doneText(Trip t) {
        LocalDateTime start = LocalDateTime.parse(t.startAt);
        long minutes = Duration.between(start, LocalDateTime.parse(t.returnAt)).toMinutes();
        return String.format(Locale.US, "%02d/%02d · %d 時 %d 分", start.getMonthValue(), start.getDayOfMonth(),
                minutes / 60, minutes % 60);
    }

    static String statusLabel(String status) {
        switch (status == null ? "" : status) {
            case "ACTIVE":
                return "進行中";
            case "OVERDUE":
                return "已逾時";
            case "NOTIFIED":
                return "已通知聯絡人";
            default:
                return "已規劃";
        }
    }

    /** 示範行程，與後端 TripSeeder 相同 / Demo trips, the same as the backend TripSeeder */
    public static List<Trip> demoTrips() {
        List<Trip> trips = new ArrayList<>();
        trips.add(demo(1, 4, "七星山 主東峰", "HIKE", "2026-10-04T08:00:00", "2026-10-04T10:30:00", null, 6, 6, "DONE"));
        trips.add(demo(2, 11, "太魯閣峽谷 騎車", "BIKE", "2026-11-15T09:00:00", "2026-11-15T10:40:00", null, 5, 5, "DONE"));
        trips.add(demo(3, 1, "合歡山主峰 雪季二訪", "HIKE", "2026-12-19T05:00:00", "2026-12-19T08:13:00", "小美、大熊", 5, 8, "PLANNED"));
        return trips;
    }

    // id、地點 id、名稱、運動、出發、結束、同行人、裝備、狀態 / Id, place id, title, sport, start, end, companions, gear, status
    private static Trip demo(long id, long placeId, String title, String sport, String start, String back, String with,
                             int packed, int total, String status) {
        Trip t = new Trip();
        t.id = id;
        t.placeId = placeId;
        t.title = title;
        t.sportType = sport;
        t.startAt = start;
        t.returnAt = back;
        t.companions = with;
        t.gearPacked = packed;
        t.gearTotal = total;
        t.status = status;
        return t;
    }

    private TextView heading(String s) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
        t.setPadding(0, Ui.dp(requireContext(), 18), 0, 0);
        return t;
    }

    private View upcoming(String title, String sport, String with, String when, String tag, boolean isEvent,
                          String weather, String gear, Class<?> target) {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 14);
        card.setPadding(p, p, p, p);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> startActivity(new Intent(c, target)));

        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(c);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(sport));
        top.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8)));
        TextView meta = small(Sports.label(sport) + " · " + with, R.color.text_secondary);
        meta.setPadding(Ui.dp(c, 6), 0, 0, 0);
        top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tagView = small(tag, R.color.text_primary);
        if (isEvent) {
            tagView.setBackground(Ui.rounded(Ui.color(c, R.color.rarity_legendary_bg), Ui.dp(c, 10)));
            tagView.setTextColor(Ui.color(c, R.color.rarity_legendary));
        } else if ("已逾時".equals(tag) || "已通知聯絡人".equals(tag)) {
            // 緊急狀態用緊急色，一定搭配文字 / Emergency states use the emergency color, always with text
            tagView.setBackground(Ui.rounded(Ui.color(c, R.color.status_emergency), Ui.dp(c, 10)));
            tagView.setTextColor(Ui.color(c, R.color.text_on_dark));
        } else {
            Ui.verifyTag(tagView, true, tag);
        }
        tagView.setPadding(Ui.dp(c, 8), Ui.dp(c, 2), Ui.dp(c, 8), Ui.dp(c, 2));
        top.addView(tagView);
        card.addView(top);

        TextView t = small(title, R.color.text_primary);
        t.setTextSize(17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(t);
        TextView w = small(when, R.color.text_secondary);
        w.setTextSize(13);
        w.setPadding(0, Ui.dp(c, 2), 0, 0);
        card.addView(w);

        // 天氣摘要＋裝備進度 / Weather summary and gear progress
        LinearLayout box = new LinearLayout(c);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackgroundResource(R.drawable.bg_box);
        box.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        ImageView sun = new ImageView(c);
        sun.setTag(TAG_WEATHER_ICON);
        sun.setImageResource(R.drawable.ic_sun);
        Ui.tint(sun, R.color.status_backfill_dot);
        box.addView(sun, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        TextView wt = small(weather, R.color.text_primary);
        wt.setTag(TAG_WEATHER_TEXT);
        wt.setTextSize(13);
        wt.setPadding(Ui.dp(c, 10), 0, 0, 0);
        box.addView(wt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(small(gear, R.color.text_secondary));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(c, 10);
        card.addView(box, blp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private View done(String title, String when, String sport) {
        Context c = requireContext();
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg = Ui.rounded(0x00000000, Ui.dp(c, 14));
        bg.setStroke(Ui.dp(c, 1), Ui.color(c, R.color.border));
        row.setBackground(bg);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
        row.setClickable(true);
        row.setOnClickListener(v -> startActivity(new Intent(c, JournalActivity.class)));
        View dot = new View(c);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(sport));
        row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8)));
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(c, 12), 0, 0, 0);
        TextView t = small(title, R.color.text_primary);
        t.setTextSize(15);
        texts.addView(t);
        texts.addView(small(when, R.color.text_secondary));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(small("已寫日誌", R.color.status_verified_text));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 10);
        row.setLayoutParams(lp);
        return row;
    }

    private TextView small(String s, int colorRes) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(Ui.color(requireContext(), colorRes));
        return t;
    }
}

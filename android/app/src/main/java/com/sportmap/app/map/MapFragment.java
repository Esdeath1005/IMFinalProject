package com.sportmap.app.map;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInActivity;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 1 地圖首頁（工作包 C）。地圖是手繪台灣輪廓（TaiwanMapView），與 UI 原型相同。
 * 地點從後端載入，連不到後端時改用示範資料；「已點亮」目前用示範資料，等工作包 D 的打卡 API。
 * 上方的縣市完成度 = 有點亮地點的縣市數 / 有地點的縣市數（本島 19 縣市）。
 *
 * Screen 1: map home (work package C).
 * Places come from the backend, falling back to demo data; "lit" status is demo data until package D's check-in API exists.
 * The county progress at the top = counties with a lit place / counties that have places (19 on the main island).
 */
public class MapFragment extends Fragment {

    private TaiwanMapView mapView;
    private ChipGroup chipGroup;
    private View cardSelected;
    private TextView textSelectedName;
    private TextView textSelectedInfo;
    private ImageView imageSelectedIcon;

    private final List<Place> places = new ArrayList<>();

    // 載入過的地點先留著，切回地圖分頁時不用重新載入 / Keep loaded places so returning to the tab does not reload
    private static List<Place> cachedPlaces;
    private static boolean cachedIsDemo;
    // 「連不到後端」只提示一次 / Show the "backend unreachable" notice only once
    private static boolean demoNoticeShown;
    private String sportFilter = null;   // null = 全部 / all
    private Place selected;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mapView = view.findViewById(R.id.map_view);
        chipGroup = view.findViewById(R.id.chip_group_sport);
        cardSelected = view.findViewById(R.id.card_selected);
        textSelectedName = view.findViewById(R.id.text_selected_name);
        textSelectedInfo = view.findViewById(R.id.text_selected_info);
        imageSelectedIcon = view.findViewById(R.id.image_selected_icon);

        mapView.setOnPinClickListener(this::select);
        legendDot(view.findViewById(R.id.legend_lit), R.color.forest);
        legendDot(view.findViewById(R.id.legend_unvisited), R.color.pin_unvisited);
        setUpChips();

        view.findViewById(R.id.btn_check_in).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CheckInActivity.class)
                        .putExtra(CheckInActivity.EXTRA_PLACE_NAME, selected != null ? selected.name : "合歡山主峰")));
        view.findViewById(R.id.btn_view_place).setOnClickListener(v -> openPlaceDetail());
        view.findViewById(R.id.btn_trips).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), com.sportmap.app.trip.TripsActivity.class)));

        loadPlaces(view);
    }

    // 圖例前面的小圓點 / Small dot in front of a legend label
    private void legendDot(TextView label, int colorRes) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Ui.color(requireContext(), colorRes));
        int size = Ui.dp(requireContext(), 10);
        dot.setSize(size, size);
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
    }

    // 建立「全部、登山、水上、路跑、自行車」篩選按鈕 / Build the sport filter chips
    private void setUpChips() {
        addChip("全部", null, true);
        for (String sport : Sports.ORDER) {
            addChip(Sports.label(sport), sport, false);
        }
    }

    private void addChip(String label, String sport, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, chipGroup, false);
        chip.setText(label);
        chip.setChecked(checked);
        chip.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) {
                sportFilter = sport;
                refreshMarkers();
            }
        });
        chipGroup.addView(chip);
    }

    // 向後端要地點，失敗就用示範資料 / Load places from the backend, or demo data on failure
    private void loadPlaces(View root) {
        if (reuseCache(cachedPlaces, cachedIsDemo)) {
            showPlaces(root, cachedPlaces, false);
            return;
        }
        ApiClient.create(PlaceApi.class).listPlaces().enqueue(new Callback<List<Place>>() {
            @Override
            public void onResponse(@NonNull Call<List<Place>> call, @NonNull Response<List<Place>> response) {
                if (!isAdded()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    showPlaces(root, response.body(), false);
                } else {
                    showPlaces(root, DemoData.places(), true);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Place>> call, @NonNull Throwable t) {
                if (isAdded()) {
                    showPlaces(root, DemoData.places(), true);
                }
            }
        });
    }

    /**
     * 上次從後端拿到的地點才重用；上次是示範資料（後端沒開）就再問一次後端，開了後端不用重開 App。
     * Reuse only places that came from the backend; after demo data (backend down) ask again, so starting the
     * backend later needs no app restart.
     */
    public static boolean reuseCache(@Nullable List<Place> cached, boolean cachedWasDemo) {
        return cached != null && !cachedWasDemo;
    }

    private void showPlaces(View root, List<Place> loaded, boolean isDemo) {
        cachedPlaces = new ArrayList<>(loaded);
        cachedIsDemo = isDemo;
        places.clear();
        places.addAll(loaded);
        int lit = 0;
        for (Place p : places) {
            if (isLit(p)) {
                lit++;
            }
        }
        ((TextView) root.findViewById(R.id.text_lit_count)).setText("已點亮 " + lit + " / " + places.size() + " 個地點");
        ((TextView) root.findViewById(R.id.text_county_count)).setText(countyProgress(places));
        ProgressBar progress = root.findViewById(R.id.progress_lit);
        progress.setMax(Math.max(1, places.size()));
        progress.setProgress(lit);
        if (isDemo && !demoNoticeShown) {
            demoNoticeShown = true;
            Toast.makeText(requireContext(), "連不到後端，先顯示示範資料", Toast.LENGTH_SHORT).show();
        }
        refreshMarkers();
    }

    /**
     * 縣市完成度：有點亮至少一個地點的縣市數 / 有地點的縣市數，例如「3 / 19」。
     * County progress: counties with at least one lit place / counties that have places, e.g. "3 / 19".
     */
    public static String countyProgress(List<Place> all) {
        Set<String> counties = new HashSet<>();
        Set<String> litCounties = new HashSet<>();
        for (Place p : all) {
            counties.add(p.county);
            if (DemoData.LIT_PLACES.contains(p.name)) {
                litCounties.add(p.county);
            }
        }
        return litCounties.size() + " / " + counties.size();
    }

    private boolean isLit(Place p) {
        return DemoData.LIT_PLACES.contains(p.name);
    }

    // 依篩選更新地圖上的 pin / Update the pins shown for the current filter
    private void refreshMarkers() {
        List<Place> shown = new ArrayList<>();
        List<Boolean> lit = new ArrayList<>();
        for (Place p : places) {
            if (sportFilter == null || sportFilter.equals(p.sportType)) {
                shown.add(p);
                lit.add(isLit(p));
            }
        }
        mapView.setPlaces(shown, lit);
        if (selected != null && !shown.contains(selected)) {
            cardSelected.setVisibility(View.GONE);
            selected = null;
            mapView.setSelected(null);
        }
    }

    // 點 pin 後顯示下方卡片 / Show the bottom card for a tapped pin
    private void select(Place p) {
        selected = p;
        boolean lit = isLit(p);
        textSelectedName.setText(p.name);
        textSelectedInfo.setText(p.county + " · " + Sports.label(p.sportType) + " · " + (lit ? "已點亮" : "尚未造訪"));
        Ui.tint(imageSelectedIcon, lit ? R.color.forest : R.color.text_secondary);
        mapView.setSelected(p);
        // 卡片從下方滑入 / Slide the card up into view
        if (cardSelected.getVisibility() != View.VISIBLE) {
            cardSelected.setVisibility(View.VISIBLE);
            cardSelected.setAlpha(0f);
            cardSelected.setTranslationY(Ui.dp(requireContext(), 24));
            cardSelected.animate().alpha(1f).translationY(0f).setDuration(200).start();
        }
    }

    private void openPlaceDetail() {
        if (selected == null) {
            return;
        }
        startActivity(new Intent(requireContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_ID, selected.id)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, selected.name)
                .putExtra(PlaceDetailActivity.EXTRA_COUNTY, selected.county)
                .putExtra(PlaceDetailActivity.EXTRA_SPORT, selected.sportType)
                .putExtra(PlaceDetailActivity.EXTRA_LIT, isLit(selected)));
    }
}

package com.sportmap.app.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInApi;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.gamification.GamificationModels.Badge;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import java.util.Arrays;
import java.util.Collections;

/**
 * 畫面 34 徽章地圖，以及地點詳情的造訪紀錄、徽章、願望按鈕。
 * Screen 34 (badge map), and the visits, badges and wish button on the place detail screen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class BadgeMapTest {

    private static String text(View root, int id) {
        return ((TextView) root.findViewById(id)).getText().toString();
    }

    private static BadgeMapActivity open(String code) {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), BadgeMapActivity.class)
                .putExtra(BadgeMapActivity.EXTRA_CODE, code);
        return Robolectric.buildActivity(BadgeMapActivity.class, intent).setup().get();
    }

    private static View root(android.app.Activity a) {
        return a.findViewById(android.R.id.content);
    }

    @Test
    public void demoBadgesSwitchAndPinsOpenPlaces() {
        BadgeMapActivity a = open(null);
        assertEquals(View.VISIBLE, a.findViewById(R.id.text_demo_label).getVisibility());
        assertEquals("北部制霸", text(root(a), R.id.text_badge_name));
        assertEquals("7 / 10", text(root(a), R.id.text_badge_progress));
        assertEquals("再去 3 個地點就能拿到", text(root(a), R.id.text_hint_title));
        ViewGroup chips = a.findViewById(R.id.row_badge_chips);
        assertEquals(6, chips.getChildCount());

        // 點一個還沒去的地點 → 查看 → 地點詳情 / Tap a place still to visit, then open it
        TaiwanMapView map = a.findViewById(R.id.badge_map_view);
        map.tapPlace(DemoData.place(17));
        assertEquals("拉拉山巨木步道", text(root(a), R.id.text_hint_title));
        assertTrue(text(root(a), R.id.text_hint).endsWith("去這裡會前進一步"));
        a.findViewById(R.id.btn_view_badge_place).performClick();
        assertEquals(17, Shadows.shadowOf(a).getNextStartedActivity().getLongExtra(PlaceDetailActivity.EXTRA_ID, 0));

        for (int i = 0; i < 6; i++) {
            ((ViewGroup) a.findViewById(R.id.row_badge_chips)).getChildAt(i).performClick();
            assertEquals(View.GONE, a.findViewById(R.id.btn_view_badge_place).getVisibility());
        }
        assertEquals("夜行者", text(root(a), R.id.text_badge_name));
        assertEquals("已獲得", text(root(a), R.id.text_badge_progress));
    }

    @Test
    public void opensWithTheRequestedBadge() {
        assertEquals("海洋之子", text(root(open("OCEAN_CHILD")), R.id.text_badge_name));
        // 示範裡沒有的徽章：先看第一枚 / Not among the demo badges: the first one
        assertEquals("北部制霸", text(root(open("NOT_THERE")), R.id.text_badge_name));
    }

    @Test
    public void backendDataReplacesTheDemo() {
        BadgeMapActivity a = open(null);
        Badge b = new Badge();
        b.code = "BIKE_2000";
        b.name = "兩千里騎士";
        b.rarityLabel = "史詩";
        BadgePlacesApi.BadgePlaces data = new BadgePlacesApi.BadgePlaces();
        data.code = b.code;
        data.name = b.name;
        data.rarityLabel = b.rarityLabel;
        data.description = "自行車累積 2,000 km";
        data.current = 450;
        data.target = 2000;
        data.unit = "km";
        data.places = Arrays.asList(new BadgePlacesApi.Item(10, true), new BadgePlacesApi.Item(11, false),
                new BadgePlacesApi.Item(9999, true));   // App 不認得的地點略過 / An unknown place is skipped
        a.showBackend(Collections.singletonList(b), data);
        assertEquals(View.GONE, a.findViewById(R.id.text_demo_label).getVisibility());
        assertEquals("450 / 2,000", text(root(a), R.id.text_badge_progress));
        assertEquals("還差 1,550 km就能拿到", text(root(a), R.id.text_hint_title));
        assertEquals("徽章地圖，2 個地點有關，已算進 1 個",
                a.findViewById(R.id.badge_map_view).getContentDescription().toString());
        data.unit = null;   // 後端沒給單位也不會出錯 / A missing unit is fine
        a.showBackend(Collections.singletonList(b), data);
        assertEquals("還差 1,550 就能拿到", text(root(a), R.id.text_hint_title));
    }

    private static PlaceDetailActivity place(long id, boolean lit) {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_ID, id)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, DemoData.place(id).name)
                .putExtra(PlaceDetailActivity.EXTRA_COUNTY, DemoData.place(id).county)
                .putExtra(PlaceDetailActivity.EXTRA_SPORT, DemoData.place(id).sportType)
                .putExtra(PlaceDetailActivity.EXTRA_LIT, lit);
        return Robolectric.buildActivity(PlaceDetailActivity.class, intent).setup().get();
    }

    @Test
    public void placeDetailShowsRealVisits() {
        PlaceDetailActivity a = place(1, true);
        assertEquals("造訪紀錄 · 3 次（示範資料）", text(root(a), R.id.text_visits_title));
        CheckInApi.Entry e = new CheckInApi.Entry();
        e.method = "PHOTO";
        e.verified = true;
        e.visitNumber = 2;
        e.checkedInAt = "2026-12-20T06:42:00";
        a.showVisits(Collections.singletonList(e), false);
        View list = a.findViewById(R.id.list_visits);
        assertEquals("造訪紀錄 · 1 次", text(root(a), R.id.text_visits_title));
        assertEquals("2026/12/20", text(list, R.id.text_date));
        assertEquals("第 2 次造訪", text(list, R.id.text_note));
        assertEquals("照片已驗證", text(list, R.id.text_tag));
        a.showVisits(Collections.emptyList(), false);
        assertEquals("造訪紀錄 · 0 次", text(root(a), R.id.text_visits_title));
    }

    @Test
    public void placeDetailBadgesOpenTheBadgeMap() {
        PlaceDetailActivity a = place(5, false);   // 小琉球浮潛 / Xiaoliuqiu snorkelling
        assertEquals("海洋之子", text(a.findViewById(R.id.row_badges), R.id.text_name));
        assertEquals(View.VISIBLE, a.findViewById(R.id.text_badges_demo).getVisibility());
        a.findViewById(R.id.link_badge_map).performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals("OCEAN_CHILD", next.getStringExtra(BadgeMapActivity.EXTRA_CODE));
    }

    @Test
    public void wishIsNeverFaked() {
        PlaceDetailActivity a = place(2, false);
        MaterialButton button = a.findViewById(R.id.btn_wish);
        button.performClick();   // 沒登入 / Signed out
        assertEquals("登入並連上後端後，才能加入願望清單", ShadowToast.getTextOfLatestToast());
        assertEquals("加入願望", button.getText().toString());
        assertEquals("願望清單還沒開放，這次沒有存起來", WishSheet.problem(new ApiError(404, null, null, null)));
        assertFalse(WishSheet.problem(ApiError.network()).contains("還沒開放"));
    }

    @Test
    public void wishSheetPicksYearAndMonth() {
        com.sportmap.app.common.network.Session.signIn("test-token", 1, "trail", "測試");
        try {
            PlaceDetailActivity a = place(2, false);
            a.findViewById(R.id.btn_wish).performClick();
            android.app.Dialog sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog();
            ViewGroup years = sheet.findViewById(R.id.chips_wish_year);
            ViewGroup months = sheet.findViewById(R.id.chips_wish_month);
            TextView save = sheet.findViewById(R.id.btn_save_wish);
            int next = java.time.LocalDate.now().getYear() + 1;
            years.getChildAt(1).performClick();
            assertEquals(12, months.getChildCount());
            months.getChildAt(2).performClick();
            assertEquals("加入 " + next + " 年 3 月的願望", save.getText().toString());
            months.getChildAt(2).performClick();   // 再點一次取消月份 / Tap again to clear the month
            assertEquals("加入 " + next + " 年的願望", save.getText().toString());
        } finally {
            com.sportmap.app.common.network.Session.clear();
        }
    }
}

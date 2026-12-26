package com.sportmap.app.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.sportmap.app.FakeBackend;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Session;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.time.LocalDate;

/**
 * 有後端時的地圖、徽章地圖、地點詳情；第 3、4 份還沒做好的 API 用規格裡的 JSON 模擬（docs/WORK_PACKAGES_2.md）。
 * The map, badge map and place detail with a backend; APIs shares 3 and 4 have not built yet answer the JSON in their
 * specs (docs/WORK_PACKAGES_2.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class WithBackendTest {

    private static final int YEAR = LocalDate.now().getYear();
    private static final String PLACES = "[{\"id\":1,\"name\":\"合歡山主峰\",\"county\":\"南投縣\",\"sportType\":\"HIKE\",\"latitude\":24.14,\"longitude\":121.27},"
            + "{\"id\":5,\"name\":\"小琉球浮潛\",\"county\":\"屏東縣\",\"sportType\":\"WATER\",\"latitude\":22.34,\"longitude\":120.37},"
            + "{\"id\":40,\"name\":\"後台新增的步道\",\"county\":\"台中市\",\"sportType\":\"HIKE\",\"latitude\":24.2,\"longitude\":120.9}]";

    private FakeBackend backend;

    @Before
    public void start() {
        backend = FakeBackend.start(1).on("GET /api/places", PLACES);
    }

    @After
    public void stop() {
        FakeBackend.stop();
    }

    private static String text(Activity a, int id) {
        return ((TextView) a.findViewById(id)).getText().toString();
    }

    private static <T extends Activity> ActivityController<T> open(Class<T> type, Intent extras) {
        ActivityController<T> c = Robolectric.buildActivity(type,
                new Intent(ApplicationProvider.getApplicationContext(), type).putExtras(extras)).setup();
        ShadowLooper.idleMainLooper();
        return c;
    }

    // 離開再回來，像是打完卡返回 / Leave and return, as after a check-in
    private static void comeBack(ActivityController<?> c) {
        c.pause().stop().restart().start().resume();
        ShadowLooper.idleMainLooper();
    }

    private static String badge(String code, String name) {
        return "{\"code\":\"" + code + "\",\"name\":\"" + name + "\",\"rarityLabel\":\"稀有\",\"icon\":\"star\",\"current\":1,\"target\":5}";
    }

    private void badgeApis() {
        backend.on("GET /api/achievements", "{\"badges\":[" + badge("FIRST_LIGHT", "初次點亮") + "," + badge("HUNDRED", "百次足跡") + "]}");
        for (String[] b : new String[][]{{"FIRST_LIGHT", "初次點亮"}, {"HUNDRED", "百次足跡"}}) {
            backend.on("GET /api/achievements/" + b[0] + "/places", "{\"code\":\"" + b[0] + "\",\"name\":\"" + b[1]
                    + "\",\"description\":\"說明\",\"rarityLabel\":\"稀有\",\"current\":1,\"target\":5,\"unit\":\"次\",\"earned\":false,"
                    + "\"anyPlace\":false,\"places\":[{\"placeId\":1,\"lit\":true},{\"placeId\":5,\"lit\":false}]}");
        }
    }

    @Test
    public void badgeMapOpensTheRequestedBadgeEvenIfTheDemoLacksIt() {
        badgeApis();
        BadgeMapActivity a = open(BadgeMapActivity.class, new Intent().putExtra(BadgeMapActivity.EXTRA_CODE, "HUNDRED")).get();
        assertEquals("百次足跡", text(a, R.id.text_badge_name));
        assertEquals(View.GONE, a.findViewById(R.id.text_demo_label).getVisibility());
        assertEquals("徽章地圖，2 個地點有關，已算進 1 個", a.findViewById(R.id.badge_map_view).getContentDescription().toString());
    }

    @Test
    public void lateListOfPlacesDoesNotCancelATap() {
        badgeApis();
        ActivityController<BadgeMapActivity> c = open(BadgeMapActivity.class, new Intent());
        BadgeMapActivity a = c.get();
        assertEquals("初次點亮", text(a, R.id.text_badge_name));
        // 先點徽章、地點清單才回來，最後徽章的回應才到 / Tap a badge, then the places answer, then the badge's own answer
        backend.hold("GET /api/achievements/HUNDRED/places");
        ((ViewGroup) a.findViewById(R.id.row_badge_chips)).getChildAt(1).performClick();
        a.showBackendPlaces(java.util.Collections.singletonList(com.sportmap.app.common.demo.DemoData.place(1)));
        backend.letGo();
        assertEquals("百次足跡", text(a, R.id.text_badge_name));
    }

    @Test
    public void checkInLightsTheMapOnReturn() {
        backend.on("GET /api/checkins/lit-places", "[]");
        ActivityController<MainActivity> c = open(MainActivity.class, new Intent());
        assertEquals("已點亮 0 / 3 個地點", text(c.get(), R.id.text_lit_count));
        backend.on("GET /api/checkins/lit-places", "[5]");
        comeBack(c);
        assertEquals("已點亮 1 / 3 個地點", text(c.get(), R.id.text_lit_count));
        assertEquals("1 / 3", text(c.get(), R.id.text_county_count));

        // 換一個帳號（後端還沒回答點亮）不能看到上一個人的 / Another account never sees the previous one's lit places
        Session.signIn("other-token", 2, "friend", "別人");
        backend.on("GET /api/checkins/lit-places", "offline");
        assertNotEquals("已點亮 1 / 3 個地點", text(open(MainActivity.class, new Intent()).get(), R.id.text_lit_count)
                + MapFragment.isLitNow(place(5)));
        assertEquals(false, MapFragment.isLitNow(place(5)));
        Session.signIn("test-token", 1, "trail", "測試");
        assertEquals(true, MapFragment.isLitNow(place(5)));
    }

    private static com.sportmap.app.common.model.Place place(long id) {
        return com.sportmap.app.common.demo.DemoData.place(id);
    }

    @Test
    public void placeKnownOnlyByNameIsFoundThroughItsCheckIns() {
        backend.on("GET /api/checkins", "[{\"id\":9,\"placeId\":40,\"placeName\":\"後台新增的步道\",\"method\":\"MANUAL\",\"verified\":false,"
                + "\"visitNumber\":1,\"checkedInAt\":\"2026-12-20T06:42:00\"},{\"id\":8,\"placeId\":1,\"placeName\":\"合歡山主峰\",\"method\":\"GPS\"}]");
        backend.on("GET /api/places/40", "{\"id\":40,\"name\":\"後台新增的步道\",\"county\":\"台中市\",\"township\":\"和平區\",\"sportType\":\"HIKE\"}");
        PlaceDetailActivity a = open(PlaceDetailActivity.class, new Intent().putExtra(PlaceDetailActivity.EXTRA_NAME, "後台新增的步道")).get();
        assertEquals("造訪紀錄 · 1 次", text(a, R.id.text_visits_title));
        assertEquals("台中市 · 和平區 · 登山", text(a, R.id.text_subtitle));
        a.findViewById(R.id.btn_plan_trip).performClick();
        assertEquals(40, Shadows.shadowOf(a).getNextStartedActivity()
                .getLongExtra(com.sportmap.app.trip.TripPlanActivity.EXTRA_PLACE_ID, 0));
    }

    @Test
    public void placeWithoutCheckInsStopsLoading() {
        backend.on("GET /api/checkins", "[]");
        PlaceDetailActivity a = open(PlaceDetailActivity.class, new Intent().putExtra(PlaceDetailActivity.EXTRA_NAME, "沒有的地點")).get();
        assertEquals("造訪紀錄 · 0 次", text(a, R.id.text_visits_title));
    }

    @Test
    public void noRealForecastShowsNoNumber() {
        backend.on("GET /api/checkins", "[]");
        PlaceDetailActivity a = openPlace5().get();
        ViewGroup stats = a.findViewById(R.id.row_stats);
        View last = stats.getChildAt(stats.getChildCount() - 1);
        assertEquals("今日天氣", ((TextView) last.findViewById(R.id.text_label)).getText().toString());
        assertEquals("—", ((TextView) last.findViewById(R.id.text_value)).getText().toString());
    }

    private ActivityController<PlaceDetailActivity> openPlace5() {
        return open(PlaceDetailActivity.class, new Intent().putExtra(PlaceDetailActivity.EXTRA_ID, 5L)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, "小琉球浮潛").putExtra(PlaceDetailActivity.EXTRA_LIT, false));
    }

    private void wishes(String thisYear, String nextYear) {
        backend.on("GET /api/wishes?year=" + YEAR, thisYear).on("GET /api/wishes?year=" + (YEAR + 1), nextYear);
    }

    @Test
    public void wishButtonFollowsTheBackend() {
        String none = "{\"wishes\":[]}";
        String open = "{\"wishes\":[{\"id\":3,\"placeId\":5,\"targetYear\":" + (YEAR + 1) + ",\"targetMonth\":3,\"fulfilledAt\":null}]}";
        backend.on("GET /api/checkins", "[]").on("POST /api/wishes",
                "{\"id\":3,\"placeId\":5,\"targetYear\":" + (YEAR + 1) + ",\"targetMonth\":3,\"fulfilledAt\":null}");
        wishes(none, none);
        ActivityController<PlaceDetailActivity> c = openPlace5();
        assertEquals("加入願望", text(c.get(), R.id.btn_wish));

        c.get().findViewById(R.id.btn_wish).performClick();
        ShadowDialog.getLatestDialog().findViewById(R.id.btn_save_wish).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("願望 " + (YEAR + 1) + "/3", text(c.get(), R.id.btn_wish));
        assertEquals("已加入願望清單", ShadowToast.getTextOfLatestToast());

        wishes(none, open);
        comeBack(c);
        assertEquals("願望 " + (YEAR + 1) + "/3", text(c.get(), R.id.btn_wish));

        // 查詢失敗：維持原樣 / A failed query changes nothing
        backend.on("GET /api/wishes?year=" + (YEAR + 1), "offline");
        comeBack(c);
        assertEquals("願望 " + (YEAR + 1) + "/3", text(c.get(), R.id.btn_wish));

        // 去過了 → 已實現 / Visited, so fulfilled
        wishes(none, open.replace("null", "\"" + YEAR + "-12-26T08:00:00\""));
        comeBack(c);
        assertEquals("加入願望", text(c.get(), R.id.btn_wish));
    }

    @Test
    public void removingAWishThatIsAlreadyGone() {
        backend.on("GET /api/checkins", "[]");
        wishes("{\"wishes\":[{\"id\":3,\"placeId\":5,\"targetYear\":" + YEAR + "}]}", "{\"wishes\":[]}");
        PlaceDetailActivity a = openPlace5().get();
        assertEquals("願望 " + YEAR, text(a, R.id.btn_wish));
        a.findViewById(R.id.btn_wish).performClick();
        ShadowLooper.idleMainLooper();
        ((androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(backend.requests.contains("DELETE /api/wishes/3"));
        assertEquals("這個願望已經不在清單裡了", ShadowToast.getTextOfLatestToast());
        assertEquals("加入願望", text(a, R.id.btn_wish));
    }
}

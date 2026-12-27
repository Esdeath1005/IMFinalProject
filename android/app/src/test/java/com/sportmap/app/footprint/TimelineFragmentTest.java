package com.sportmap.app.footprint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.FakeCall;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInApi;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import retrofit2.Response;

/**
 * 足跡時間軸測試：後端用假的，不用開模擬器。
 * Footprints timeline tests with a fake backend; no emulator needed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class TimelineFragmentTest {

    private final CheckInApi real = TimelineFragment.api;
    private LinearLayout list;
    private MainActivity activity;

    @After
    public void tearDown() {
        TimelineFragment.api = real;
    }

    @Test
    public void showsCheckInsFromBackend() {
        open(Response.success(Arrays.asList(
                entry("合歡山主峰", "HIKE", "GPS", true, 39, 2, "2026-12-10T22:17:22.5976"),
                withJournal(entry("合歡山主峰", "HIKE", "GPS", true, 30, 1, "2026-12-01T08:00:00"), "雪季登頂"),
                entry("七星山", "HIKE", "PHOTO", true, 63, 1, "2026-12-09T06:42:00"),
                entry("合歡山主峰", "HIKE", "MANUAL", false, null, 1, "2024-07-12T12:00:00"))));
        List<String> texts = texts(list);
        // 月份標題 + 3 筆 / Month headers plus three rows
        assertTrue(texts.contains("2026 年 12 月"));
        assertTrue(texts.contains("2024 年 7 月"));
        assertTrue(texts.contains("第 2 次造訪"));
        assertTrue(texts.contains("雪季登頂"));   // 有日誌就顯示日誌標題 / Journal title when written
        assertTrue(texts.contains("GPS 已驗證"));
        assertTrue(texts.contains("照片驗證"));
        assertTrue(texts.contains("補登"));
        assertTrue(texts.contains("22:17 打卡    距地點 39 m"));
        assertTrue(texts.contains("沒有定位資料"));
        assertTrue(texts.contains("週四"));   // 2026-12-10 是星期四 / is a Thursday
        View photos = list.getChildAt(1).findViewById(R.id.text_photos);
        // 點一筆會帶打卡 id 開日誌 / Tapping a row opens its journal with the check-in id
        list.getChildAt(1).performClick();
        android.content.Intent next = org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(7L, next.getLongExtra(JournalActivity.EXTRA_CHECKIN_ID, 0));
        assertEquals(View.GONE, photos.getVisibility());
    }

    @Test
    public void emptyBackendShowsHint() {
        open(Response.success(new ArrayList<>()));
        assertEquals(1, list.getChildCount());
        assertTrue(texts(list).contains("還沒有打卡紀錄，到地圖打第一次卡吧"));
    }

    @Test
    public void backendDownShowsDemoData() {
        open(null);
        assertTrue(texts(list).contains("雪季登頂"));
    }

    // 年度回顧和去年今天還沒接後端，後端正常時也要標示範資料
    // The year review and on-this-day cards are not wired up yet, so they stay labeled even with a working backend
    @Test
    public void unfinishedCardsAreLabeledAsDemo() {
        open(Response.success(new ArrayList<>()));
        List<String> texts = texts(activity.findViewById(R.id.footprints_container));
        assertTrue(texts.contains("年度回顧已完成 · 示範資料"));
        assertTrue(texts.contains("去年今天 · 2025/12/05 · 示範資料"));

        YearReviewActivity review = Robolectric.buildActivity(YearReviewActivity.class).setup().get();
        for (int page = 1; page <= 5; page++) {
            assertEquals("2026 年度回顧 · " + page + " / 5 · 示範資料",
                    ((TextView) review.findViewById(R.id.text_page)).getText().toString());
            review.findViewById(R.id.btn_next_page).performClick();
        }
    }

    @Test
    public void filterBySportKeepsBackendRows() {
        open(Response.success(Arrays.asList(
                entry("合歡山主峰", "HIKE", "GPS", true, 39, 1, "2026-12-10T08:00:00"),
                entry("大佳河濱路跑", "RUN", "GPS", true, 20, 1, "2026-12-09T08:00:00"))));
        ChipGroup chips = activity.findViewById(R.id.chip_group_sport);
        chips.getChildAt(3).performClick();   // 路跑 / running
        ShadowLooper.idleMainLooper();
        assertTrue(texts(list).contains("大佳河濱路跑"));
        assertTrue(!texts(list).contains("合歡山主峰"));
        chips.getChildAt(2).performClick();   // 水上：沒有 / water: none
        ShadowLooper.idleMainLooper();
        assertTrue(texts(list).contains("還沒有這類運動的日誌"));
    }

    // ===== 小工具 / Helpers =====

    private void open(Response<List<CheckInApi.Entry>> response) {
        TimelineFragment.api = new CheckInApi() {
            @Override
            public retrofit2.Call<Result> create(Request request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public retrofit2.Call<List<Entry>> list() {
                return FakeCall.of(response);
            }
        };
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_footprints);
        ShadowLooper.idleMainLooper();
        list = activity.findViewById(R.id.list_entries);
    }

    private static CheckInApi.Entry entry(String place, String sport, String method, boolean verified,
                                          Integer distance, int visit, String time) {
        CheckInApi.Entry e = new CheckInApi.Entry();
        e.id = 7;
        e.placeName = place;
        e.sportType = sport;
        e.method = method;
        e.verified = verified;
        e.distanceM = distance;
        e.visitNumber = visit;
        e.checkedInAt = time;
        return e;
    }

    private static CheckInApi.Entry withJournal(CheckInApi.Entry e, String title) {
        e.journalTitle = title;
        return e;
    }

    // 收集畫面上所有文字 / Collect every text on screen
    private static List<String> texts(View view) {
        List<String> out = new ArrayList<>();
        if (view instanceof TextView) {
            out.add(((TextView) view).getText().toString());
        } else if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                out.addAll(texts(g.getChildAt(i)));
            }
        }
        return out;
    }
}

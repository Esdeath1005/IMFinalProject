package com.sportmap.app.wish;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.FakeCall;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInApi;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.footprint.JournalActivity;
import com.sportmap.app.footprint.TimelineFragment;
import com.sportmap.app.trip.TripPlanActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

/**
 * 願望清單測試：後端用假的，今天固定是 2026/12/27。
 * Wish list tests with a fake backend; today is fixed to 2026-12-27.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class WishlistFragmentTest {

    private final WishApi realApi = WishlistFragment.api;
    private final Clock realClock = WishlistFragment.clock;
    private final PlaceApi realPlaces = AddWishSheet.placeApi;
    private final CheckInApi realCheckIns = TimelineFragment.api;

    private final FakeBackend backend = new FakeBackend();
    private MainActivity activity;

    @Before
    public void setUp() {
        WishlistFragment.api = backend;
        WishlistFragment.clock = Clock.fixed(Instant.parse("2026-12-27T04:00:00Z"), ZoneId.of("Asia/Taipei"));
        AddWishSheet.placeApi = new PlaceApi() {
            @Override
            public Call<List<Place>> listPlaces() {
                return FakeCall.of(Response.success(DemoData.places()));
            }

            @Override
            public Call<Place> getPlace(long id) {
                throw new UnsupportedOperationException();
            }
        };
        TimelineFragment.api = new CheckInApi() {
            @Override
            public Call<Result> create(Request request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Call<List<Entry>> list() {
                return FakeCall.of(Response.success(new ArrayList<>()));
            }
        };
    }

    @After
    public void tearDown() {
        WishlistFragment.api = realApi;
        WishlistFragment.clock = realClock;
        AddWishSheet.placeApi = realPlaces;
        TimelineFragment.api = realCheckIns;
    }

    // ---------- 顯示 / Display ----------

    @Test
    public void showsRateMonthsAndThisMonthsWishes() {
        WishApi.Wish done = wish(5, "合歡山主峰", "HIKE", 2026, 12);
        done.fulfilledAt = "2026-12-18T09:30:00";
        done.verified = true;
        done.method = "GPS";
        done.fulfilledCheckInId = 42L;
        backend.put(2026, 67, done, wish(6, "七星山", "HIKE", 2026, 12), wish(7, "玉山主峰", "HIKE", 2026, null));
        open();

        assertEquals("33%", text(R.id.text_wish_rate));
        assertEquals("3 個願望，已實現 1 個，還有 2 個。前一年是 67%。", text(R.id.text_wish_summary));
        assertEquals("2026 年 12 月", text(R.id.text_wish_list_title));
        assertEquals(View.GONE, activity.findViewById(R.id.text_wish_demo).getVisibility());
        assertEquals("12 月，2 個願望，已實現 1 個", month(12).getContentDescription().toString());

        assertEquals(2, list().getChildCount());
        View first = list().getChildAt(0);
        assertEquals("已實現 · GPS 已驗證", text(first, R.id.text_wish_tag));
        assertEquals("2026/12/18 打卡後自動實現", text(first, R.id.text_wish_hint));
        assertEquals(View.GONE, first.findViewById(R.id.row_wish_actions).getVisibility());
        // 看那天的日誌：帶那次打卡的 id / Opens that check-in's journal
        first.findViewById(R.id.btn_wish_journal).performClick();
        assertEquals(42L, nextIntent().getLongExtra(JournalActivity.EXTRA_CHECKIN_ID, 0));

        View second = list().getChildAt(1);
        assertEquals("想去", text(second, R.id.text_wish_tag));
        assertEquals(View.GONE, second.findViewById(R.id.btn_wish_journal).getVisibility());
        second.findViewById(R.id.btn_wish_plan).performClick();
        assertEquals(106L, nextIntent().getLongExtra(TripPlanActivity.EXTRA_PLACE_ID, 0));
    }

    @Test
    public void backfillAndOverdueAreLabeled() {
        WishApi.Wish backfill = wish(1, "砂卡礑步道", "HIKE", 2026, 4);
        backfill.fulfilledAt = "2026-04-05T12:00:00";
        backfill.verified = false;
        backfill.method = "MANUAL";
        WishApi.Wish late = wish(2, "墾丁南灣", "WATER", 2026, 7);
        late.overdue = true;
        late.note = "想浮潛";
        backend.put(2026, null, backfill, late);
        open();
        assertEquals("這裡還沒有願望，按「新增願望」挑一個想去的地點。", ((TextView) list().getChildAt(0)).getText().toString());

        month(4).performClick();
        assertEquals("已實現 · 補登", text(list().getChildAt(0), R.id.text_wish_tag));
        month(7).performClick();
        View card = list().getChildAt(0);
        assertEquals("這個月沒去成", text(card, R.id.text_wish_tag));
        assertEquals("備註：想浮潛", text(card, R.id.text_wish_note));
        assertEquals("移到 2027 年", text(card, R.id.btn_wish_move));
    }

    @Test
    public void unreachableBackendShowsLabeledDemoThatCannotBeChanged() {
        backend.offline = true;
        open();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.text_wish_demo).getVisibility());
        assertEquals("60%", text(R.id.text_wish_rate));
        assertEquals("10 個願望，已實現 6 個，還有 4 個。前一年是 67%。", text(R.id.text_wish_summary));
        list().getChildAt(0).findViewById(R.id.btn_wish_move).performClick();
        ShadowLooper.idleMainLooper();
        assertNull("示範資料不能送出修改 / Demo wishes must not be sent", backend.updated);
        assertEquals("這是示範資料，連上後端並登入後才能修改", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void switchingYearsLoadsThatYear() {
        backend.put(2027, null, wish(8, "石門水庫環湖", "BIKE", 2027, 3));
        open();
        year(2).performClick();
        ShadowLooper.idleMainLooper();
        // 沒有「這個月」，先看第一個有願望的月份 / No current month there, so it opens on the first month with a wish
        assertEquals("2027 年 3 月", text(R.id.text_wish_list_title));
        assertEquals("石門水庫環湖", text(list().getChildAt(0), R.id.text_wish_place));

        year(0).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("2025 年願望達成率", text(R.id.text_wish_rate_title));
        assertEquals("過去的年份不能新增 / Past years take no new wishes",
                View.GONE, activity.findViewById(R.id.btn_wish_add).getVisibility());
    }

    // ---------- 修改 / Changes ----------

    @Test
    public void movingKeepsMonthAndNote() {
        WishApi.Wish w = wish(6, "七星山", "HIKE", 2026, 12);
        w.note = "看芒草";
        backend.put(2026, null, w);
        open();
        backend.put(2026, null);
        list().getChildAt(0).findViewById(R.id.btn_wish_move).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(6L, backend.updatedId);
        assertEquals(2027, backend.updated.targetYear);
        assertEquals(Integer.valueOf(12), backend.updated.targetMonth);
        assertEquals("看芒草", backend.updated.note);
        assertEquals("已移到 2027 年", ShadowToast.getTextOfLatestToast());
        assertEquals("要重新讀清單 / The list must reload", "0 個願望，已實現 0 個。", text(R.id.text_wish_summary));
    }

    @Test
    public void lastYearsWishMovesPastMonthsThatAreOver() {
        // 去年 8 月 → 今年 8 月也過了，所以移到明年 / Last August: this August is over too, so it goes to next year
        WishApi.Wish august = wish(1, "小琉球浮潛", "WATER", 2025, 8);
        august.overdue = true;
        WishApi.Wish december = wish(2, "七星山", "HIKE", 2025, 12);
        december.overdue = true;
        WishApi.Wish monthless = wish(3, "玉山主峰", "HIKE", 2025, null);
        monthless.overdue = true;
        backend.put(2025, null, august, december, monthless);
        open();
        year(0).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("移到 2027 年", text(list().getChildAt(0), R.id.btn_wish_move));
        month(12).performClick();
        assertEquals("移到 2026 年", text(list().getChildAt(0), R.id.btn_wish_move));
        activity.findViewById(R.id.btn_wish_no_month).performClick();
        assertEquals("這一年沒去成", text(list().getChildAt(0), R.id.text_wish_tag));
        assertEquals("移到 2026 年", text(list().getChildAt(0), R.id.btn_wish_move));
    }

    @Test
    public void monthlessWishCanPickAMonth() {
        backend.put(2027, null, wish(9, "大霸尖山", "HIKE", 2027, null));
        open();
        year(2).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("還沒排月份", text(R.id.text_wish_list_title));
        assertEquals("還沒排月份 1", text(R.id.btn_wish_no_month));
        list().getChildAt(0).findViewById(R.id.btn_wish_move).performClick();
        ShadowLooper.idleMainLooper();
        androidx.appcompat.app.AlertDialog dialog = (androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog();
        assertEquals(12, dialog.getListView().getCount());
        dialog.getListView().performItemClick(null, 4, 4);
        ShadowLooper.idleMainLooper();
        assertEquals(Integer.valueOf(5), backend.updated.targetMonth);
        assertEquals(2027, backend.updated.targetYear);
    }

    @Test
    public void removingAsksFirst() {
        backend.put(2026, null, wish(6, "七星山", "HIKE", 2026, 12));
        open();
        View remove = list().getChildAt(0).findViewById(R.id.btn_wish_remove);
        assertEquals("移除 七星山", remove.getContentDescription().toString());
        remove.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("還沒確認前不能刪 / Not before confirming", 0, backend.deletedId);
        ((androidx.appcompat.app.AlertDialog) ShadowDialog.getLatestDialog())
                .getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(6, backend.deletedId);
    }

    // ---------- 新增 / Adding ----------

    @Test
    public void addingAWishSendsPlaceYearAndMonth() {
        backend.put(2026, null, wish(6, "七星山", "HIKE", 2026, 12));
        open();
        Dialog sheet = openSheet();
        TextView submit = sheet.findViewById(R.id.btn_wish_submit);
        assertFalse(submit.isEnabled());

        // 已經有的地點不能再選 / A place already on the list cannot be picked
        ((EditText) sheet.findViewById(R.id.input_wish_search)).setText("七星山");
        assertFalse(places(sheet).getChildAt(0).isEnabled());

        // 縣市也能搜尋，臺＝台 / Counties work too, and 臺 matches 台
        ((EditText) sheet.findViewById(R.id.input_wish_search)).setText("玉山主峰");
        assertEquals(1, places(sheet).getChildCount());
        places(sheet).getChildAt(0).performClick();
        assertEquals("加入「玉山主峰」", submit.getText().toString());

        // 今年只剩 12 月可以選，而且已經預選 / Only December is left this year, and it is preselected
        assertFalse(addMonth(sheet, 11).isEnabled());
        assertTrue(addMonth(sheet, 12).isSelected());
        submit.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(2026, backend.created.targetYear);
        assertEquals(Integer.valueOf(12), backend.created.targetMonth);
        assertFalse(sheet.isShowing());
        assertEquals("已加入「玉山主峰」", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void theMonthIsOptional() {
        open();
        Dialog sheet = openSheet();
        places(sheet).getChildAt(0).performClick();
        addMonth(sheet, 12).performClick();   // 取消選取 / clears it
        sheet.findViewById(R.id.btn_wish_submit).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(backend.created);
        assertNull(backend.created.targetMonth);
        assertEquals("還沒排月份", text(R.id.text_wish_list_title));
    }

    @Test
    public void refusalKeepsTheSheetOpenAndShowsTheReason() {
        open();
        Dialog sheet = openSheet();
        places(sheet).getChildAt(0).performClick();
        backend.createError = Response.error(409, ResponseBody.create(MediaType.get("application/json"),
                "{\"code\":\"WISH_EXISTS\",\"message\":\"2026 年的願望已經有「合歡山主峰」了\",\"details\":{}}"));
        sheet.findViewById(R.id.btn_wish_submit).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(sheet.isShowing());
        assertEquals("2026 年的願望已經有「合歡山主峰」了", ShadowToast.getTextOfLatestToast());
        assertTrue(sheet.findViewById(R.id.btn_wish_submit).isEnabled());
    }

    // ---------- 規則 / Rules ----------

    @Test
    public void pastFollowsTheMonthOrElseTheYear() {
        LocalDate today = LocalDate.of(2026, 12, 27);
        assertTrue(WishlistFragment.isPast(2026, 11, today));
        assertFalse(WishlistFragment.isPast(2026, 12, today));
        assertFalse(WishlistFragment.isPast(2026, null, today));
        assertTrue(WishlistFragment.isPast(2025, null, today));
        assertFalse(WishlistFragment.isPast(2027, 1, today));
    }

    // ===== 小工具 / Helpers =====

    private void open() {
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_footprints);
        ShadowLooper.idleMainLooper();
        ((LinearLayout) activity.findViewById(R.id.segment)).getChildAt(2).performClick();
        ShadowLooper.idleMainLooper();
    }

    private Dialog openSheet() {
        activity.findViewById(R.id.btn_wish_add).performClick();
        ShadowLooper.idleMainLooper();
        return ShadowDialog.getLatestDialog();
    }

    private static ViewGroup places(Dialog sheet) {
        return sheet.findViewById(R.id.list_wish_places);
    }

    private static View addMonth(Dialog sheet, int m) {
        ViewGroup grid = sheet.findViewById(R.id.grid_wish_add_months);
        return ((ViewGroup) grid.getChildAt((m - 1) / 6)).getChildAt((m - 1) % 6);
    }

    private View month(int m) {
        ViewGroup grid = activity.findViewById(R.id.grid_wish_months);
        return ((ViewGroup) grid.getChildAt((m - 1) / 4)).getChildAt((m - 1) % 4);
    }

    private View year(int index) {
        return ((ChipGroup) activity.findViewById(R.id.chips_wish_year)).getChildAt(index);
    }

    private LinearLayout list() {
        return activity.findViewById(R.id.list_wishes);
    }

    private String text(int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }

    private static String text(View root, int id) {
        return ((TextView) root.findViewById(id)).getText().toString();
    }

    private Intent nextIntent() {
        return Shadows.shadowOf(activity).getNextStartedActivity();
    }

    private static WishApi.Wish wish(long id, String place, String sport, int year, Integer month) {
        WishApi.Wish w = new WishApi.Wish();
        w.id = id;
        w.placeId = 100 + id;
        w.placeName = place;
        w.county = "南投縣";
        w.sport = sport;
        w.targetYear = year;
        w.targetMonth = month;
        return w;
    }

    /** 假後端：每年的回應先放好，記下 App 送了什麼 / Fake backend: canned answers per year; records what the app sent */
    private static class FakeBackend implements WishApi {
        private final java.util.Map<Integer, YearWishes> years = new java.util.HashMap<>();
        boolean offline;
        CreateRequest created;
        Response<Wish> createError;
        UpdateRequest updated;
        long updatedId;
        long deletedId;

        void put(int year, Integer lastYearRate, Wish... wishes) {
            YearWishes y = new YearWishes();
            y.year = year;
            y.wishes = new ArrayList<>(Arrays.asList(wishes));
            y.total = wishes.length;
            for (Wish w : wishes) {
                y.fulfilled += w.fulfilledAt != null ? 1 : 0;
            }
            y.ratePercent = y.total == 0 ? 0 : (int) Math.round(y.fulfilled * 100.0 / y.total);
            y.lastYearRatePercent = lastYearRate;
            years.put(year, y);
        }

        @Override
        public Call<YearWishes> year(int year) {
            if (offline) {
                return FakeCall.of(null);
            }
            if (!years.containsKey(year)) {
                put(year, null);
            }
            return FakeCall.of(Response.success(years.get(year)));
        }

        @Override
        public Call<Wish> create(CreateRequest request) {
            created = request;
            if (createError != null) {
                return FakeCall.of(createError);
            }
            Wish w = wish(50, "玉山主峰", "HIKE", request.targetYear, request.targetMonth);
            return FakeCall.of(Response.success(w));
        }

        @Override
        public Call<Wish> update(long id, UpdateRequest request) {
            updatedId = id;
            updated = request;
            return FakeCall.of(Response.success(new Wish()));
        }

        @Override
        public Call<Void> delete(long id) {
            deletedId = id;
            return FakeCall.of(Response.success(null));
        }
    }
}

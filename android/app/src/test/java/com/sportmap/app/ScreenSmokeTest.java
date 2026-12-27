package com.sportmap.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import androidx.fragment.app.Fragment;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.tabs.TabLayout;
import com.sportmap.app.checkin.CheckInActivity;
import com.sportmap.app.event.EventDetailActivity;
import com.sportmap.app.trip.TripLiveActivity;
import com.sportmap.app.trip.TripPlanActivity;
import com.sportmap.app.trip.TripsActivity;
import com.sportmap.app.auth.GuestActivity;
import com.sportmap.app.auth.LoginActivity;
import com.sportmap.app.auth.OnboardingActivity;
import com.sportmap.app.auth.RegisterActivity;
import com.sportmap.app.auth.WelcomeActivity;
import com.sportmap.app.footprint.JournalActivity;
import com.sportmap.app.social.GroupCreateActivity;
import com.sportmap.app.profile.NotificationsActivity;
import com.sportmap.app.profile.PrivacyActivity;
import com.sportmap.app.profile.ProfileEditActivity;
import com.sportmap.app.integration.IntegrationsActivity;
import com.sportmap.app.social.GroupDetailActivity;
import com.sportmap.app.footprint.YearReviewActivity;
import com.sportmap.app.stats.LineChartView;
import com.sportmap.app.stats.StackedBarChartView;
import com.sportmap.app.gamification.GamificationModels;
import com.sportmap.app.gamification.AchievementsFragment;
import com.sportmap.app.stats.StatsResponse;
import com.sportmap.app.stats.StatsFragment;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.map.TaiwanMapView;
import com.sportmap.app.map.PlaceDetailActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * 畫面冒煙測試：把每個畫面打開、點過一遍，確認不會閃退。新增畫面時也要加進來。
 * 執行：./gradlew testDebugUnitTest
 *
 * Screen smoke tests: open and tap through every screen to make sure nothing crashes.
 * Add new screens here too. Run with ./gradlew testDebugUnitTest
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ScreenSmokeTest {

    @Test
    public void mainTabsOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        BottomNavigationView nav = activity.findViewById(R.id.bottom_nav);
        int[] tabs = {R.id.nav_map, R.id.nav_footprints, R.id.nav_achievements, R.id.nav_social, R.id.nav_profile};
        for (int tab : tabs) {
            nav.setSelectedItemId(tab);
            ShadowLooper.idleMainLooper();
            Fragment current = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            assertNotNull(current);
            assertNotNull(current.getView());
        }
    }

    @Test
    public void tappingPinShowsPlaceCard() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        TaiwanMapView map = activity.findViewById(R.id.map_view);
        List<Place> places = DemoData.places();
        List<Boolean> lit = new ArrayList<>();
        for (Place p : places) {
            lit.add(DemoData.LIT_PLACES.contains(p.name));
        }
        map.setPlaces(places, lit);
        map.tapPlace(places.get(1));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.card_selected).getVisibility());
        assertEquals("玉山主峰", ((TextView) activity.findViewById(R.id.text_selected_name)).getText().toString());
    }

    @Test
    public void countyProgressCountsLitCounties() {
        // 示範點亮的 5 個地點分布在南投、台北、花蓮 3 個縣市；地點涵蓋本島 19 縣市
        // The 5 demo lit places are in 3 counties; the places cover all 19 main-island counties
        assertEquals(39, DemoData.places().size());
        assertEquals("3 / 19", com.sportmap.app.map.MapFragment.countyProgress(DemoData.places()));
    }

    @Test
    public void achievementTabsOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_achievements);
        ShadowLooper.idleMainLooper();
        TabLayout tabs = activity.findViewById(R.id.tabs);
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tabs.getTabAt(i).select();
            ShadowLooper.idleMainLooper();
            LinearLayout content = activity.findViewById(R.id.content);
            assertEquals(true, content.getChildCount() > 0);
        }
    }

    @Test
    public void placeDetailOpens() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, "玉山主峰")
                .putExtra(PlaceDetailActivity.EXTRA_LIT, false);
        PlaceDetailActivity activity = Robolectric.buildActivity(PlaceDetailActivity.class, intent).setup().get();
        assertNotNull(activity.findViewById(R.id.text_name));
    }

    @Test
    public void placeDetailShowsDetailsForThePlace() {
        // 連不到後端時，用同 id 的示範資料 / Without a backend, the demo details for the same id are shown
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_ID, 2L)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, "玉山主峰")
                .putExtra(PlaceDetailActivity.EXTRA_COUNTY, "南投縣")
                .putExtra(PlaceDetailActivity.EXTRA_SPORT, "HIKE");
        PlaceDetailActivity activity = Robolectric.buildActivity(PlaceDetailActivity.class, intent).setup().get();
        assertEquals("南投縣 · 信義鄉 · 登山 · 百岳 #1", ((TextView) activity.findViewById(R.id.text_subtitle)).getText().toString());
        String stats = allText(activity.findViewById(R.id.row_stats));
        assertTrue(stats, stats.contains("3,952 m"));
        assertTrue(stats, stats.contains("10.9 km"));
        assertTrue(stats, stats.contains("進階"));

        // 水上地點沒有海拔 / A water place has no elevation box
        Intent water = new Intent(ApplicationProvider.getApplicationContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_ID, 5L)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, "小琉球浮潛")
                .putExtra(PlaceDetailActivity.EXTRA_COUNTY, "屏東縣")
                .putExtra(PlaceDetailActivity.EXTRA_SPORT, "WATER");
        PlaceDetailActivity waterActivity = Robolectric.buildActivity(PlaceDetailActivity.class, water).setup().get();
        String waterStats = allText(waterActivity.findViewById(R.id.row_stats));
        assertFalse(waterStats, waterStats.contains("海拔"));
        assertTrue(waterStats, waterStats.contains("入門"));
    }

    // 把一個畫面區塊裡所有文字串起來 / Join every text inside a view tree
    private static String allText(View view) {
        if (view instanceof TextView) {
            return ((TextView) view).getText() + " ";
        }
        StringBuilder sb = new StringBuilder();
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                sb.append(allText(group.getChildAt(i)));
            }
        }
        return sb.toString();
    }

    @Test
    public void checkInAllMethods() {
        String[] methods = {"GPS 定位打卡", "照片定位補登", "手動打卡"};
        for (int m = 0; m < methods.length; m++) {
            CheckInActivity activity = Robolectric.buildActivity(CheckInActivity.class).setup().get();
            LinearLayout list = activity.findViewById(R.id.list_methods);
            list.getChildAt(m).performClick();
            View next = activity.findViewById(R.id.btn_next);
            next.performClick();   // 驗證 / verify
            assertEquals(View.VISIBLE, activity.findViewById(R.id.step_verify).getVisibility());
            // 完成打卡需要後端，在 checkin/CheckInActivityTest 測 / Finishing needs the backend; see CheckInActivityTest
            activity.findViewById(R.id.btn_back).performClick();
            assertEquals(View.VISIBLE, activity.findViewById(R.id.step_method).getVisibility());
        }
    }

    // ===== 第二批 / Batch 2 =====

    private MainActivity openFootprints() {
        // 不連後端，時間軸直接顯示示範資料 / No backend: the timeline shows demo data right away
        com.sportmap.app.footprint.TimelineFragment.api = new com.sportmap.app.checkin.CheckInApi() {
            @Override
            public retrofit2.Call<Result> create(Request request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public retrofit2.Call<java.util.List<Entry>> list() {
                return FakeCall.of(null);
            }
        };
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_footprints);
        ShadowLooper.idleMainLooper();
        return activity;
    }

    @Test
    public void timelineFiltersBySport() {
        MainActivity activity = openFootprints();
        LinearLayout list = activity.findViewById(R.id.list_entries);
        int all = list.getChildCount();
        ChipGroup chips = activity.findViewById(R.id.chip_group_sport);
        chips.getChildAt(1).performClick();   // 登山 / hiking
        ShadowLooper.idleMainLooper();
        assertEquals(true, list.getChildCount() < all && list.getChildCount() > 0);
    }

    @Test
    public void statsDashboardSwitchesPeriodsAndSelects() {
        MainActivity activity = openFootprints();
        activity.findViewById(R.id.segment_right).performClick();   // 統計 / stats
        ShadowLooper.idleMainLooper();
        StackedBarChartView bars = activity.findViewById(R.id.chart_bars);
        assertNotNull(bars);
        ChipGroup periods = activity.findViewById(R.id.chip_group_period);
        for (int i = 0; i < periods.getChildCount(); i++) {
            periods.getChildAt(i).performClick();
            ShadowLooper.idleMainLooper();
            bars.selectBar(0);
        }
        bars.selectBar(3);
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_bar_title)).getText().toString().startsWith("4"));
        LineChartView pace = activity.findViewById(R.id.chart_pace);
        pace.selectPoint(0);
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_pace)).getText().toString().startsWith("6月"));
        activity.findViewById(R.id.segment_left).performClick();   // 回到日誌 / back to journal
        ShadowLooper.idleMainLooper();
        assertNotNull(activity.findViewById(R.id.list_entries));
    }

    @Test
    public void journalTogglesEditMode() {
        JournalActivity activity = Robolectric.buildActivity(JournalActivity.class).setup().get();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_view).getVisibility());
        activity.findViewById(R.id.btn_edit).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_edit).getVisibility());
        ((TextView) activity.findViewById(R.id.edit_title)).setText("新的標題");
        activity.findViewById(R.id.btn_edit).performClick();
        assertEquals("新的標題", ((TextView) activity.findViewById(R.id.text_title)).getText().toString());
    }

    @Test
    public void yearReviewPagesThrough() {
        YearReviewActivity activity = Robolectric.buildActivity(YearReviewActivity.class).setup().get();
        for (int i = 1; i <= 5; i++) {
            activity.findViewById(R.id.btn_next_page).performClick();
            assertEquals(i % 5, activity.getPage());
        }
        activity.findViewById(R.id.zone_next).performClick();
        activity.findViewById(R.id.zone_prev).performClick();
        assertEquals(0, activity.getPage());
    }

    // ===== 第三批 / Batch 3 =====

    private MainActivity openSocial() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_social);
        ShadowLooper.idleMainLooper();
        return activity;
    }

    @Test
    public void socialTabsAllOpen() {
        MainActivity activity = openSocial();
        TabLayout tabs = activity.findViewById(R.id.social_tabs);
        assertEquals(4, tabs.getTabCount());
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tabs.getTabAt(i).select();
            ShadowLooper.idleMainLooper();
            LinearLayout list = activity.findViewById(R.id.list);
            assertEquals(true, list.getChildCount() > 0);
        }
    }

    @Test
    public void leaderboardSwitchesMetricsAndKeepsTip() {
        MainActivity activity = openSocial();
        ((TabLayout) activity.findViewById(R.id.social_tabs)).getTabAt(1).select();
        ShadowLooper.idleMainLooper();
        LinearLayout segment = activity.findViewById(R.id.segment_metric);
        for (int i = 0; i < 3; i++) {
            segment.getChildAt(i).performClick();
            String tip = ((TextView) activity.findViewById(R.id.text_leader_tip)).getText().toString();
            assertEquals(true, tip.startsWith("你排第"));
        }
    }

    @Test
    public void challengeCanBeJoined() {
        MainActivity activity = openSocial();
        ((TabLayout) activity.findViewById(R.id.social_tabs)).getTabAt(3).select();
        ShadowLooper.idleMainLooper();
        activity.findViewById(R.id.btn_join_challenge).performClick();
        assertEquals(null, activity.findViewById(R.id.btn_join_challenge));
    }

    @Test
    public void groupDetailJoinAddsMember() {
        GroupDetailActivity activity = Robolectric.buildActivity(GroupDetailActivity.class).setup().get();
        assertEquals("6 / 10 人", ((TextView) activity.findViewById(R.id.text_member_count)).getText().toString());
        activity.findViewById(R.id.btn_join).performClick();
        assertEquals("7 / 10 人", ((TextView) activity.findViewById(R.id.text_member_count)).getText().toString());
        activity.findViewById(R.id.btn_join).performClick();
        assertEquals("6 / 10 人", ((TextView) activity.findViewById(R.id.text_member_count)).getText().toString());
    }

    @Test
    public void groupCreatePublishes() {
        GroupCreateActivity activity = Robolectric.buildActivity(GroupCreateActivity.class).setup().get();
        activity.findViewById(R.id.btn_plus).performClick();
        assertEquals("9", ((TextView) activity.findViewById(R.id.text_max)).getText().toString());
        activity.findViewById(R.id.btn_publish).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_published).getVisibility());
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_published)).getText().toString().contains("上限 9 人"));
        activity.findViewById(R.id.btn_restart).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_form).getVisibility());
    }

    // ===== 第四批 / Batch 4 =====

    @Test
    public void profileTabOpensAndLinksWork() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_profile);
        ShadowLooper.idleMainLooper();
        assertEquals(11, ((LinearLayout) activity.findViewById(R.id.list_settings)).getChildCount());   // 6 列＋5 條分隔線 / 6 rows + 5 dividers
        activity.findViewById(R.id.link_all_badges).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(R.id.nav_achievements, ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).getSelectedItemId());
    }

    @Test
    public void profileEditLimitsFeaturedBadges() {
        ProfileEditActivity activity = Robolectric.buildActivity(ProfileEditActivity.class).setup().get();
        assertEquals(3, activity.getFeatured().size());
        activity.findViewById(R.id.btn_back);   // 標題列存在 / header exists
        android.widget.GridLayout grid = null;
        LinearLayout content = activity.findViewById(R.id.page_content);
        for (int i = 0; i < content.getChildCount(); i++) {
            if (content.getChildAt(i) instanceof android.widget.GridLayout) {
                grid = (android.widget.GridLayout) content.getChildAt(i);
            }
        }
        grid.getChildAt(3).performClick();   // 第 4 枚：已滿 3 枚，不會加入 / 4th badge: already 3, not added
        assertEquals(3, activity.getFeatured().size());
        grid.getChildAt(0).performClick();   // 取消第 1 枚 / remove the first
        assertEquals(2, activity.getFeatured().size());
    }

    @Test
    public void notificationsMarkAllReadAndSettings() {
        NotificationsActivity activity = Robolectric.buildActivity(NotificationsActivity.class).setup().get();
        assertEquals("3 則未讀", ((TextView) activity.findViewById(R.id.text_unread)).getText().toString());
        activity.findViewById(R.id.btn_mark_all_read).performClick();
        assertEquals("沒有未讀通知", ((TextView) activity.findViewById(R.id.text_unread)).getText().toString());
        ((TabLayout) activity.findViewById(R.id.notification_tabs)).getTabAt(1).select();
        ShadowLooper.idleMainLooper();
        assertEquals(true, ((LinearLayout) activity.findViewById(R.id.page_content)).getChildCount() > 0);
    }

    @Test
    public void integrationsConfirmPlaces() {
        IntegrationsActivity activity = Robolectric.buildActivity(IntegrationsActivity.class).setup().get();
        activity.findViewById(R.id.btn_link_garmin).performClick();
        activity.findViewById(R.id.btn_confirm_places).performClick();
        assertEquals("已點亮 2 個地點", ((TextView) activity.findViewById(R.id.text_lit_result)).getText().toString());
    }

    @Test
    public void privacySyncNowFinishes() {
        PrivacyActivity activity = Robolectric.buildActivity(PrivacyActivity.class).setup().get();
        ((LinearLayout) activity.findViewById(R.id.segment_scope)).getChildAt(2).performClick();
        activity.findViewById(R.id.btn_sync_now).performClick();
        assertEquals("同步中…", ((TextView) activity.findViewById(R.id.text_sync_title)).getText().toString());
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("已同步", ((TextView) activity.findViewById(R.id.text_sync_title)).getText().toString());
    }

    // ===== 第五批 / Batch 5 =====

    private static void type(android.app.Activity a, int fieldId, String text) {
        ((com.google.android.material.textfield.TextInputLayout) a.findViewById(fieldId)).getEditText().setText(text);
    }

    @Test
    public void welcomePagesToButtons() {
        WelcomeActivity activity = Robolectric.buildActivity(WelcomeActivity.class).setup().get();
        activity.findViewById(R.id.btn_welcome_next).performClick();
        activity.findViewById(R.id.btn_welcome_next).performClick();
        assertEquals(2, activity.getPage());
        assertNotNull(activity.findViewById(R.id.btn_go_register));
        assertNotNull(activity.findViewById(R.id.btn_go_login));
        assertNotNull(activity.findViewById(R.id.btn_go_guest));
    }

    // 註冊、登入已接後端：測試不連後端，只檢查畫面上的即時檢查與各步驟能打開
    // Sign-up and login call the backend now; tests don't, so they check client-side validation and that each step opens

    @Test
    public void registerValidatesThenVerifies() {
        RegisterActivity activity = Robolectric.buildActivity(RegisterActivity.class).setup().get();
        activity.findViewById(R.id.btn_submit).performClick();   // 空白：不會前進 / empty: stays
        assertEquals(false, activity.isVerifying());
        activity.findViewById(R.id.btn_fill_demo).performClick();
        activity.findViewById(R.id.btn_submit).performClick();   // 送到後端 / sent to the backend
        assertEquals(false, activity.findViewById(R.id.btn_submit).isEnabled());
        activity.showVerifyStep("newbie@example.com", 60);
        assertEquals(true, activity.isVerifying());
        assertEquals(false, activity.findViewById(R.id.btn_verify).isEnabled());
        type(activity, R.id.field_code, "123456");
        assertEquals(true, activity.findViewById(R.id.btn_verify).isEnabled());
    }

    @Test
    public void loginChecksInputThenSends() {
        LoginActivity activity = Robolectric.buildActivity(LoginActivity.class).setup().get();
        activity.findViewById(R.id.btn_submit).performClick();   // 空白 / empty
        assertEquals(View.VISIBLE, activity.findViewById(R.id.text_login_error).getVisibility());
        activity.findViewById(R.id.btn_fill_demo).performClick();
        assertEquals("trail@example.com", ((com.google.android.material.textfield.TextInputLayout)
                activity.findViewById(R.id.field_email)).getEditText().getText().toString());
        activity.findViewById(R.id.btn_submit).performClick();   // 送到後端，等回應 / sent, waiting for the backend
        assertEquals(false, activity.findViewById(R.id.btn_submit).isEnabled());
        assertNotNull(activity.findViewById(R.id.btn_google));
    }

    @Test
    public void forgotPasswordAsksForCodeAndNewPassword() {
        LoginActivity activity = Robolectric.buildActivity(LoginActivity.class).setup().get();
        activity.findViewById(R.id.btn_forgot).performClick();
        activity.findViewById(R.id.btn_send_reset).performClick();   // 沒填 Email：不會送出 / no email: not sent
        assertEquals(true, activity.findViewById(R.id.btn_send_reset).isEnabled());
        activity.showResetCode("trail@example.com");
        assertEquals(View.VISIBLE, activity.findViewById(R.id.text_reset_sent).getVisibility());
        type(activity, R.id.field_code, "123456");
        type(activity, R.id.field_new_password, "short");
        activity.findViewById(R.id.btn_reset_password).performClick();   // 密碼太弱 / weak password
        assertEquals(View.VISIBLE, activity.findViewById(R.id.text_reset_error).getVisibility());
    }

    @Test
    public void onboardingStepsThrough() {
        OnboardingActivity activity = Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        type(activity, R.id.field_nickname, "小山");
        activity.findViewById(R.id.btn_step_next).performClick();
        assertEquals(1, activity.getStep());
        ((android.widget.GridLayout) activity.findViewById(R.id.grid_sports)).getChildAt(2).performClick();   // 加選路跑 / add running
        activity.findViewById(R.id.btn_step_next).performClick();
        assertEquals(2, activity.getStep());
        activity.findViewById(R.id.btn_skip_step).performClick();   // 稍後再開定位 / location later
        assertEquals(3, activity.getStep());
        assertEquals("準備好了，小山！", ((TextView) activity.findViewById(R.id.text_ready)).getText().toString());
    }

    @Test
    public void guestSheetOpensAndCloses() {
        GuestActivity activity = Robolectric.buildActivity(GuestActivity.class).setup().get();
        assertEquals(true, activity.isSheetOpen());
        activity.findViewById(R.id.btn_sheet_close).performClick();
        ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(false, activity.isSheetOpen());
        activity.findViewById(R.id.btn_guest_check_in).performClick();
        assertEquals(true, activity.isSheetOpen());
    }

    // ===== 第六批 / Batch 6 =====

    @Test
    public void tripsAndEventsTabsOpen() {
        TripsActivity activity = Robolectric.buildActivity(TripsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertNotNull(activity.findViewById(R.id.btn_plan_new));
        ((TabLayout) activity.findViewById(R.id.trip_tabs)).getTabAt(1).select();
        ShadowLooper.idleMainLooper();
        ChipGroup months = activity.findViewById(R.id.chips_month);
        LinearLayout events = activity.findViewById(R.id.list_events);
        for (int i = 0; i < months.getChildCount(); i++) {
            months.getChildAt(i).performClick();
            assertEquals(true, events.getChildCount() > 0);
        }
    }

    @Test
    public void tripPlanReturnTimeFollowsRest() {
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        assertEquals("08:13", ((TextView) activity.findViewById(R.id.text_return_time)).getText().toString());
        ((ChipGroup) activity.findViewById(R.id.chips_rest)).getChildAt(2).performClick();   // +60 分 / +60 min
        assertEquals("08:43", ((TextView) activity.findViewById(R.id.text_return_time)).getText().toString());
        assertEquals("已準備 5 / 8", ((TextView) activity.findViewById(R.id.text_gear_count)).getText().toString());
    }

    @Test
    public void tripListShowsUpcomingAndDoneTrips() {
        // 連不到後端時顯示示範行程：1 個即將出發＋1 個賽事、2 個已完成
        // Without a backend the demo trips show: 1 upcoming + 1 event, 2 done
        TripsActivity activity = Robolectric.buildActivity(TripsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        String upcoming = allText(activity.findViewById(R.id.list_upcoming_trips));
        assertTrue(upcoming, upcoming.contains("合歡山主峰 雪季二訪"));
        assertTrue(upcoming, upcoming.contains("12/19 週六 05:00 出發 · 預計 08:13 下山"));
        assertTrue(upcoming, upcoming.contains("和小美、大熊"));
        assertTrue(upcoming, upcoming.contains("裝備 5/8"));
        String done = allText(activity.findViewById(R.id.list_done_trips));
        assertTrue(done, done.contains("10/04 · 2 時 30 分"));
        assertTrue(done, done.contains("11/15 · 1 時 40 分"));
    }

    @Test
    public void tripEstimateDependsOnSport() {
        assertEquals(163, TripPlanActivity.estimateMinutes("HIKE", 4.4, 312, 0));
        assertEquals(75, TripPlanActivity.estimateMinutes("RUN", 10, 0, 0));
        assertEquals(120, TripPlanActivity.estimateMinutes("BIKE", 30, 500, 0));   // 自行車不算爬升 / Cycling ignores climb
        assertEquals(90, TripPlanActivity.estimateMinutes("WATER", 0, 0, 90));
    }

    @Test
    public void tripPlanForWaterAsksForActivityTime() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), TripPlanActivity.class)
                .putExtra(TripPlanActivity.EXTRA_PLACE_ID, 5L);   // 小琉球浮潛 / Xiaoliuqiu snorkelling
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class, intent).setup().get();
        assertEquals("小琉球浮潛", ((TextView) activity.findViewById(R.id.text_route_name)).getText().toString());
        assertEquals("1 時 30 分", ((TextView) activity.findViewById(R.id.text_estimate)).getText().toString());
        // 05:00 出發＋90 分＋休息 30 分 / 05:00 start + 90 min + 30 min rest
        assertEquals("07:00", ((TextView) activity.findViewById(R.id.text_return_time)).getText().toString());
        ((android.widget.EditText) activity.findViewById(R.id.input_duration)).setText("120");
        assertEquals("07:30", ((TextView) activity.findViewById(R.id.text_return_time)).getText().toString());
        assertNull(activity.findViewById(R.id.input_climb));
    }

    @Test
    public void tripPlanAsksForMissingDistanceAndClimb() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), TripPlanActivity.class)
                .putExtra(TripPlanActivity.EXTRA_PLACE_ID, 14L);   // 基隆山：沒有距離、爬升資料 / No distance or climb data
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class, intent).setup().get();
        assertEquals("登山口 → 基隆山", ((TextView) activity.findViewById(R.id.text_route_name)).getText().toString());
        ((android.widget.EditText) activity.findViewById(R.id.input_distance)).setText("3");
        ((android.widget.EditText) activity.findViewById(R.id.input_climb)).setText("300");
        // 3 km ÷ 2 km/h = 90 分＋爬升 300 m 30 分 / 90 min walking + 30 min for 300 m climb
        assertEquals("2 時 0 分", ((TextView) activity.findViewById(R.id.text_estimate)).getText().toString());
        assertEquals("07:30", ((TextView) activity.findViewById(R.id.text_return_time)).getText().toString());
    }

    @Test
    public void tripPlanElevationProfileFollowsTheTrip() {
        // 合歡山：推估的剖面，拖到底就是山頂 / 合歡山: an estimated profile whose right end is the summit
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        assertEquals("示意，非實測", ((TextView) activity.findViewById(R.id.text_profile_kind)).getText().toString());
        android.widget.SeekBar seek = activity.findViewById(R.id.seek_profile);
        seek.setProgress(100);
        // 2.2 km ÷ 2 km/h = 66 分＋爬升 312 m 31 分 / 66 min walking + 31 min climbing
        assertEquals("2.2 km · 海拔 3,417 m · 約 06:37 到", ((TextView) activity.findViewById(R.id.text_profile_at)).getText().toString());

        // 換成日月潭（自行車）就沒有剖面圖，換回玉山又出現 / No profile for 日月潭 (cycling); back for 玉山
        pickPlace(activity, "日月潭");
        assertNull(activity.findViewById(R.id.chart_profile));
        pickPlace(activity, "玉山");
        assertNotNull(activity.findViewById(R.id.chart_profile));
        com.sportmap.app.trip.ElevationApi.Route route = new com.sportmap.app.trip.ElevationApi.Route();
        route.placeId = 2;
        route.source = "測試來源";
        route.points = java.util.Arrays.asList(new com.sportmap.app.trip.ElevationApi.Point(0, 2600, null),
                new com.sportmap.app.trip.ElevationApi.Point(8.5, 3402, null), new com.sportmap.app.trip.ElevationApi.Point(10.9, 3952, null));
        activity.showElevation(route);
        assertEquals("依路標海拔", ((TextView) activity.findViewById(R.id.text_profile_kind)).getText().toString());
        String note = ((TextView) activity.findViewById(R.id.text_profile_note)).getText().toString();
        assertTrue(note, note.contains("8.5–10.9 km，平均坡度 23%"));
        assertTrue(note, note.contains("資料來源：測試來源"));
    }

    private static void pickPlace(TripPlanActivity activity, String query) {
        activity.findViewById(R.id.btn_change_place).performClick();
        android.app.Dialog sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        ((android.widget.EditText) sheet.findViewById(R.id.input_place_search)).setText(query);
        ((LinearLayout) sheet.findViewById(R.id.list_place_choices)).getChildAt(0).performClick();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void tripPlanProfileAppearsOnceDistanceAndClimbAreTyped() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), TripPlanActivity.class)
                .putExtra(TripPlanActivity.EXTRA_PLACE_ID, 14L);   // 基隆山 / No distance or climb data
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class, intent).setup().get();
        assertNull(activity.findViewById(R.id.chart_profile));
        ((android.widget.EditText) activity.findViewById(R.id.input_distance)).setText("3");
        ((android.widget.EditText) activity.findViewById(R.id.input_climb)).setText("300");
        assertNotNull(activity.findViewById(R.id.chart_profile));
        ((android.widget.EditText) activity.findViewById(R.id.input_climb)).setText("");
        assertNull(activity.findViewById(R.id.chart_profile));
    }

    @Test
    public void mapOpensTheBadgeMap() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        activity.findViewById(R.id.btn_badge_map).performClick();
        assertEquals(com.sportmap.app.map.BadgeMapActivity.class.getName(),
                org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
    }

    @Test
    public void longPressingATripAsksBeforeDeleting() {
        TripsActivity activity = Robolectric.buildActivity(TripsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        LinearLayout upcoming = activity.findViewById(R.id.list_upcoming_trips);
        upcoming.getChildAt(0).performLongClick();
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertTrue(dialog.isShowing());
        // 取消就不會刪 / Cancelling deletes nothing
        ((androidx.appcompat.app.AlertDialog) dialog).getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(dialog.isShowing());
        assertTrue(allText(upcoming).contains("合歡山主峰 雪季二訪"));
    }

    @Test
    public void tripLiveFollowsTheBackendTrip() {
        // 用沒有 id 的方式打開（不會呼叫後端），再套用一個後端回傳的行程
        // Open without an id (no backend calls), then apply a trip as the backend would return it
        TripLiveActivity activity = Robolectric.buildActivity(TripLiveActivity.class).setup().get();
        com.sportmap.app.trip.Trip t = new com.sportmap.app.trip.Trip();
        t.placeName = "日月潭環湖";
        t.sportType = "BIKE";
        t.startAt = "2026-12-27T08:00:00";
        t.returnAt = "2026-12-27T10:30:00";
        t.contactName = "小美";
        t.status = "ACTIVE";
        t.secondsUntilReturn = 3600 + 20 * 60;
        activity.apply(t);
        assertEquals("行進中 · 日月潭環湖", ((TextView) activity.findViewById(R.id.text_live_title)).getText().toString());
        assertEquals("預計 10:30 結束，還有 1 時 20 分", ((TextView) activity.findViewById(R.id.text_live_return)).getText().toString());

        // 後端說已逾時、再 10 分鐘通知 / The backend says overdue, contact notified in 10 minutes
        t.status = "OVERDUE";
        t.secondsUntilReturn = -60;
        t.secondsUntilNotify = 600L;
        activity.apply(t);
        assertEquals(TripLiveActivity.Mode.OVERDUE, activity.getMode());
        assertEquals("10:00", ((TextView) activity.findViewById(R.id.text_countdown)).getText().toString());

        t.status = "NOTIFIED";
        activity.apply(t);
        assertEquals("已通知 小美", ((TextView) activity.findViewById(R.id.text_notified)).getText().toString());
        t.status = "DONE";
        activity.apply(t);
        assertEquals(TripLiveActivity.Mode.SAFE, activity.getMode());
        assertEquals("行程結束，平安結束", ((TextView) activity.findViewById(R.id.text_trip_done)).getText().toString());
    }

    @Test
    public void tripPlanContactCanBeAFriend() {
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        assertEquals("媽媽", ((TextView) activity.findViewById(R.id.text_contact_name)).getText().toString());
        activity.findViewById(R.id.btn_change_contact).performClick();
        ShadowLooper.idleMainLooper();
        androidx.appcompat.app.AlertDialog dialog = (androidx.appcompat.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        // 第一個選項是第一位好友「阿哲」/ The first option is the first friend
        dialog.getListView().performItemClick(null, 0, 0);
        ShadowLooper.idleMainLooper();
        assertEquals("阿哲", ((TextView) activity.findViewById(R.id.text_contact_name)).getText().toString());
    }

    @Test
    public void weatherPicksHoursAroundTheStartAndIcons() {
        com.sportmap.app.trip.Weather w = TripPlanActivity.offlineWeather();   // 05～10 時 / 05:00-10:00
        // 06:00 出發也只有 6 筆可選，所以從 05 時開始 / Only 6 entries, so a 06:00 start still shows from 05:00
        assertEquals(5, TripPlanActivity.pickHours(w.hours, "2026-12-19T06:00:00").get(0).hour());
        com.sportmap.app.trip.Weather.Hour night = w.hours.get(0);
        assertEquals(R.drawable.ic_moon, TripPlanActivity.weatherIcon(night));   // 05 時晴天 / Clear at 05:00
        night.weather = "多雲短暫雨";
        assertEquals(R.drawable.ic_cloud, TripPlanActivity.weatherIcon(night));
        assertEquals(R.drawable.ic_sun, TripPlanActivity.weatherIcon(w.hours.get(3)));   // 08 時晴 / Clear at 08:00
        assertEquals("05 時", TripPlanActivity.hourLabel(w.hours.get(0), 1));
        // 登山預報 12 小時一段 / Mountain forecast in 12-hour periods
        com.sportmap.app.trip.Weather.Hour evening = new com.sportmap.app.trip.Weather.Hour();
        evening.time = "2026-12-18T18:00:00";
        assertEquals("夜間", TripPlanActivity.hourLabel(evening, 12));
        evening.time = "2026-12-19T06:00:00";
        assertEquals("白天", TripPlanActivity.hourLabel(evening, 12));
    }

    @Test
    public void placeFilterMatchesNameCountyAndSport() {
        List<Place> all = DemoData.places();
        assertEquals("合歡山主峰", TripPlanActivity.filterPlaces(all, "合歡", null).get(0).name);
        // 臺／台都可以 / Both 臺 and 台 match
        assertEquals(TripPlanActivity.filterPlaces(all, "台中", null).size(), TripPlanActivity.filterPlaces(all, "臺中", null).size());
        // 縣市＋運動 / County plus sport
        for (Place p : TripPlanActivity.filterPlaces(all, "南投", "HIKE")) {
            assertEquals("HIKE", p.sportType);
            assertEquals("南投縣", p.county);
        }
        assertEquals(39, TripPlanActivity.filterPlaces(all, " ", null).size());
        assertTrue(TripPlanActivity.filterPlaces(all, "不存在的山", null).isEmpty());
    }

    @Test
    public void tripPlanCanSwitchToAnotherPlace() {
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        activity.findViewById(R.id.btn_change_place).performClick();
        // 選單馬上打開，先用示範地點 / The picker opens at once with the demo places
        ShadowLooper.idleMainLooper();
        android.app.Dialog sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(sheet instanceof com.google.android.material.bottomsheet.BottomSheetDialog);
        ((android.widget.EditText) sheet.findViewById(R.id.input_place_search)).setText("日月潭");
        LinearLayout choices = sheet.findViewById(R.id.list_place_choices);
        assertEquals(1, choices.getChildCount());
        choices.getChildAt(0).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("日月潭環湖", ((TextView) activity.findViewById(R.id.text_route_name)).getText().toString());
        // 自行車 30 km → 2 時 0 分 / Cycling 30 km takes 2 h 0 min
        assertEquals("2 時 0 分", ((TextView) activity.findViewById(R.id.text_estimate)).getText().toString());
    }

    @Test
    public void plannedTripOpensWithItsDetails() {
        // 點「即將出發」的行程，打開規劃行程並帶 id / Tapping an upcoming trip opens the plan screen with its id
        TripsActivity list = Robolectric.buildActivity(TripsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        ((LinearLayout) list.findViewById(R.id.list_upcoming_trips)).getChildAt(0).performClick();
        Intent opened = org.robolectric.Shadows.shadowOf(list).getNextStartedActivity();
        assertEquals(TripPlanActivity.class.getName(), opened.getComponent().getClassName());
        assertEquals(3L, opened.getLongExtra(TripPlanActivity.EXTRA_TRIP_ID, -1));

        // 套用一個已儲存的日月潭行程 / Apply a saved Sun Moon Lake trip
        TripPlanActivity plan = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        com.sportmap.app.trip.Trip t = new com.sportmap.app.trip.Trip();
        t.id = 42;
        t.placeId = 10;
        t.placeName = "日月潭環湖";
        t.sportType = "BIKE";
        t.startAt = "2026-12-19T12:00:00";
        t.returnAt = "2026-12-19T15:00:00";
        t.distanceKm = 30;
        t.restMinutes = 60;
        t.companions = "小美、大熊";
        t.gearItems = "0,3,5";
        t.gearPacked = 3;
        t.contactName = "阿哲";
        t.contactUserId = 2L;
        plan.applyTrip(t);
        String page = allText(plan.findViewById(R.id.page_content));
        assertTrue(page, page.contains("日月潭環湖"));
        assertTrue(page, page.contains("2026/12/19"));
        assertTrue(page, page.contains("12:00"));
        // 30 km 自行車 120 分＋休息 60 分 → 15:00 / 120 min by bike plus 60 min rest
        assertEquals("15:00", ((TextView) plan.findViewById(R.id.text_return_time)).getText().toString());
        assertEquals("已準備 3 / 8", ((TextView) plan.findViewById(R.id.text_gear_count)).getText().toString());
        assertEquals("阿哲", ((TextView) plan.findViewById(R.id.text_contact_name)).getText().toString());
        assertEquals("儲存變更", ((TextView) plan.findViewById(R.id.btn_save_trip)).getText().toString());
    }

    @Test
    public void tripCardWeatherSummary() {
        com.sportmap.app.trip.Weather w = new com.sportmap.app.trip.Weather();
        w.periodHours = 12;
        String[][] periods = {{"2026-12-18T18:00:00", "晴", "1", "-3", "0"}, {"2026-12-19T06:00:00", "多雲時晴", "8", "2", "30"}};
        for (String[] p : periods) {
            com.sportmap.app.trip.Weather.Hour h = new com.sportmap.app.trip.Weather.Hour();
            h.time = p[0];
            h.weather = p[1];
            h.temperature = Integer.parseInt(p[2]);
            h.minTemperature = Integer.parseInt(p[3]);
            h.rainChance = Integer.parseInt(p[4]);
            w.hours.add(h);
        }
        // 05:00 出發看前一晚那段；溫度範圍用最低溫到最高 / A 05:00 start reads the overnight period; low to high
        assertEquals("晴 -3～8°C · 降雨 30%", com.sportmap.app.trip.TripListFragment.weatherSummary(w, "2026-12-19T05:00:00"));
        assertEquals("多雲時晴 -3～8°C · 降雨 30%", com.sportmap.app.trip.TripListFragment.weatherSummary(w, "2026-12-19T09:00:00"));
        // 前一晚那段是「前一天 18 時」，不能跟當天 18 時搞混 / The overnight period is the previous day's 18:00
        assertEquals(1, TripPlanActivity.coveringIndex(w.hours, "2026-12-19T20:00:00"));
        w.demo = true;
        assertTrue(com.sportmap.app.trip.TripListFragment.weatherSummary(w, "2026-12-19T05:00:00").endsWith("· 示範資料"));
        // 太遠沒有預報 / Too far ahead: no forecast
        w.hours.clear();
        assertEquals("出發前 1 週內提供預報", com.sportmap.app.trip.TripListFragment.weatherSummary(w, "2026-12-19T05:00:00"));
        w.periodHours = 1;
        assertEquals("出發前 3 天內提供預報", com.sportmap.app.trip.TripListFragment.weatherSummary(w, "2026-12-19T05:00:00"));
    }

    @Test
    public void gearFromTripUsesItemsOrCount() {
        boolean[] items = TripPlanActivity.gearFromTrip("0,3,5", 3, 8);
        assertTrue(items[0] && items[3] && items[5]);
        assertFalse(items[1]);
        // 舊資料只有數量：勾前 2 項 / Older data has only a count: the first 2
        boolean[] firstTwo = TripPlanActivity.gearFromTrip(null, 2, 8);
        assertTrue(firstTwo[0] && firstTwo[1]);
        assertFalse(firstTwo[2]);
    }

    @Test
    public void placeDetailFromAJournalShowsThatPlace() {
        // 日誌只傳地點名稱，不能變成合歡山 / A journal passes only the name; it must not turn into 合歡山
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), PlaceDetailActivity.class)
                .putExtra(PlaceDetailActivity.EXTRA_NAME, "七星山");
        PlaceDetailActivity activity = Robolectric.buildActivity(PlaceDetailActivity.class, intent).setup().get();
        assertEquals("七星山", ((TextView) activity.findViewById(R.id.text_name)).getText().toString());
        assertEquals("台北市 · 北投區 · 登山", ((TextView) activity.findViewById(R.id.text_subtitle)).getText().toString());
    }

    @Test
    public void litPlacesComeFromCheckInsWhenKnown() {
        List<Place> all = DemoData.places();
        Place yushan = all.get(1);   // 玉山主峰，不在示範點亮清單 / Not in the demo lit list
        // 還不知道打卡資料：用示範清單 / Check-ins unknown: the demo list
        assertFalse(com.sportmap.app.map.MapFragment.isLit(yushan, null));
        assertEquals("3 / 19", com.sportmap.app.map.MapFragment.countyProgress(all, null));
        // 後端說只有玉山（補登也算）亮 / The backend says only Yushan is lit
        java.util.Set<Long> lit = new java.util.HashSet<>(java.util.Collections.singletonList(yushan.id));
        assertTrue(com.sportmap.app.map.MapFragment.isLit(yushan, lit));
        assertFalse(com.sportmap.app.map.MapFragment.isLit(all.get(0), lit));
        assertEquals("1 / 19", com.sportmap.app.map.MapFragment.countyProgress(all, lit));
    }

    @Test
    public void mapRetriesTheBackendAfterDemoData() {
        assertFalse(com.sportmap.app.map.MapFragment.reuseCache(null, false));
        assertFalse(com.sportmap.app.map.MapFragment.reuseCache(DemoData.places(), true));   // 上次是示範資料 / Last time was demo data
        assertTrue(com.sportmap.app.map.MapFragment.reuseCache(DemoData.places(), false));
    }

    @Test
    public void tripLiveStopsPollingInTheBackground() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), TripLiveActivity.class)
                .putExtra(TripLiveActivity.EXTRA_TRIP_ID, 7L);
        org.robolectric.android.controller.ActivityController<TripLiveActivity> controller =
                Robolectric.buildActivity(TripLiveActivity.class, intent).setup();
        assertTrue(controller.get().isPolling());
        controller.pause().stop();
        assertFalse(controller.get().isPolling());
        controller.start().resume();
        assertTrue(controller.get().isPolling());
    }

    @Test
    public void iceWarningUsesTheMinimum() {
        // 平均 1°C、最低 -3°C 的夜晚要提醒結冰 / A night averaging 1°C with a low of -3°C must warn about ice
        com.sportmap.app.trip.Weather.Hour night = new com.sportmap.app.trip.Weather.Hour();
        night.time = "2026-12-18T18:00:00";
        night.temperature = 1;
        night.minTemperature = -3;
        com.sportmap.app.trip.Weather.Hour day = new com.sportmap.app.trip.Weather.Hour();
        day.time = "2026-12-19T06:00:00";
        day.temperature = 8;
        assertEquals(Integer.valueOf(-3), TripPlanActivity.lowestTemperature(java.util.Arrays.asList(night, day)));
        // 沒有最低溫就用溫度 / Without a minimum, the temperature is used
        assertEquals(Integer.valueOf(8), TripPlanActivity.lowestTemperature(java.util.Collections.singletonList(day)));
    }

    @Test
    public void tripPlanWeatherCardFollowsPlaceAndDate() {
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        assertNotNull(activity.findViewById(R.id.weather_body));
        String card = allText(activity.findViewById(R.id.page_content));
        assertTrue(card, card.contains("天氣預報 · 合歡山主峰 12/19"));
        findEditTextWithText(activity.getWindow().getDecorView(), "2026/12/19").setText("2026/12/26");
        card = allText(activity.findViewById(R.id.page_content));
        assertTrue(card, card.contains("天氣預報 · 合歡山主峰 12/26"));
    }

    @Test
    public void tripPlanParsesDateAndTime() {
        assertEquals(java.time.LocalDateTime.of(2026, 12, 19, 5, 0), TripPlanActivity.parseStart("2026/12/19", "05:00"));
        assertEquals(java.time.LocalDateTime.of(2027, 1, 3, 6, 30), TripPlanActivity.parseStart(" 2027/1/3 ", "6:30"));
        assertEquals(null, TripPlanActivity.parseStart("12/19", "05:00"));
        assertEquals(null, TripPlanActivity.parseStart("2026/12/19", "25:00"));
    }

    @Test
    public void tripPlanReturnTimeFollowsStartTime() {
        TripPlanActivity activity = Robolectric.buildActivity(TripPlanActivity.class).setup().get();
        TextView back = activity.findViewById(R.id.text_return_time);
        android.widget.EditText time = findEditTextWithText(activity.getWindow().getDecorView(), "05:00");
        time.setText("06:00");
        assertEquals("09:13", back.getText().toString());
        time.setText("abc");
        assertEquals("--:--", back.getText().toString());
        // 時間不對時按儲存不會送出，也不會閃退 / Saving with a bad time sends nothing and does not crash
        activity.findViewById(R.id.btn_save_trip).performClick();
        assertEquals("儲存行程", ((TextView) activity.findViewById(R.id.btn_save_trip)).getText().toString());
    }

    private static android.widget.EditText findEditTextWithText(View view, String text) {
        if (view instanceof android.widget.EditText && text.equals(((android.widget.EditText) view).getText().toString())) {
            return (android.widget.EditText) view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                android.widget.EditText found = findEditTextWithText(group.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    public void tripLiveGoesThroughSafetyStates() {
        TripLiveActivity activity = Robolectric.buildActivity(TripLiveActivity.class).setup().get();
        assertEquals(TripLiveActivity.Mode.ACTIVE, activity.getMode());
        activity.findViewById(R.id.btn_demo_overdue).performClick();
        assertEquals(TripLiveActivity.Mode.OVERDUE, activity.getMode());
        assertEquals("30:00", ((TextView) activity.findViewById(R.id.text_countdown)).getText().toString());
        ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
        // 倒數有在跑（不比對精確秒數，避免計時誤差）/ The countdown is running (no exact second, to avoid timing jitter)
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_countdown)).getText().toString().startsWith("29:5"));
        activity.findViewById(R.id.btn_demo_timeout).performClick();
        assertEquals(TripLiveActivity.Mode.NOTIFIED, activity.getMode());
        assertNotNull(activity.findViewById(R.id.text_notified));
    }

    @Test
    public void eventDetailDivisionsAndFinish() {
        EventDetailActivity activity = Robolectric.buildActivity(EventDetailActivity.class).setup().get();
        ((LinearLayout) activity.findViewById(R.id.row_divisions)).getChildAt(1).performClick();   // 10K
        activity.findViewById(R.id.btn_demo_finish).performClick();
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_finished)).getText().toString().contains("10K"));
    }

    // ===== 第七批：帳號與設定（工作包 A＋B）/ Batch 7: account and settings =====
    // 沒有登入（測試不連後端），所以各畫面顯示示範內容；這裡確認畫面打得開、不會閃退
    // Nobody is signed in during tests, so screens show demo content; this checks they open without crashing

    @Test
    public void settingsSearchFilters() {
        com.sportmap.app.profile.SettingsActivity activity =
                Robolectric.buildActivity(com.sportmap.app.profile.SettingsActivity.class).setup().get();
        assertTrue(activity.render("") >= 10);
        assertTrue(activity.render("密碼") >= 1);
        assertTrue(activity.render("深色") >= 1);
        assertEquals(0, activity.render("找不到的東西"));
        type(activity, R.id.field_settings_search, "刪除");
        assertTrue(((LinearLayout) activity.findViewById(R.id.list_settings_items)).getChildCount() > 0);
    }

    @Test
    public void settingsScreensOpen() {
        Class<?>[] screens = {
                com.sportmap.app.profile.SettingsActivity.class,
                com.sportmap.app.profile.ProfilePreviewActivity.class,
                com.sportmap.app.profile.AccountActivity.class,
                com.sportmap.app.profile.SecurityActivity.class,
                com.sportmap.app.profile.PrivacyZonesActivity.class,
                com.sportmap.app.profile.BlockedUsersActivity.class,
                com.sportmap.app.profile.PreferencesActivity.class,
                com.sportmap.app.profile.DataStorageActivity.class,
                com.sportmap.app.profile.SubscriptionActivity.class,
                com.sportmap.app.profile.AccountManageActivity.class,
                com.sportmap.app.profile.SupportActivity.class};
        for (Class<?> screen : screens) {
            @SuppressWarnings("unchecked")
            android.app.Activity activity = Robolectric.buildActivity((Class<android.app.Activity>) screen).setup().get();
            LinearLayout content = activity.findViewById(R.id.page_content);
            assertTrue(screen.getSimpleName(), content.getChildCount() > 0);
        }
    }

    @Test
    public void profilePreviewSwitchesAudience() {
        com.sportmap.app.profile.ProfilePreviewActivity activity =
                Robolectric.buildActivity(com.sportmap.app.profile.ProfilePreviewActivity.class).setup().get();
        String asStranger = allText(activity.findViewById(R.id.preview_body));
        ((LinearLayout) activity.findViewById(R.id.segment_preview_as)).getChildAt(1).performClick();   // 好友 / friend
        String asFriend = allText(activity.findViewById(R.id.preview_body));
        assertTrue(asStranger, asStranger.contains("已隱藏"));
        assertFalse(asFriend, asFriend.contains("已隱藏"));
    }

    @Test
    public void notificationsCanOpenOnSettingsTab() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), NotificationsActivity.class)
                .putExtra(NotificationsActivity.EXTRA_TAB, 1);
        NotificationsActivity activity = Robolectric.buildActivity(NotificationsActivity.class, intent).setup().get();
        assertEquals(1, ((TabLayout) activity.findViewById(R.id.notification_tabs)).getSelectedTabPosition());
        assertTrue(((LinearLayout) activity.findViewById(R.id.page_content)).getChildCount() > 0);
    }

    @Test
    public void twoFactorQrCodeIsDrawn() {
        android.graphics.Bitmap qr = com.sportmap.app.profile.SecurityActivity.qrBitmap(
                "otpauth://totp/test?secret=JBSWY3DPEHPK3PXP&issuer=SportMap", 200);
        assertNotNull(qr);
        assertEquals(200, qr.getWidth());
    }

    @Test
    public void profileEditHasNewFields() {
        ProfileEditActivity activity = Robolectric.buildActivity(ProfileEditActivity.class).setup().get();
        assertNotNull(activity.findViewById(R.id.field_username));
        assertNotNull(activity.findViewById(R.id.field_region));
        assertEquals("未設定", ((TextView) activity.findViewById(R.id.text_birthday)).getText().toString());
        assertEquals(4, ((ChipGroup) activity.findViewById(R.id.chips_gender)).getChildCount());
    }

    // ===== 第 4 份：統計與成就接後端 / Share 4: stats and achievements on backend data =====

    @Test
    public void statsShowBackendNumbers() {
        MainActivity activity = openFootprints();
        activity.findViewById(R.id.segment_right).performClick();   // 統計 / stats
        ShadowLooper.idleMainLooper();
        Fragment host = activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        StatsFragment stats = (StatsFragment) host.getChildFragmentManager().findFragmentById(R.id.footprints_container);
        assertTrue(stats.isDemo(2));

        // 假的後端回應：年，只有 3 月有一筆 12.5 km 的路跑 / Fake backend answer: one 12.5 km run in March
        StatsResponse r = new StatsResponse();
        r.range = "year";
        r.label = "2026 年";
        r.barUnit = "月";
        r.barLabels = new ArrayList<>();
        r.bars = new double[12][4];
        for (int i = 1; i <= 12; i++) {
            r.barLabels.add(String.valueOf(i));
        }
        r.bars[2][2] = 12.5;
        r.current = new StatsResponse.Totals();
        r.current.distanceKm = 12.5;
        r.current.hours = 1.2;
        r.current.climbM = 0;
        r.current.checkins = 1;
        r.previous = new StatsResponse.Totals();
        r.compareWord = "比去年同期";
        r.heat = new int[4][7];
        r.heat[0][6] = 1;
        r.habit = "你最常在週日清晨運動，平均每月打卡 0.1 次。";
        r.habitBold = "週日清晨";
        r.regions = new ArrayList<>();
        StatsResponse.RegionCount taipei = new StatsResponse.RegionCount();
        taipei.county = "台北市";
        taipei.label = "台北";
        taipei.count = 1;
        r.regions.add(taipei);
        r.paceLabels = new ArrayList<>(java.util.Collections.singletonList("3月"));
        r.paceSeconds = new double[]{336};
        r.countiesVisited = 17;
        r.countiesTotal = 22;
        stats.applyResponse(2, r);

        assertFalse(stats.isDemo(2));
        assertEquals("2026 年", ((TextView) activity.findViewById(R.id.text_range)).getText().toString());
        String kpi = allText(activity.findViewById(R.id.grid_kpi));
        assertTrue(kpi, kpi.contains("12.5 km"));
        assertTrue(kpi, kpi.contains("+12.5 km 比去年同期"));
        assertTrue(((TextView) activity.findViewById(R.id.text_bar_title)).getText().toString().startsWith("3月"));
        assertTrue(((TextView) activity.findViewById(R.id.text_pace)).getText().toString().contains("5'36\""));
        assertEquals(1, ((LinearLayout) activity.findViewById(R.id.list_regions)).getChildCount());
        assertEquals("已造訪 17 個縣市，還有 5 個縣市等你點亮",
                ((TextView) activity.findViewById(R.id.text_regions_summary)).getText().toString());
        assertEquals("每公里秒數，越低越快", ((TextView) activity.findViewById(R.id.text_pace_hint)).getText().toString());
    }

    @Test
    public void statsDemoSentencesMatchThePrototype() {
        MainActivity activity = openFootprints();
        activity.findViewById(R.id.segment_right).performClick();   // 統計 / stats
        ShadowLooper.idleMainLooper();
        assertEquals("已造訪 6 個縣市，還有 16 個縣市等你點亮",
                ((TextView) activity.findViewById(R.id.text_regions_summary)).getText().toString());
        assertEquals("每公里秒數，越低越快 · 比上個月快 7 秒",
                ((TextView) activity.findViewById(R.id.text_pace_hint)).getText().toString());
    }

    @Test
    public void achievementsShowBackendData() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_achievements);
        ShadowLooper.idleMainLooper();
        AchievementsFragment fragment = (AchievementsFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.fragment_container);

        GamificationModels.Achievements a = new GamificationModels.Achievements();
        a.earned = 1;
        a.total = 2;
        a.badges = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            GamificationModels.Badge b = new GamificationModels.Badge();
            b.code = "B" + i;
            b.name = i == 0 ? "初次點亮" : "百岳收藏家";
            b.rarityLabel = i == 0 ? "普通" : "史詩";
            b.icon = i == 0 ? "pin" : "mountain";
            b.current = i == 0 ? 1 : 2;
            b.target = i == 0 ? 1 : 3;
            b.earned = i == 0;
            a.badges.add(b);
        }
        fragment.applyAchievements(a);
        String all = allText(activity.findViewById(R.id.content));
        assertTrue(all, all.contains("2 / 3"));
        assertTrue(allText(activity.findViewById(R.id.row_summary)).contains("1 / 2"));

        GamificationModels.Titles t = new GamificationModels.Titles();
        t.owned = 1;
        t.total = 2;
        t.titles = new ArrayList<>();
        GamificationModels.Title owned = new GamificationModels.Title();
        owned.code = "DAWN_RUNNER";
        owned.name = "破曉跑者";
        owned.condition = "清晨 6 點前路跑打卡 10 次";
        owned.owned = true;
        owned.equipped = true;
        owned.current = 10;
        owned.target = 10;
        GamificationModels.Title locked = new GamificationModels.Title();
        locked.code = "PEAK_HUNTER";
        locked.name = "百岳獵人";
        locked.condition = "登上 3 座百岳";
        locked.current = 2;
        locked.target = 3;
        t.titles.add(owned);
        t.titles.add(locked);
        fragment.applyTitles(t);
        ((TabLayout) activity.findViewById(R.id.tabs)).getTabAt(2).select();
        ShadowLooper.idleMainLooper();
        String titles = allText(activity.findViewById(R.id.content));
        assertTrue(titles, titles.contains("使用中"));
        assertTrue(titles, titles.contains("登上 3 座百岳（2 / 3）"));
        assertEquals("目前稱號 · 破曉跑者", ((TextView) activity.findViewById(R.id.text_current_title)).getText().toString());
    }

    // ===== 第 5 份 社群與賽事（後端沒開時用示範資料）/ Share 5: social and events (demo data without a backend) =====

    @Test
    public void feedCommentDialogOpens() {
        MainActivity activity = openSocial();
        activity.findViewById(R.id.btn_comment).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog());
        assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing());
    }

    @Test
    public void feedCheerToggles() {
        MainActivity activity = openSocial();
        TextView cheer = activity.findViewById(R.id.btn_cheer);
        String before = cheer.getText().toString();
        cheer.performClick();
        ShadowLooper.idleMainLooper();
        String after = ((TextView) activity.findViewById(R.id.btn_cheer)).getText().toString();
        assertFalse(before.equals(after));
    }

    @Test
    public void leaderboardHasDemoCheckInCard() {
        MainActivity activity = openSocial();
        ((TabLayout) activity.findViewById(R.id.social_tabs)).getTabAt(1).select();
        ShadowLooper.idleMainLooper();
        String text = allText(activity.findViewById(R.id.list));
        assertTrue(text.contains("GPS 打卡 10 km"));
        assertTrue(text.contains("手動補登"));
    }

    @Test
    public void groupDetailOpensById() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), GroupDetailActivity.class)
                .putExtra(GroupDetailActivity.EXTRA_ID, 2L);
        GroupDetailActivity activity = Robolectric.buildActivity(GroupDetailActivity.class, intent).setup().get();
        assertNotNull(activity.findViewById(R.id.text_member_count));
        activity.findViewById(R.id.btn_share).performClick();
    }

    @Test
    public void eventDetailOpensByIdAndTogglesFinish() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), EventDetailActivity.class)
                .putExtra(EventDetailActivity.EXTRA_ID, 3L);
        EventDetailActivity activity = Robolectric.buildActivity(EventDetailActivity.class, intent).setup().get();
        activity.findViewById(R.id.btn_demo_finish).performClick();
        assertNotNull(activity.findViewById(R.id.text_finished));
        activity.findViewById(R.id.btn_demo_finish).performClick();
        assertEquals(null, activity.findViewById(R.id.text_finished));
    }

    // ===== 第二輪：運動清單 / Round 2: theme packs =====

    /** 沒登入時用示範資料走一遍：開始 → 完成每個任務 → 拿到徽章 / Not signed in: start, finish every task, get the badge */
    @Test
    public void themePacksDemoFlow() {
        android.app.Activity list = Robolectric.buildActivity(com.sportmap.app.goal.PacksActivity.class).setup().get();
        assertTrue(allText(list.findViewById(R.id.page_content)).contains("體態鍛鍊"));

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), com.sportmap.app.goal.PackDetailActivity.class)
                .putExtra(com.sportmap.app.goal.PackDetailActivity.EXTRA_CODE, "body");
        android.app.Activity detail = Robolectric.buildActivity(com.sportmap.app.goal.PackDetailActivity.class, intent).setup().get();
        LinearLayout bottom = detail.findViewById(R.id.page_bottom);
        bottom.getChildAt(0).performClick();   // 開始這個主題 / start
        for (int i = 0; i < 4; i++) {
            bottom.getChildAt(0).performClick();   // 示範：完成任務 / demo: finish a task
        }
        String all = allText(detail.findViewById(R.id.page_content));
        assertTrue(all, all.contains("4 / 4 個任務"));
        assertTrue(all, all.contains("拿到「全能鍛鍊者」"));
        bottom.getChildAt(0).performClick();   // 重新示範 / start over
        assertTrue(allText(detail.findViewById(R.id.page_content)).contains("0 / 4 個任務"));
    }

    // ===== 第二輪第 5 份：加好友、朋友的獎章（後端沒開時用示範資料）/ Round 2 share 5: friends and their badges =====

    @Test
    public void socialAddFriendButtonOpensAddFriend() {
        MainActivity activity = openSocial();
        activity.findViewById(R.id.btn_add_friend).performClick();
        Intent next = org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(com.sportmap.app.social.AddFriendActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void addFriendSearchSendAndAccept() {
        com.sportmap.app.social.AddFriendActivity activity =
                Robolectric.buildActivity(com.sportmap.app.social.AddFriendActivity.class).setup().get();
        View root = activity.getWindow().getDecorView();
        ((android.widget.EditText) root.findViewWithTag("friend_search_input")).setText("rain");
        root.findViewWithTag("friend_search_button").performClick();
        View add = root.findViewWithTag("friend_add_rain_run");
        assertNotNull(add);
        add.performClick();
        assertTrue(allText(root).contains("取消邀請"));
        // 接受阿德的邀請 → 出現「看朋友的獎章」/ Accept 阿德 → the badge link appears
        root.findViewWithTag("friend_accept_ade_bike").performClick();
        assertNotNull(root.findViewWithTag("friend_accepted_link"));
    }

    @Test
    public void friendBadgesFilterAndPrivateFriend() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), com.sportmap.app.social.FriendBadgesActivity.class)
                .putExtra(com.sportmap.app.social.FriendBadgesActivity.EXTRA_USERNAME, "zhe_run")
                .putExtra(com.sportmap.app.social.FriendBadgesActivity.EXTRA_NAME, "阿哲");
        com.sportmap.app.social.FriendBadgesActivity activity =
                Robolectric.buildActivity(com.sportmap.app.social.FriendBadgesActivity.class, intent).setup().get();
        View root = activity.getWindow().getDecorView();
        assertTrue(allText(root).contains("阿哲 的徽章"));
        // 切到「我還沒有」：每一列都標「我還沒有」/ "I don't have it": every row is tagged so
        ViewGroup filter = (ViewGroup) root.findViewWithTag("friend_badge_filter");
        filter.getChildAt(1).performClick();
        String list = allText(root.findViewWithTag("friend_badges_list"));
        assertFalse(list.contains("我也有"));
        assertTrue(list.contains("我還沒有"));

        Intent bear = new Intent(ApplicationProvider.getApplicationContext(), com.sportmap.app.social.FriendBadgesActivity.class)
                .putExtra(com.sportmap.app.social.FriendBadgesActivity.EXTRA_USERNAME, "bear_hike")
                .putExtra(com.sportmap.app.social.FriendBadgesActivity.EXTRA_NAME, "大熊");
        com.sportmap.app.social.FriendBadgesActivity hidden =
                Robolectric.buildActivity(com.sportmap.app.social.FriendBadgesActivity.class, bear).setup().get();
        assertNotNull(hidden.getWindow().getDecorView().findViewWithTag("friend_badges_hidden"));
    }

    @Test
    public void leaderboardTapFriendOpensBadges() {
        MainActivity activity = openSocial();
        ((TabLayout) activity.findViewById(R.id.social_tabs)).getTabAt(1).select();
        ShadowLooper.idleMainLooper();
        activity.getWindow().getDecorView().findViewWithTag("leader_row_阿哲").performClick();
        Intent next = org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(com.sportmap.app.social.FriendBadgesActivity.class.getName(), next.getComponent().getClassName());
        assertEquals("zhe_run", next.getStringExtra(com.sportmap.app.social.FriendBadgesActivity.EXTRA_USERNAME));
    }

    @Test
    public void groupCreateHasThemePackChips() {
        GroupCreateActivity activity = Robolectric.buildActivity(GroupCreateActivity.class).setup().get();
        ViewGroup packs = activity.findViewById(R.id.chips_pack);
        assertEquals(7, packs.getChildCount());
        packs.getChildAt(1).performClick();
        activity.findViewById(R.id.btn_publish).performClick();
        assertTrue(((TextView) activity.findViewById(R.id.text_published)).getText().toString().contains("揪團交朋友"));
    }

    // 明信片三個畫面（沒登入時的示範資料）；完整流程在 postcard/PostcardScreensTest
    // The three postcard screens with demo data; the full flow is in postcard/PostcardScreensTest
    @Test
    public void postcardScreensOpen() {
        com.sportmap.app.postcard.PostcardInboxActivity inbox =
                Robolectric.buildActivity(com.sportmap.app.postcard.PostcardInboxActivity.class).setup().get();
        inbox.findViewById(R.id.btn_postcard_fast_forward).performClick();
        ((TabLayout) inbox.findViewById(R.id.postcard_tabs)).getTabAt(1).select();
        assertNotNull(inbox.findViewById(R.id.list_postcard_sent));

        Intent bear = com.sportmap.app.postcard.PostcardDetailActivity.intent(inbox, -1, false);
        com.sportmap.app.postcard.PostcardDetailActivity detail =
                Robolectric.buildActivity(com.sportmap.app.postcard.PostcardDetailActivity.class, bear).setup().get();
        detail.findViewById(R.id.btn_postcard_flip).performClick();
        detail.findViewById(R.id.btn_postcard_reply).performClick();
        ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);

        assertNotNull(Robolectric.buildActivity(com.sportmap.app.postcard.PostcardWriteActivity.class).setup().get()
                .findViewById(R.id.page_content));
    }
}

package com.sportmap.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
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
        assertEquals("南投縣 · 信義鄉 · 登山", ((TextView) activity.findViewById(R.id.text_subtitle)).getText().toString());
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
            next.performClick();   // 完成 / done
            assertEquals(View.VISIBLE, activity.findViewById(R.id.step_done).getVisibility());
            activity.findViewById(R.id.btn_restart).performClick();
            assertEquals(View.VISIBLE, activity.findViewById(R.id.step_method).getVisibility());
        }
    }

    // ===== 第二批 / Batch 2 =====

    private MainActivity openFootprints() {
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
        assertEquals(7, ((LinearLayout) activity.findViewById(R.id.list_settings)).getChildCount());   // 4 列＋3 條分隔線 / 4 rows + 3 dividers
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
}

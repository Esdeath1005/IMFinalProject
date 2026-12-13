package com.sportmap.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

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
        assertEquals(5, ((LinearLayout) activity.findViewById(R.id.list_settings)).getChildCount());   // 3 列＋2 條分隔線 / 3 rows + 2 dividers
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

    @Test
    public void registerValidatesThenVerifies() {
        RegisterActivity activity = Robolectric.buildActivity(RegisterActivity.class).setup().get();
        activity.findViewById(R.id.btn_submit).performClick();   // 空白：不會前進 / empty: stays
        assertEquals(false, activity.isVerifying());
        activity.findViewById(R.id.btn_fill_demo).performClick();
        activity.findViewById(R.id.btn_submit).performClick();
        assertEquals(true, activity.isVerifying());
        assertEquals(false, activity.findViewById(R.id.btn_verify).isEnabled());
        type(activity, R.id.field_code, "123456");
        assertEquals(true, activity.findViewById(R.id.btn_verify).isEnabled());
    }

    @Test
    public void loginCountsFailuresAndSucceeds() {
        LoginActivity activity = Robolectric.buildActivity(LoginActivity.class).setup().get();
        type(activity, R.id.field_email, "trail@example.com");
        type(activity, R.id.field_password, "wrong");
        activity.findViewById(R.id.btn_submit).performClick();
        assertEquals(true, ((TextView) activity.findViewById(R.id.text_login_error)).getText().toString().contains("還可以再試 4 次"));
        activity.findViewById(R.id.btn_fill_demo).performClick();
        activity.findViewById(R.id.btn_submit).performClick();
        assertEquals("嗨，山林小徑", ((TextView) activity.findViewById(R.id.text_welcome_back)).getText().toString());
    }

    @Test
    public void forgotPasswordSends() {
        LoginActivity activity = Robolectric.buildActivity(LoginActivity.class).setup().get();
        activity.findViewById(R.id.btn_forgot).performClick();
        activity.findViewById(R.id.btn_send_reset).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.text_reset_sent).getVisibility());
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
}

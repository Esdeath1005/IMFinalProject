package com.sportmap.app.goal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.Gson;
import com.sportmap.app.FakeCall;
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
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 運動清單與主題包詳情：後端用假的，不用開模擬器。
 * The pack list and detail screens with a fake backend; no emulator needed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PackScreensTest {

    private final PackApi realList = PacksActivity.api;
    private final PackApi realDetail = PackDetailActivity.api;

    // 假後端的回覆；null 代表連不到 / The fake backend's answers; null means unreachable
    private Response<List<PackModels.Summary>> list;
    private Response<PackModels.Detail> detail;
    private Response<PackModels.Detail> started;

    @Before
    public void setUp() {
        PackDemo.reset();
        Session.signIn("token", 1, "tester", "測試者");
        PackApi fake = new PackApi() {
            @Override
            public Call<List<PackModels.Summary>> list() {
                return answer(list);
            }

            @Override
            public Call<PackModels.Detail> detail(String code) {
                return answer(detail);
            }

            @Override
            public Call<PackModels.Detail> start(String code) {
                return answer(started);
            }
        };
        PacksActivity.api = fake;
        PackDetailActivity.api = fake;
    }

    @After
    public void tearDown() {
        PacksActivity.api = realList;
        PackDetailActivity.api = realDetail;
        Session.clear();
        PackDemo.reset();
    }

    @Test
    public void listGroupsPacksByState() {
        list = Response.success(Arrays.asList(
                summary("body", "體態鍛鍊", "2026-12-20T09:00:00", null, "一週運動 3 次，還差 2 次"),
                summary("date", "約會散步", null, null, null),
                summary("relax", "紓壓放空", "2026-12-01T09:00:00", "2026-12-20T09:00:00", null)));
        Activity a = openList();
        String all = allText(a.findViewById(R.id.page_content));
        assertTrue(all, all.contains("下一步：一週運動 3 次，還差 2 次"));
        assertTrue(all, all.indexOf("進行中") < all.indexOf("體態鍛鍊"));
        assertTrue(all, all.indexOf("更多主題") < all.indexOf("約會散步"));
        assertTrue(all, all.indexOf("已完成") < all.indexOf("紓壓放空"));
        assertEquals(View.GONE, demoTag(a).getVisibility());

        a.findViewById(R.id.page_content).findViewWithTag("body").performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals("body", next.getStringExtra(PackDetailActivity.EXTRA_CODE));
    }

    @Test
    public void emptyListShowsAHint() {
        list = Response.success(Arrays.asList());
        assertTrue(allText(openList().findViewById(R.id.page_content)).contains("目前沒有上架的主題包"));
    }

    @Test
    public void backendDownShowsLabelledDemoData() {
        Activity a = openList();
        assertEquals(View.VISIBLE, demoTag(a).getVisibility());
        assertTrue(allText(a.findViewById(R.id.page_content)).contains("體態鍛鍊"));

        Activity d = openDetail("body");
        assertEquals(View.VISIBLE, demoTag(d).getVisibility());
        assertTrue(allText(d.findViewById(R.id.page_content)).contains("登山累積爬升"));
    }

    /** 示範資料沒有的主題包：顯示訊息，不閃退 / A pack without demo data shows a message instead of crashing */
    @Test
    public void backendDownWithoutDemoData() {
        assertTrue(allText(openDetail("friends").findViewById(R.id.page_content)).contains("請稍後再試"));
    }

    @Test
    public void startingAPackShowsTheCheckInButton() {
        detail = Response.success(detail(null, null, 0, false));
        started = Response.success(detail("2026-12-27T09:00:00", null, 320, false));
        Activity a = openDetail("body");
        View bottom = a.findViewById(R.id.page_bottom);
        assertNull(bottom.findViewWithTag(PackDetailActivity.TAG_CHECK_IN));

        bottom.findViewWithTag(PackDetailActivity.TAG_START).performClick();
        assertNull(bottom.findViewWithTag(PackDetailActivity.TAG_START));
        assertNull(bottom.findViewWithTag(PackDetailActivity.TAG_SIMULATE));   // 真資料沒有示範按鈕 / no demo button on real data
        assertTrue(allText(a.findViewById(R.id.page_content)).contains("320 / 1,200 m"));

        // 去打卡 → 回到地圖選地點 / Check in goes to the map to pick a place
        bottom.findViewWithTag(PackDetailActivity.TAG_CHECK_IN).performClick();
        assertEquals(MainActivity.class.getName(),
                Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());
    }

    /** 開始失敗時按鈕要能再按 / The button works again after a failed start */
    @Test
    public void aFailedStartCanBeRetried() {
        detail = Response.success(detail(null, null, 0, false));
        Activity a = openDetail("body");
        View start = a.findViewById(R.id.page_bottom).findViewWithTag(PackDetailActivity.TAG_START);
        start.performClick();
        assertTrue(start.isEnabled());
        assertEquals(View.GONE, demoTag(a).getVisibility());   // 不會換成示範資料 / does not switch to demo data
    }

    @Test
    public void finishedWithAndWithoutTheBadge() {
        detail = Response.success(detail("2026-12-01T09:00:00", "2026-12-20T09:00:00", 1200, true));
        String earned = allText(openDetail("body").findViewById(R.id.page_content));
        assertTrue(earned, earned.contains("拿到「全能鍛鍊者」"));
        assertTrue(earned, earned.contains("已獲得"));

        // 用補登完成：說明為什麼沒有徽章 / Finished with backfills: explains why there is no badge
        detail = Response.success(detail("2026-12-01T09:00:00", "2026-12-20T09:00:00", 1200, false));
        String notEarned = allText(openDetail("body").findViewById(R.id.page_content));
        assertTrue(notEarned, notEarned.contains("只認已驗證的打卡，補登的部分"));
        assertFalse(notEarned, notEarned.contains("已獲得"));
    }

    @Test
    public void anUnlistedPackShowsAMessage() {
        detail = Response.error(404, ResponseBody.create(MediaType.parse("application/json"),
                "{\"code\":\"PACK_NOT_FOUND\",\"message\":\"找不到這個主題包\",\"details\":{}}"));
        assertTrue(allText(openDetail("body").findViewById(R.id.page_content)).contains("已經下架"));
    }

    /** 沒註冊的畫面在手機上一點就閃退，但其他測試抓不到 / An unregistered screen crashes on a phone, which other tests miss */
    @Test
    public void screensAreRegisteredInTheManifest() throws Exception {
        android.content.Context c = ApplicationProvider.getApplicationContext();
        for (Class<?> screen : new Class<?>[]{PacksActivity.class, PackDetailActivity.class}) {
            android.content.pm.ActivityInfo info =
                    c.getPackageManager().getActivityInfo(new android.content.ComponentName(c, screen), 0);
            assertFalse(info.exported);
        }
    }

    /** 每個圖示代碼都有圖；沒看過的代碼用星星 / Known icon keys resolve; unknown ones become a star */
    @Test
    public void icons() {
        Activity a = openDetail("body");
        assertEquals(R.drawable.ic_target, PackUi.icon(a, "target"));
        assertEquals(R.drawable.ic_pack_briefcase, PackUi.icon(a, "briefcase"));
        assertEquals(R.drawable.ic_star, PackUi.icon(a, "nope"));
        assertEquals(R.drawable.ic_star, PackUi.icon(a, null));
    }

    // ===== 小工具 / Helpers =====

    // FakeCall 沒有實作 isCanceled，而 Api.call 連線失敗時會問 / FakeCall lacks isCanceled, which Api.call asks on failure
    @SuppressWarnings("unchecked")
    private static <T> Call<T> answer(Response<T> response) {
        Call<T> call = FakeCall.of(response);
        return (Call<T>) Proxy.newProxyInstance(Call.class.getClassLoader(), new Class<?>[]{Call.class}, (proxy, m, args) -> {
            if ("enqueue".equals(m.getName()) && response == null) {
                ((Callback<T>) args[0]).onFailure((Call<T>) proxy, new IOException("offline"));
                return null;
            }
            return "isCanceled".equals(m.getName()) ? (Object) false : m.invoke(call, args);
        });
    }

    private static Activity openList() {
        return Robolectric.buildActivity(PacksActivity.class).setup().get();
    }

    private static Activity openDetail(String code) {
        return Robolectric.buildActivity(PackDetailActivity.class,
                new Intent(ApplicationProvider.getApplicationContext(), PackDetailActivity.class)
                        .putExtra(PackDetailActivity.EXTRA_CODE, code)).setup().get();
    }

    private static View demoTag(Activity a) {
        View tag = a.findViewById(R.id.page_root).findViewWithTag(PackUi.TAG_DEMO);
        assertNotNull(tag);
        return tag;
    }

    private static PackModels.Summary summary(String code, String name, String startedAt, String completedAt, String next) {
        PackModels.Summary s = new PackModels.Summary();
        s.code = code;
        s.name = name;
        s.audience = "給測試的人";
        s.icon = "target";
        s.startedAt = startedAt;
        s.completedAt = completedAt;
        s.doneTasks = completedAt != null ? 3 : 0;
        s.totalTasks = 3;
        s.nextStep = next;
        return s;
    }

    // 和後端回傳的 JSON 一樣的格式 / Same shape as the backend's JSON
    private static PackModels.Detail detail(String startedAt, String completedAt, int climb, boolean earned) {
        String json = "{\"code\":\"body\",\"name\":\"體態鍛鍊\",\"audience\":\"給有在動、想變強的人\",\"story\":\"故事\","
                + "\"icon\":\"target\",\"startedAt\":" + quote(startedAt) + ",\"completedAt\":" + quote(completedAt)
                + ",\"doneTasks\":" + (climb >= 1200 ? 1 : 0) + ",\"totalTasks\":1,\"tasks\":[{\"id\":2,\"title\":\"登山累積爬升\","
                + "\"hint\":\"提示\",\"current\":" + climb + ",\"target\":1200,\"unit\":\"m\",\"done\":" + (climb >= 1200) + "}],"
                + "\"badge\":{\"code\":\"PACK_BODY\",\"name\":\"全能鍛鍊者\",\"rarityLabel\":\"稀有\",\"icon\":\"target\",\"earned\":"
                + earned + "}}";
        return new Gson().fromJson(json, PackModels.Detail.class);
    }

    private static String quote(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private static String allText(View view) {
        if (view instanceof TextView) {
            return ((TextView) view).getText() + "\n";
        }
        StringBuilder sb = new StringBuilder();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                sb.append(allText(group.getChildAt(i)));
            }
        }
        return sb.toString();
    }
}

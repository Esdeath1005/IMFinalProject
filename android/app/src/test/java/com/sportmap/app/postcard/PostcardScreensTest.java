package com.sportmap.app.postcard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.tabs.TabLayout;
import com.sportmap.app.FakeBackend;
import com.sportmap.app.MainActivity;
import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.profile.NotificationsActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.io.OutputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executor;

/**
 * 明信片三個畫面：後端、相機和 GPS 都是假的。JSON 照後端 PostcardView 的格式。
 * The three postcard screens with a fake backend, camera and GPS. The JSON follows the backend's PostcardView.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PostcardScreensTest {

    private static final String SEND = "POST /api/postcards";
    private static final String ENVELOPE = "{\"id\":58,\"status\":\"IN_TRANSIT\",\"deliveryType\":\"SELF\",\"fromPlace\":\"合歡山主峰\","
            + "\"sentAt\":\"2026-12-28T09:20:00.123\",\"deliverAfter\":\"ONE_YEAR\",\"deliverAt\":\"2027-12-28T09:20:00.123\"}";
    private static final String NEXT_VISIT = ENVELOPE.replace("ONE_YEAR", "NEXT_VISIT").replace("\"2027-12-28T09:20:00.123\"", "null");

    private final PostcardWriteActivity.Position realPosition = PostcardWriteActivity.position;
    private final Executor realBackground = PostcardWriteActivity.background;
    private FakeBackend backend;

    @Before
    public void start() throws Exception {
        // FileProvider 會記住上一個測試的暫存路徑，每個測試的路徑都不同 / FileProvider remembers the previous test's cache path
        java.lang.reflect.Field cache = androidx.core.content.FileProvider.class.getDeclaredField("sCache");
        cache.setAccessible(true);
        ((java.util.Map<?, ?>) cache.get(null)).clear();
        backend = FakeBackend.start(1);
        PostcardWriteActivity.background = Runnable::run;
        at(24.1403, 121.2702);
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
                .grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        backend.on("GET /api/friends", "[{\"memberId\":2,\"name\":\"阿哲\",\"avatarColor\":\"#8E5BB5\",\"username\":\"zhe_run\",\"hasAccount\":true},"
                + "{\"memberId\":3,\"name\":\"小美\",\"avatarColor\":\"#2F6DA8\",\"username\":\"mei_sea\",\"hasAccount\":true},"
                + "{\"memberId\":9,\"name\":\"沒帳號\",\"avatarColor\":\"#2F6DA8\",\"username\":null,\"hasAccount\":false}]");
    }

    @After
    public void stop() {
        PostcardWriteActivity.position = realPosition;
        PostcardWriteActivity.background = realBackground;
        FakeBackend.stop();
    }

    // ===== 寫明信片 / Writing =====

    @Test
    public void sendsToAFriend() throws Exception {
        PostcardWriteActivity a = openWrite().get();
        assertTrue(text(a, R.id.text_postcard_time_left).startsWith("還可以寄 1 小時 "));
        assertFalse(next(a).isEnabled());
        takePhoto(a);
        assertEquals("確認是在現場拍的，可以用這張照片。", text(a, R.id.text_postcard_note));
        next(a).performClick();

        assertFalse(next(a).isEnabled());   // 還沒寫字 / No words yet
        ((EditText) a.findViewById(R.id.input_postcard_message)).setText("雲海在腳下 ");
        ((MaterialSwitch) a.findViewById(R.id.switch_postcard_hand)).setChecked(false);
        next(a).performClick();
        idle();

        ViewGroup friends = a.findViewById(R.id.list_postcard_friends);
        assertEquals(3, friends.getChildCount());   // 2 位好友＋分隔線，沒帳號的不列 / 2 friends + divider; no account, not listed
        assertEquals("先選一位好友", next(a).getText().toString());
        friends.getChildAt(2).performClick();
        backend.on(SEND, delivered(57, "FRIEND", "trail", "測試", "mei_sea", "小美", false));
        next(a).performClick();
        idle();

        assertTrue(allText(a).contains("已經寄給小美"));
        assertTrue(allText(a).contains("合歡山主峰・3417m・2026.12.28・晴 3°C"));
        String body = backend.lastBody;
        for (String part : new String[]{"name=\"data\"", "Content-Type: application/json", "\"checkInId\":128", "\"deliveryType\":\"FRIEND\"",
                "\"recipientUsername\":\"mei_sea\"", "\"message\":\"雲海在腳下\"", "\"handwriting\":false", "\"photoLatitude\":24.1403",
                "name=\"photo\"; filename=\"photo.jpg\"", "Content-Type: image/jpeg"}) {
            assertTrue(part + "\n" + body, body.contains(part));
        }
        assertFalse(body.contains("deliverAfter"));
        assertTrue(body, body.matches("(?s).*\"photoTakenAt\":\"\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\".*"));
        next(a).performClick();
        assertEquals(PostcardInboxActivity.class.getName(), nextScreen(a));
        assertTrue(a.isFinishing());
    }

    @Test
    public void sendsToTheFutureSelf() throws Exception {
        PostcardWriteActivity a = writeWords("一年後的我還在爬山嗎");
        click(a, "寄給未來的自己");
        ((ViewGroup) a.findViewById(R.id.grid_postcard_times)).getChildAt(3).performClick();
        assertTrue(allText(a).contains("當天再打卡不算"));
        backend.on(SEND, NEXT_VISIT);
        next(a).performClick();
        idle();
        assertTrue(allText(a).contains("下次回到合歡山主峰時送達"));
        assertTrue(backend.lastBody.contains("\"deliverAfter\":\"NEXT_VISIT\""));
        assertFalse(backend.lastBody.contains("recipientUsername"));
        // 再寄一張：照片和文字都還在 / Send another: the photo and words are kept
        a.findViewById(R.id.btn_postcard_back).performClick();
        assertEquals("蓋章寄出", next(a).getText().toString());
    }

    @Test
    public void failureKeepsTheDraft() throws Exception {
        PostcardWriteActivity a = writeWords("快凍僵了");
        ((ViewGroup) a.findViewById(R.id.list_postcard_friends)).getChildAt(0).performClick();
        backend.on(SEND, "offline");
        next(a).performClick();
        idle();
        assertTrue(text(a, R.id.text_postcard_note).contains("不會寄兩張"));
        String first = backend.lastBody.substring(backend.lastBody.indexOf('{'), backend.lastBody.indexOf('}'));

        // 直接重送，內容要一模一樣後端才認得 / A resend must be identical for the backend to recognize it
        backend.fail(SEND, 422, "{\"code\":\"SEND_WINDOW_CLOSED\",\"message\":\"打卡後 2 小時內才能寄，這次已經超過了\",\"details\":{}}");
        next(a).performClick();
        idle();
        assertTrue(backend.lastBody.contains(first));
        assertEquals("打卡後 2 小時內才能寄，這次已經超過了", text(a, R.id.text_postcard_note));
        assertEquals("蓋章寄出", next(a).getText().toString());

        // 已經不是好友：要重新選人 / No longer friends: choose again
        backend.fail(SEND, 403, "{\"code\":\"NOT_FRIENDS\",\"message\":\"只能寄給互相加好友的人\",\"details\":{}}");
        next(a).performClick();
        idle();
        assertEquals("先選一位好友", next(a).getText().toString());

        // 照片不合格：回到拍照，字還在 / Photo refused: back to the camera, words kept
        ((ViewGroup) a.findViewById(R.id.list_postcard_friends)).getChildAt(0).performClick();
        backend.fail(SEND, 422, "{\"code\":\"PHOTO_NOT_ON_SITE\",\"message\":\"照片要在現場拍，請重拍一張\",\"details\":{}}");
        next(a).performClick();
        idle();
        assertEquals("照片要在現場拍，請重拍一張", text(a, R.id.text_postcard_note));
        takePhoto(a);
        next(a).performClick();
        assertEquals("快凍僵了", text(a, R.id.input_postcard_message));
    }

    @Test
    public void photoMustBeTakenOnSite() throws Exception {
        at(24.15, 121.27);
        PostcardWriteActivity a = openWrite().get();
        takePhoto(a);
        assertTrue(text(a, R.id.text_postcard_note).contains("200 公尺內"));
        assertFalse(next(a).isEnabled());

        PostcardWriteActivity.position = (c, callback) -> callback.accept(null);
        a.findViewById(R.id.btn_postcard_back).performClick();
        answerCamera(a, true);
        assertEquals("重新定位", next(a).getText().toString());
        at(24.1403, 121.2702);
        next(a).performClick();
        assertEquals("下一步", next(a).getText().toString());
        assertTrue(next(a).isEnabled());

        // 重拍時按取消，原本那張還在 / Cancelling a retake keeps the photo
        a.findViewById(R.id.btn_postcard_back).performClick();
        answerCamera(a, false);
        assertTrue(next(a).isEnabled());
    }

    @Test
    public void draftSurvivesRotation() throws Exception {
        ActivityController<PostcardWriteActivity> c = openWrite();
        takePhoto(c.get());
        next(c.get()).performClick();
        ((EditText) c.get().findViewById(R.id.input_postcard_message)).setText("轉螢幕");
        next(c.get()).performClick();
        idle();
        ((ViewGroup) c.get().findViewById(R.id.list_postcard_friends)).getChildAt(0).performClick();
        PostcardWriteActivity a = c.recreate().get();
        idle();
        assertEquals("蓋章寄出", next(a).getText().toString());
        a.findViewById(R.id.btn_postcard_back).performClick();
        assertEquals("轉螢幕", text(a, R.id.input_postcard_message));
        a.findViewById(R.id.btn_postcard_back).performClick();
        assertTrue(next(a).isEnabled());
    }

    @Test
    public void tooManyLineBreaksBecomeSpaces() throws Exception {
        PostcardWriteActivity a = openWrite().get();
        takePhoto(a);
        next(a).performClick();
        EditText input = a.findViewById(R.id.input_postcard_message);
        input.setText("\n\n\n\n\n\n\n\n\n\nx");
        assertEquals("\n\n\n\n\n\n\n\n  x", input.getText().toString());
    }

    @Test
    public void writingNeedsACheckIn() {
        PostcardWriteActivity a = open(PostcardWriteActivity.class, new Intent()).get();
        assertTrue(allText(a).contains("要先登入，並在現場完成 GPS 打卡"));
    }

    // ===== 收件匣 / Inbox =====

    @Test
    public void inboxShowsEnvelopesAndUnread() {
        backend.on("GET /api/postcards/inbox", "[" + ENVELOPE + "," + delivered(57, "FRIEND", "bear_hike", "大熊", "trail", "測試", true) + "]")
                .on("GET /api/postcards/sent", "[" + ENVELOPE + "," + delivered(60, "FRIEND", "trail", "測試", "mei_sea", "小美", false) + "]")
                .on("GET /api/checkins", "[]");
        PostcardInboxActivity a = open(PostcardInboxActivity.class, new Intent()).get();
        String all = allText(a);
        assertTrue(all, all.contains("運送中 1") && all.contains("預計 2027.12.28 送達") && all.contains("已送達 1") && all.contains("未讀"));
        assertTrue(all.contains("想寄明信片？") && all.contains("看地圖找地點"));
        assertFalse(isDemo(a));

        ((ViewGroup) a.findViewById(R.id.list_postcard_inbox)).getChildAt(0).performClick();
        assertEquals(PostcardDetailActivity.class.getName(), nextScreen(a));

        backend.on("POST /api/demo/postcards/fast-forward?days=366", "{\"days\":366,\"delivered\":1}")
                .on("GET /api/postcards/inbox", "[" + delivered(58, "SELF", "trail", "測試", "trail", "測試", false) + "]");
        a.findViewById(R.id.btn_postcard_fast_forward).performClick();
        idle();
        assertEquals("1 張明信片送達了", ShadowToast.getTextOfLatestToast());
        assertTrue(allText(a).contains("一年前的自己") && allText(a).contains("2027.12.28 送達"));

        ((TabLayout) a.findViewById(R.id.postcard_tabs)).getTabAt(1).select();
        idle();
        assertTrue(allText(a).contains("給未來的自己") && allText(a).contains("給小美") && allText(a).contains("運送中"));
    }

    @Test
    public void nextVisitCannotBeFastForwarded() {
        backend.on("GET /api/postcards/inbox", "[" + NEXT_VISIT + "]");
        PostcardInboxActivity a = open(PostcardInboxActivity.class, new Intent()).get();
        assertTrue(allText(a).contains("下次回到合歡山主峰時送達"));
        assertNull(a.findViewById(R.id.btn_postcard_fast_forward));
        assertTrue(allText(a).contains("還沒有收到明信片。"));
    }

    @Test
    public void inboxFallsBackToDemoOnlyBeforeRealDataWasShown() {
        backend.on("GET /api/postcards/inbox", "offline");
        ActivityController<PostcardInboxActivity> c = open(PostcardInboxActivity.class, new Intent());
        assertTrue(isDemo(c.get()));
        assertTrue(allText(c.get()).contains("先顯示示範資料"));
        c.get().findViewById(R.id.btn_postcard_fast_forward).performClick();
        assertTrue(allText(c.get()).contains("一年前的自己"));

        backend.on("GET /api/postcards/inbox", "[]");
        comeBack(c);
        assertFalse(isDemo(c.get()));
        backend.on("GET /api/postcards/inbox", "offline");
        comeBack(c);
        assertFalse(isDemo(c.get()));
        assertTrue(allText(c.get()).contains("還沒有收到明信片。"));
    }

    @Test
    public void signedOutShowsDemo() {
        Session.clear();
        PostcardInboxActivity a = open(PostcardInboxActivity.class, new Intent()).get();
        assertTrue(isDemo(a));
        ((TabLayout) a.findViewById(R.id.postcard_tabs)).getTabAt(1).select();
        assertEquals(5, ((ViewGroup) a.findViewById(R.id.list_postcard_sent)).getChildCount());
        for (long id = -5; id < 0; id++) {
            PostcardDetailActivity d = open(PostcardDetailActivity.class, PostcardDetailActivity.intent(a, id, id < -3)).get();
            assertTrue(isDemo(d));
            d.findViewById(R.id.btn_postcard_flip).performClick();
            draw(d);
        }
    }

    @Test
    public void inboxCanWriteAfterLeavingTheCheckInScreen() {
        backend.on("GET /api/postcards/inbox", "[]").on("GET /api/places/1", PLACE).on("GET /api/checkins", "["
                + checkIn(130, "PHOTO", 5) + "," + checkIn(128, "GPS", 30) + "," + checkIn(120, "GPS", 90) + "," + checkIn(100, "GPS", 180) + "]");
        PostcardInboxActivity a = open(PostcardInboxActivity.class, new Intent()).get();
        assertTrue(allText(a), allText(a).contains("剛才在合歡山主峰打卡，還可以寄 1 小時 2"));
        a.findViewById(R.id.btn_postcard_write).performClick();
        Intent write = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(128, write.getLongExtra("check_in_id", 0));
    }

    // ===== 正反面 / Both sides =====

    @Test
    public void openFlipAndReply() {
        backend.on("GET /api/postcards/57", delivered(57, "FRIEND", "bear_hike", "大熊", "trail", "測試", true)).on("GET /api/checkins", "[]");
        PostcardDetailActivity a = open(PostcardDetailActivity.class, PostcardDetailActivity.intent(
                ApplicationProvider.getApplicationContext(), 57, false)).get();
        assertEquals("你收到一張來自 3417 公尺的明信片", text(a, R.id.text_postcard_lead));
        PostcardCardView card = a.findViewById(R.id.postcard_card);
        assertFalse(card.isBack());
        a.findViewById(R.id.btn_postcard_flip).performClick();
        ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(card.isBack());
        assertTrue(card.getContentDescription().toString().contains("下次換你來"));
        draw(a);

        // 不在現場：不能回 / Not on site: cannot reply
        a.findViewById(R.id.btn_postcard_reply).performClick();
        idle();
        assertTrue(allText(a).contains("到現場才能回信"));
    }

    @Test
    public void replyGoesToTheSender() throws Exception {
        backend.on("GET /api/postcards/57", delivered(57, "FRIEND", "bear_hike", "大熊", "trail", "測試", true))
                .on("GET /api/places/1", PLACE).on("GET /api/checkins", "[" + checkIn(128, "GPS", 10) + "]");
        PostcardDetailActivity d = open(PostcardDetailActivity.class, PostcardDetailActivity.intent(
                ApplicationProvider.getApplicationContext(), 57, false)).get();
        d.findViewById(R.id.btn_postcard_reply).performClick();
        idle();
        PostcardWriteActivity a = open(PostcardWriteActivity.class, Shadows.shadowOf(d).getNextStartedActivity()).get();
        takePhoto(a);
        next(a).performClick();
        ((EditText) a.findViewById(R.id.input_postcard_message)).setText("收到了");
        next(a).performClick();
        assertTrue(allText(a).contains("回信給大熊"));
        backend.on(SEND, delivered(61, "FRIEND", "trail", "測試", "bear_hike", "大熊", false));
        next(a).performClick();
        idle();
        assertTrue(backend.lastBody.contains("\"replyToId\":57") && backend.lastBody.contains("\"recipientUsername\":\"bear_hike\""));
        assertTrue(allText(a).contains("已經寄給大熊"));
        assertNull(a.findViewById(R.id.btn_postcard_back));
    }

    @Test
    public void unreadablePostcardIsNeverReplacedByADemo() {
        backend.fail("GET /api/postcards/99", 404, "{\"code\":\"POSTCARD_NOT_FOUND\",\"message\":\"找不到這張明信片\",\"details\":{}}");
        PostcardDetailActivity a = open(PostcardDetailActivity.class, PostcardDetailActivity.intent(
                ApplicationProvider.getApplicationContext(), 99, false)).get();
        assertTrue(allText(a).contains("找不到這張明信片"));
        assertFalse(isDemo(a));
        assertNull(a.findViewById(R.id.postcard_card));
    }

    // ===== 入口 / Entry points =====

    @Test
    public void profileAndNotificationsLeadHere() {
        backend.on("GET /api/postcards/inbox", "[" + ENVELOPE + "," + delivered(57, "FRIEND", "bear_hike", "大熊", "trail", "測試", true) + "]")
                .on("GET /api/notifications?unread=true&page=0&size=1", "{}");
        MainActivity main = open(MainActivity.class, new Intent()).get();
        ((com.google.android.material.bottomnavigation.BottomNavigationView) main.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_profile);
        idle();
        assertTrue(allText(main).contains("1 封未讀・1 封運送中"));

        backend.on(notificationsRequest(), "{\"unreadCount\":1,\"items\":[{\"id\":5,\"type\":\"FRIEND_ACTIVITY\",\"title\":\"你收到一張明信片\","
                + "\"body\":\"\",\"link\":\"sportmap://postcards/57\",\"read\":true,\"createdAt\":\"2026-12-28T01:20:00Z\"}]}");
        NotificationsActivity n = open(NotificationsActivity.class, new Intent()).get();
        click(n, "你收到一張明信片");
        Intent detail = Shadows.shadowOf(n).getNextStartedActivity();
        assertNotNull(detail);
        assertEquals(57, detail.getLongExtra("postcard_id", 0));
    }

    // 通知清單實際呼叫的網址 / The URL the notification list really calls
    private String notificationsRequest() {
        int before = backend.requests.size();
        open(NotificationsActivity.class, new Intent());
        for (String r : backend.requests.subList(before, backend.requests.size())) {
            if (r.startsWith("GET /api/notifications")) {
                return r;
            }
        }
        throw new AssertionError("no notification request");
    }

    // ===== 時間文字 / Times =====

    @Test
    public void timeLeftWording() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 28, 10, 0);
        assertEquals("還可以寄 1 小時 52 分", label("2026-12-28T09:52:00.5", now));
        assertEquals("還可以寄 5 分", label("2026-12-28T08:05:00", now));
        assertEquals("還可以寄不到 1 分鐘", label("2026-12-28T08:00:30", now));
        assertEquals("已超過寄送時間", label("2026-12-28T08:00:00", now));
        assertEquals("打卡後 2 小時內可以寄", label(null, now));
    }

    private static String label(String checkedInAt, LocalDateTime now) {
        Duration left = PostcardTexts.timeLeft(checkedInAt, now);
        return PostcardTexts.timeLeftLabel(left);
    }

    // ===== 小工具 / Helpers =====

    private static final String PLACE = "{\"id\":1,\"name\":\"合歡山主峰\",\"county\":\"南投縣\",\"sportType\":\"HIKE\","
            + "\"latitude\":24.1403,\"longitude\":121.2702,\"elevationM\":3417}";

    private static String checkIn(long id, String method, int minutesAgo) {
        return "{\"id\":" + id + ",\"placeId\":1,\"placeName\":\"合歡山主峰\",\"method\":\"" + method + "\",\"verified\":true,\"checkedInAt\":\""
                + PostcardTexts.now().minusMinutes(minutesAgo) + "\"}";
    }

    private static String delivered(long id, String type, String from, String fromName, String to, String toName, boolean canReply) {
        String deliveredAt = "SELF".equals(type) ? "2027-12-28T09:20:00" : "2026-12-28T09:20:00";
        return "{\"id\":" + id + ",\"status\":\"DELIVERED\",\"deliveryType\":\"" + type + "\",\"sender\":{\"username\":\"" + from
                + "\",\"displayName\":\"" + fromName + "\",\"avatarUrl\":null},\"recipient\":{\"username\":\"" + to + "\",\"displayName\":\"" + toName
                + "\",\"avatarUrl\":null},\"message\":\"雲海在腳下，下次換你來。\",\"handwriting\":true,\"photoUrl\":\"/api/postcards/" + id
                + "/photo\",\"postmark\":{\"place\":\"合歡山主峰\",\"elevationM\":3417,\"date\":\"2026-12-28\",\"weather\":\"晴\",\"temperature\":3,"
                + "\"design\":\"SNOW\"},\"stamp\":{\"placeId\":1,\"sport\":\"HIKE\",\"rarity\":\"EPIC\",\"rarityLabel\":\"史詩\"},"
                + "\"sentAt\":\"2026-12-28T09:20:00\",\"deliveredAt\":\"" + deliveredAt + "\",\"openedAt\":null,\"replyToId\":null,\"canReply\":" + canReply + "}";
    }

    private static void at(double lat, double lng) {
        PostcardWriteActivity.position = (c, callback) -> {
            Location l = new Location("test");
            l.setLatitude(lat);
            l.setLongitude(lng);
            callback.accept(l);
        };
    }

    private static ActivityController<PostcardWriteActivity> openWrite() {
        com.sportmap.app.common.model.Place place = DemoData.place(1);
        place.latitude = 24.1403;
        place.longitude = 121.2702;
        return open(PostcardWriteActivity.class, PostcardWriteActivity.intent(ApplicationProvider.getApplicationContext(), 128,
                PostcardTexts.now().minusMinutes(8).toString(), place));
    }

    // 拍好照、寫好字，停在選寄法 / Photo taken and words written; stops at choosing the recipient
    private static PostcardWriteActivity writeWords(String message) throws Exception {
        PostcardWriteActivity a = openWrite().get();
        takePhoto(a);
        next(a).performClick();
        ((EditText) a.findViewById(R.id.input_postcard_message)).setText(message);
        next(a).performClick();
        idle();
        return a;
    }

    private static void takePhoto(Activity a) throws Exception {
        a.findViewById(R.id.btn_postcard_shoot).performClick();
        answerCamera(a, true);
    }

    private static void answerCamera(Activity a, boolean taken) throws Exception {
        ShadowActivity.IntentForResult asked = Shadows.shadowOf(a).getNextStartedActivityForResult();
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, asked.intent.getAction());
        if (taken) {
            Uri uri = asked.intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                android.graphics.Bitmap.createBitmap(40, 30, android.graphics.Bitmap.Config.ARGB_8888)
                        .compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out);
            }
        }
        Shadows.shadowOf(a).receiveResult(asked.intent, taken ? Activity.RESULT_OK : Activity.RESULT_CANCELED, null);
        idle();
    }

    private static <T extends Activity> ActivityController<T> open(Class<T> type, Intent extras) {
        ActivityController<T> c = Robolectric.buildActivity(type, new Intent(ApplicationProvider.getApplicationContext(), type)
                .putExtras(extras.getExtras() == null ? new Bundle() : extras.getExtras())).setup();
        idle();
        return c;
    }

    private static void comeBack(ActivityController<?> c) {
        c.pause().stop().restart().start().resume();
        idle();
    }

    private static void idle() {
        ShadowLooper.idleMainLooper();
    }

    private static com.google.android.material.button.MaterialButton next(Activity a) {
        return a.findViewById(R.id.btn_postcard_next);
    }

    private static String nextScreen(Activity a) {
        return Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName();
    }

    private static String text(Activity a, int id) {
        return ((TextView) a.findViewById(id)).getText().toString();
    }

    private static boolean isDemo(Activity a) {
        ViewGroup header = (ViewGroup) a.findViewById(R.id.text_page_title).getParent();
        View last = header.getChildAt(header.getChildCount() - 1);
        return last instanceof TextView && "示範資料".contentEquals(((TextView) last).getText()) && last.getVisibility() == View.VISIBLE;
    }

    private static String allText(Activity a) {
        StringBuilder s = new StringBuilder();
        collect(a.findViewById(android.R.id.content), s);
        return s.toString();
    }

    private static void collect(View v, StringBuilder out) {
        if (v.getVisibility() != View.VISIBLE) {
            return;
        }
        if (v instanceof TextView) {
            out.append(((TextView) v).getText()).append('\n');
        } else if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                collect(((ViewGroup) v).getChildAt(i), out);
            }
        }
    }

    // 點含有這段文字、可以點的那一列 / Taps the clickable row containing the text
    private static void click(Activity a, String text) {
        View v = find(a.findViewById(android.R.id.content), text);
        assertNotNull(text, v);
        while (!v.hasOnClickListeners()) {
            v = (View) v.getParent();
        }
        v.performClick();
        idle();
    }

    private static View find(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(text)) {
            return v;
        }
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                View hit = find(((ViewGroup) v).getChildAt(i), text);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    // 實際畫一次，抓繪圖程式的錯誤 / Draws once to catch errors in the drawing code
    private static void draw(Activity a) {
        View root = a.findViewById(android.R.id.content);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2200);
        root.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(1080, 2200, android.graphics.Bitmap.Config.ARGB_8888)));
    }
}

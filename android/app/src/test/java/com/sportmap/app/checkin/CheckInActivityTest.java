package com.sportmap.app.checkin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Application;
import android.location.Location;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.exifinterface.media.ExifInterface;
import androidx.test.core.app.ApplicationProvider;

import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.PlaceApi;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 打卡畫面測試：後端和 GPS 都用假的，不用開模擬器。
 * Check-in screen tests with a fake backend and fake GPS; no emulator needed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class CheckInActivityTest {

    private final PositionSource realPosition = CheckInActivity.positionSource;
    private final PlaceApi realPlaces = CheckInActivity.placeApi;
    private final CheckInApi realCheckIns = CheckInActivity.checkInApi;

    private CheckInApi.Request sent;    // App 送出的資料 / What the app sent
    private int sendCount;
    private CheckInActivity activity;

    @Before
    public void setUp() {
        grant(true);
        CheckInActivity.placeApi = places(Response.success(DemoData.places()));
        position(24.1403, 121.2702, 8);
        CheckInApi.Result ok = new CheckInApi.Result();
        ok.verified = true;
        ok.visitNumber = 7;
        backend(Response.success(ok));
    }

    @After
    public void tearDown() {
        CheckInActivity.positionSource = realPosition;
        CheckInActivity.placeApi = realPlaces;
        CheckInActivity.checkInApi = realCheckIns;
    }

    @Test
    public void gpsNearPlaceCanCheckIn() {
        open(0);
        assertEquals("完成打卡", next().getText().toString());
        next().performClick();
        assertEquals(1, sent.placeId);
        assertEquals("GPS", sent.method);
        assertEquals(24.1403, sent.latitude, 0.00001);
        assertEquals(8, sent.accuracyM, 0.01);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.step_done).getVisibility());
        assertTrue(text(R.id.text_done_place).contains("第 7 次造訪"));
    }

    // 寄明信片只給通過驗證的 GPS 打卡，並帶上打卡 id / Postcards are for verified GPS check-ins and get the check-in id
    @Test
    public void onlyGpsOffersAPostcard() {
        CheckInApi.Result ok = new CheckInApi.Result();
        ok.id = 128;
        ok.verified = true;
        ok.visitNumber = 1;
        ok.checkedInAt = "2026-12-28T09:12:00";
        backend(Response.success(ok));
        open(0);
        next().performClick();
        View postcard = activity.findViewById(R.id.btn_send_postcard);
        assertEquals(View.VISIBLE, postcard.getVisibility());
        postcard.performClick();
        android.content.Intent write = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals("com.sportmap.app.postcard.PostcardWriteActivity", write.getComponent().getClassName());
        assertEquals(128, write.getLongExtra("check_in_id", 0));

        ok.verified = false;
        open(2);    // 手動補登 / manual
        next().performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.step_done).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.btn_send_postcard).getVisibility());
    }

    @Test
    public void gpsTooFarIsBlockedThenRetryWorks() {
        position(24.15, 121.27, 8);
        open(0);
        assertEquals("重新檢查", next().getText().toString());
        assertTrue(text(R.id.text_verify_note).contains("太遠"));
        // 走近後重新檢查 / Walk closer and check again
        position(24.1403, 121.2702, 8);
        next().performClick();
        assertEquals("完成打卡", next().getText().toString());
        assertEquals(0, sendCount);
    }

    @Test
    public void gpsPoorAccuracyAndMissingPositionAreBlocked() {
        position(24.1403, 121.2702, 150);
        open(0);
        assertTrue(text(R.id.text_verify_note).contains("精準度"));
        CheckInActivity.positionSource = (c, cb) -> cb.onPosition(null);
        next().performClick();
        assertTrue(text(R.id.text_verify_note).contains("拿不到目前位置"));
        assertEquals(0, sendCount);
    }

    @Test
    public void asksForLocationPermission() {
        grant(false);
        open(0);
        assertEquals("請允許定位權限。", text(R.id.text_verify_note));
        String[] asked = Shadows.shadowOf(activity).getLastRequestedPermission().requestedPermissions;
        assertEquals(Manifest.permission.ACCESS_FINE_LOCATION, asked[0]);
    }

    @Test
    public void backendRejectionShowsReason() {
        backend(Response.error(422, ResponseBody.create(
                MediaType.get("application/json"), "{\"reason\":\"移動速度異常\",\"distanceM\":null}")));
        open(0);
        next().performClick();
        assertEquals("移動速度異常", text(R.id.text_verify_note));
        assertEquals(View.GONE, activity.findViewById(R.id.step_done).getVisibility());
        assertEquals("重新檢查", next().getText().toString());
    }

    @Test
    public void backendDownNeverShowsSuccess() {
        backend(null);
        open(0);
        next().performClick();
        assertTrue(text(R.id.text_verify_note).contains("連不到後端"));
        assertEquals(View.GONE, activity.findViewById(R.id.step_done).getVisibility());
        assertTrue(next().isEnabled());

        CheckInActivity.placeApi = places(null);
        open(0);
        assertTrue(text(R.id.text_verify_note).contains("連不到後端"));
    }

    @Test
    public void manualSendsPastDateAndRefusesBadDates() {
        open(2);
        TextView date = activity.findViewById(R.id.edit_manual_date);
        date.setText("2026/02/30");
        next().performClick();
        date.setText("2999/01/01");
        next().performClick();
        assertEquals(0, sendCount);
        date.setText("2024/07/12");
        next().performClick();
        assertEquals("MANUAL", sent.method);
        assertEquals("2024-07-12T12:00:00", sent.takenAt);
        assertNull(sent.latitude);
    }

    @Test
    public void manualTodayLetsBackendFillTheTime() {
        open(2);
        assertEquals(LocalDate.now(ZoneId.of("Asia/Taipei")).format(DateTimeFormatter.ofPattern("yyyy/M/d")),
                text(R.id.edit_manual_date));
        next().performClick();
        assertEquals(1, sendCount);
        assertNull(sent.takenAt);
    }

    @Test
    public void photoExifIsReadAndSent() throws Exception {
        open(1);
        assertEquals("選擇照片", next().getText().toString());
        activity.showPhotoResult(photo(24.1405, 121.2703, "2026:01:18 06:42:00"));
        next().performClick();
        assertEquals("PHOTO", sent.method);
        assertEquals("2026-01-18T06:42:00", sent.takenAt);
        assertEquals(24.1405, sent.latitude, 0.0001);
    }

    @Test
    public void photoWithoutPositionOrTimeIsBlocked() throws Exception {
        open(1);
        activity.showPhotoResult(photo(0, 0, "2026:01:18 06:42:00"));
        assertTrue(text(R.id.text_verify_note).contains("沒有位置資訊"));
        activity.showPhotoResult(photo(25.0, 121.5, "2026:01:18 06:42:00"));
        assertTrue(text(R.id.text_verify_note).contains("不是在這個地點"));
        activity.showPhotoResult(photo(24.1405, 121.2703, null));
        assertTrue(text(R.id.text_verify_note).contains("沒有拍攝時間"));
        assertEquals("選擇照片", next().getText().toString());
        assertEquals(0, sendCount);
    }

    @Test
    public void backDropsLateGpsResult() {
        PositionSource.Callback[] waiting = new PositionSource.Callback[1];
        CheckInActivity.positionSource = (c, cb) -> waiting[0] = cb;
        open(0);
        assertFalse(next().isEnabled());
        activity.findViewById(R.id.btn_back).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.step_method).getVisibility());
        // 返回後才拿到位置，不能影響畫面 / A position arriving after going back must change nothing
        waiting[0].onPosition(location(24.1403, 121.2702, 8));
        assertEquals("下一步", next().getText().toString());
        assertFalse(activity.isFinishing());
    }

    // ===== 小工具 / Helpers =====

    private void open(int methodIndex) {
        activity = Robolectric.buildActivity(CheckInActivity.class).setup().get();
        ((LinearLayout) activity.findViewById(R.id.list_methods)).getChildAt(methodIndex).performClick();
        next().performClick();
        ShadowLooper.idleMainLooper();
    }

    private TextView next() {
        return activity.findViewById(R.id.btn_next);
    }

    private String text(int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }

    private static void grant(boolean granted) {
        Application app = ApplicationProvider.getApplicationContext();
        String[] p = {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
        if (granted) {
            Shadows.shadowOf(app).grantPermissions(p);
        } else {
            Shadows.shadowOf(app).denyPermissions(p);
        }
    }

    private static void position(double lat, double lng, float accuracy) {
        CheckInActivity.positionSource = (context, callback) -> callback.onPosition(location(lat, lng, accuracy));
    }

    private static Location location(double lat, double lng, float accuracy) {
        Location l = new Location("test");
        l.setLatitude(lat);
        l.setLongitude(lng);
        l.setAccuracy(accuracy);
        return l;
    }

    // 產生一張帶 EXIF 的 JPEG；座標 0,0 代表沒有位置 / Build a JPEG with EXIF; 0,0 means no position
    private static PhotoInfo photo(double lat, double lng, String time) throws IOException {
        File file = File.createTempFile("photo", ".jpg");
        // 最小的 JPEG 檔頭與檔尾，足夠放 EXIF / Minimal JPEG, enough to hold EXIF
        java.nio.file.Files.write(file.toPath(), new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xDA,
                0, 2, (byte) 0xFF, (byte) 0xD9});
        ExifInterface exif = new ExifInterface(file.getAbsolutePath());
        if (lat != 0 || lng != 0) {
            exif.setLatLong(lat, lng);
        }
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, time);
        exif.saveAttributes();
        try (InputStream in = new FileInputStream(file)) {
            return PhotoInfo.read(in);
        } finally {
            file.delete();
        }
    }

    // null 代表連不到後端 / null means the backend is unreachable
    private void backend(Response<CheckInApi.Result> response) {
        CheckInActivity.checkInApi = new CheckInApi() {
            @Override
            public Call<Result> create(Request request) {
                sent = request;
                sendCount++;
                return call(response);
            }

            @Override
            public Call<java.util.List<Entry>> list() {
                throw new UnsupportedOperationException();
            }
        };
    }

    // 假的 Retrofit 呼叫，立刻回覆 / A fake Retrofit call that answers at once
    @SuppressWarnings("unchecked")
    private static <T> Call<T> call(Response<T> response) {
        Call<T>[] self = new Call[1];
        self[0] = (Call<T>) Proxy.newProxyInstance(Call.class.getClassLoader(), new Class<?>[]{Call.class},
                (proxy, m, args) -> {
                    if ("enqueue".equals(m.getName())) {
                        Callback<T> callback = (Callback<T>) args[0];
                        if (response == null) {
                            callback.onFailure(self[0], new IOException("offline"));
                        } else {
                            callback.onResponse(self[0], response);
                        }
                    }
                    return null;
                });
        return self[0];
    }

    // 假的地點 API：列表回傳指定結果，單一地點用不到 / Fake place API: the list returns the given result; single place is unused
    private PlaceApi places(Response<List<Place>> response) {
        return new PlaceApi() {
            @Override
            public Call<List<Place>> listPlaces() {
                return call(response);
            }

            @Override
            public Call<Place> getPlace(long id) {
                return call(null);
            }
        };
    }
}

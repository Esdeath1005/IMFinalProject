package com.sportmap.app.profile;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import okhttp3.ResponseBody;

/**
 * 設定 → 資料與儲存（工作包 B）：
 * - 下載我的資料：個人資料、紀錄、設定打包成 zip 存到手機的「下載」資料夾（個資法、GDPR 的資料可攜權）
 * - 照片上傳品質：壓縮（免費）／原圖（Pro）
 * - 快取清除、離線地圖管理（離線地圖下載屬於地圖功能，目前為示範，數量上限依方案）
 *
 * Settings → data and storage (work package B): download my data as a zip into Downloads, photo upload quality
 * (original needs Pro), clearing the cache, and offline map management (demo; the count follows the plan).
 */
public class DataStorageActivity extends SimplePageActivity {

    private static final String[] COUNTIES = {"台北市", "新北市", "基隆市", "桃園市", "新竹縣", "新竹市", "苗栗縣", "台中市",
            "彰化縣", "南投縣", "雲林縣", "嘉義縣", "嘉義市", "台南市", "高雄市", "屏東縣", "宜蘭縣", "花蓮縣", "台東縣"};
    private static final String[] QUALITY = {"COMPRESSED", "ORIGINAL"};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView cacheValue;
    private SegmentGroup quality;
    private LinearLayout offlineCard;
    private int offlineLimit = 1;
    private boolean filling = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("資料與儲存");
        filling = true;

        addSection(content, "我的資料").setPadding(0, Ui.dp(this, 4), 0, 0);
        LinearLayout data = Rows.card(this);
        Pages.navRowTwoLine(data, R.drawable.ic_cloud, "下載我的資料", "個人資料、登入紀錄、設定、付款紀錄（zip）", v -> exportData());
        content.addView(data);
        content.addView(Pages.note(this, "依個人資料保護法與 GDPR，你可以隨時取得自己資料的複本。打卡、照片、日誌會在對應功能完成後一起加入。"));

        addSection(content, "照片");
        LinearLayout photos = Rows.card(this);
        quality = Pages.segmentRow(photos, "照片上傳品質", "原圖保留完整畫質，需要 Pro 方案", new String[]{"壓縮", "原圖（Pro）"}, 0,
                i -> saveQuality(i));
        content.addView(photos);

        addSection(content, "儲存空間");
        LinearLayout storage = Rows.card(this);
        cacheValue = Pages.navRow(storage, R.drawable.ic_sync, "清除快取", "計算中…", v -> clearCache());
        content.addView(storage);

        addSection(content, "離線地圖");
        offlineCard = Rows.card(this);
        offlineCard.setId(R.id.card_offline_maps);
        content.addView(offlineCard);

        filling = false;
        showCacheSize();
        renderOffline();
        if (Session.isSignedIn()) {
            Api.call(api.preferences(), this, p -> {
                filling = true;
                quality.select(Math.max(0, Arrays.asList(QUALITY).indexOf(p.photoQuality)));
                filling = false;
            }, e -> { });
            Api.call(api.subscription(), this, s -> {
                offlineLimit = s.entitlements == null ? 1 : s.entitlements.offlineMapCounties;
                renderOffline();
            }, e -> { });
        }
    }

    // ===== 下載我的資料 / Download my data =====
    private void exportData() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Toast.makeText(this, "準備資料中…", Toast.LENGTH_SHORT).show();
        Reauth.call(this, api::export, body -> {
            String name = "sportmap-" + Session.username() + "-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".zip";
            new Thread(() -> {
                String where = save(body, name);
                handler.post(() -> {
                    if (isFinishing()) {
                        return;
                    }
                    if (where == null) {
                        Toast.makeText(this, "存檔失敗，請再試一次", Toast.LENGTH_LONG).show();
                    } else {
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("已下載")
                                .setMessage("已存到 " + where + "\n檔名：" + name)
                                .setPositiveButton("好", null)
                                .show();
                    }
                });
            }).start();
        });
    }

    // 寫進「下載」資料夾（Android 10 以上用 MediaStore，不需要權限）/ Write into Downloads (MediaStore on Android 10+)
    private String save(ResponseBody body, String name) {
        try (InputStream in = body.byteStream()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, name);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    return null;
                }
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    copy(in, out);
                }
                return "手機的「下載」資料夾";
            }
            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) {
                return null;
            }
            File file = new File(dir, name);
            try (OutputStream out = new FileOutputStream(file)) {
                copy(in, out);
            }
            return file.getParent();
        } catch (Exception e) {
            return null;
        } finally {
            body.close();
        }
    }

    private static void copy(InputStream in, OutputStream out) throws java.io.IOException {
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
    }

    // ===== 照片品質 / Photo quality =====
    private void saveQuality(int i) {
        if (filling || !Pages.requireSignIn(this)) {
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        changes.put("photoQuality", QUALITY[i]);
        Api.call(api.updatePreferences(changes), this, p -> Pages.saved(this), e -> {
            filling = true;
            quality.select(0);
            filling = false;
            if (e.is("PLAN_REQUIRED")) {
                Pages.confirm(this, "原圖上傳是 Pro 功能", "升級 Pro 後，照片會以原圖保存，不會被壓縮。", "看看 Pro",
                        () -> startActivity(new Intent(this, SubscriptionActivity.class)));
            } else {
                Api.toast(this).run(e);
            }
        });
    }

    // ===== 快取 / Cache =====
    private void showCacheSize() {
        cacheValue.setText(formatSize(sizeOf(getCacheDir())));
    }

    private void clearCache() {
        Glide.get(this).clearMemory();
        new Thread(() -> {
            Glide.get(getApplicationContext()).clearDiskCache();
            deleteChildren(getCacheDir());
            handler.post(() -> {
                if (!isFinishing()) {
                    showCacheSize();
                    Toast.makeText(this, "快取已清除", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    private static long sizeOf(File f) {
        if (f == null || !f.exists()) {
            return 0;
        }
        if (f.isFile()) {
            return f.length();
        }
        long total = 0;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                total += sizeOf(c);
            }
        }
        return total;
    }

    private static void deleteChildren(File dir) {
        File[] children = dir == null ? null : dir.listFiles();
        if (children == null) {
            return;
        }
        for (File c : children) {
            if (c.isDirectory()) {
                deleteChildren(c);
            }
            //noinspection ResultOfMethodCallIgnored
            c.delete();
        }
    }

    static String formatSize(long bytes) {
        if (bytes < 1024 * 1024) {
            return Math.max(0, bytes / 1024) + " KB";
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }

    // ===== 離線地圖（示範）/ Offline maps (demo) =====
    private SharedPreferences offlinePrefs() {
        return getSharedPreferences("offline_maps", Context.MODE_PRIVATE);
    }

    private List<String> downloaded() {
        Set<String> set = offlinePrefs().getStringSet("counties", null);
        return set == null ? new ArrayList<>(List.of("新北市")) : new ArrayList<>(set);
    }

    private void renderOffline() {
        offlineCard.removeAllViews();
        List<String> list = downloaded();
        for (String county : list) {
            Pages.navRow(offlineCard, R.drawable.ic_nav_map, county, "約 18 MB · 刪除", v ->
                    Pages.confirm(this, "刪除 " + county + " 離線地圖", "刪除後，沒有網路時就看不到這個縣市的地點。", "刪除", () -> {
                        List<String> now = downloaded();
                        now.remove(county);
                        offlinePrefs().edit().putStringSet("counties", new LinkedHashSet<>(now)).apply();
                        renderOffline();
                    }));
        }
        Pages.actionRow(offlineCard, "＋ 下載其他縣市（" + list.size() + " / " + offlineLimit + "）", R.color.forest, v -> addCounty());
    }

    private void addCounty() {
        List<String> now = downloaded();
        if (now.size() >= offlineLimit) {
            Pages.confirm(this, "已達上限", "免費方案可以下載 1 個縣市的離線地圖，Pro 可以下載全台。", "看看 Pro",
                    () -> startActivity(new Intent(this, SubscriptionActivity.class)));
            return;
        }
        List<String> options = new ArrayList<>();
        for (String c : COUNTIES) {
            if (!now.contains(c)) {
                options.add(c);
            }
        }
        String[] items = options.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("下載離線地圖（示範）")
                .setItems(items, (d, which) -> {
                    now.add(items[which]);
                    offlinePrefs().edit().putStringSet("counties", new LinkedHashSet<>(now)).apply();
                    renderOffline();
                    Toast.makeText(this, items[which] + " 已下載", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}

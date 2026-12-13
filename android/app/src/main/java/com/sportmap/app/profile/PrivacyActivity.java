package com.sportmap.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.Privacy;

import java.util.HashMap;
import java.util.Map;

/**
 * 畫面 19 隱私與雲端同步（工作包 B），已接後端：
 * - 個人頁公開範圍（所有人／只有好友／只有我），以及足跡地圖、照片、活動數據、徽章分開設定
 *   （各項不會比個人頁更公開，畫面會提示實際範圍）
 * - 誰可以加我好友、誰會在排行榜看到我、能不能被搜尋、揪團時分享位置
 * - 隱私區域、封鎖名單、個人頁預覽的入口
 * - 雲端同步：自動備份、只在 Wi‑Fi 上傳照片（存在偏好設定）；同步狀態仍是示範
 * 每次修改都立刻存檔並跳「已更新」。
 *
 * Screen 19: privacy and cloud sync (work package B), wired to the backend. Every change saves at once.
 */
public class PrivacyActivity extends SimplePageActivity {

    private static final String[] VIS = {"PUBLIC", "FRIENDS", "PRIVATE"};
    private static final String[] SCOPES = {"所有人", "只有好友", "只有我"};
    private static final String[] SCOPE_DESC = {"任何人都能看到你的個人頁", "只有好友能看到你的個人頁", "個人頁不公開，只看得到名稱和頭像"};
    private static final String[][] SECTIONS = {
            {"footprintVisibility", "足跡地圖", "打卡過的地點"}, {"photosVisibility", "照片", "日誌與打卡照片"},
            {"statsVisibility", "活動數據", "距離、爬升、次數"}, {"badgesVisibility", "徽章", "成就與集章冊"}};
    private static final String[] FRIEND_POLICY = {"EVERYONE", "FRIENDS_OF_FRIENDS", "NOBODY"};
    private static final String[] LEADERBOARD = {"EVERYONE", "FRIENDS", "NOBODY"};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private final Handler handler = new Handler(Looper.getMainLooper());

    private SegmentGroup scope;
    private TextView scopeDesc;
    private final SegmentGroup[] sectionGroups = new SegmentGroup[SECTIONS.length];
    private TextView effectiveNote;
    private SegmentGroup friendGroup;
    private SegmentGroup leaderboardGroup;
    private MaterialSwitch searchable;
    private MaterialSwitch liveLocation;
    private MaterialSwitch autoBackup;
    private MaterialSwitch wifiOnly;
    private boolean filling = false;

    private TextView syncTitle;
    private TextView syncSub;
    private ImageView syncIcon;
    private boolean syncing = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("隱私與雲端同步");
        filling = true;

        // ===== 公開範圍 / Visibility =====
        addSection(content, "誰可以看到我").setPadding(0, Ui.dp(this, 4), 0, 0);
        LinearLayout scopeCard = Rows.card(this);
        scopeCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        scopeCard.addView(text("個人頁公開範圍", 15, false, R.color.text_primary));
        LinearLayout segment = new LinearLayout(this);
        segment.setId(R.id.segment_scope);
        scopeDesc = text("", 12, false, R.color.text_secondary);
        scope = new SegmentGroup(segment, SCOPES, 0, i -> {
            scopeDesc.setText(SCOPE_DESC[i]);
            save("profileVisibility", VIS[i]);
        });
        scopeDesc.setText(SCOPE_DESC[0]);
        scopeCard.addView(segment, matchWrap(8));
        scopeCard.addView(scopeDesc, matchWrap(8));
        content.addView(scopeCard);

        addSection(content, "各項內容分開設定");
        LinearLayout sections = Rows.card(this);
        for (int s = 0; s < SECTIONS.length; s++) {
            final String field = SECTIONS[s][0];
            sectionGroups[s] = Pages.segmentRow(sections, SECTIONS[s][1], SECTIONS[s][2], SCOPES, s == 2 || s == 3 ? 0 : 1,
                    i -> save(field, VIS[i]));
        }
        content.addView(sections);
        effectiveNote = Pages.note(this, "各項內容不會比個人頁更公開。");
        content.addView(effectiveNote);

        // ===== 社群 / Social =====
        addSection(content, "好友與排行榜");
        LinearLayout social = Rows.card(this);
        friendGroup = Pages.segmentRow(social, "誰可以加我好友", null, new String[]{"所有人", "朋友的朋友", "沒有人"}, 0,
                i -> save("friendRequestPolicy", FRIEND_POLICY[i]));
        leaderboardGroup = Pages.segmentRow(social, "誰會在排行榜看到我", "關閉後你仍看得到排行榜",
                new String[]{"所有人", "只有好友", "不顯示"}, 0, i -> save("leaderboardAudience", LEADERBOARD[i]));
        searchable = Rows.addSwitch(social, "可以用 @ID 或暱稱搜尋到我", "關閉後別人只能透過好友邀請找到你", true,
                on -> save("searchable", on));
        liveLocation = Rows.addSwitch(social, "揪團中分享即時位置", "只在揪團活動進行中，分享給同團成員", true,
                on -> save("shareLiveLocationInGroups", on));
        content.addView(social);

        LinearLayout more = Rows.card(this);
        Pages.navRow(more, R.drawable.ic_pin_outline, "隱私區域", "隱藏住家附近的位置",
                v -> startActivity(new Intent(this, PrivacyZonesActivity.class)));
        Pages.navRow(more, R.drawable.ic_close, "封鎖名單", "", v -> startActivity(new Intent(this, BlockedUsersActivity.class)));
        Pages.navRow(more, R.drawable.ic_add_friend, "個人頁預覽", "看看別人看到的樣子",
                v -> startActivity(new Intent(this, ProfilePreviewActivity.class)));
        content.addView(more);

        // ===== 雲端同步 / Cloud sync =====
        addSection(content, "雲端同步");
        LinearLayout sync = Rows.card(this);
        sync.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout status = new LinearLayout(this);
        status.setGravity(Gravity.CENTER_VERTICAL);
        syncIcon = new ImageView(this);
        syncIcon.setImageResource(R.drawable.ic_cloud);
        syncIcon.setBackgroundResource(R.drawable.bg_circle);
        int ip = Ui.dp(this, 9);
        syncIcon.setPadding(ip, ip, ip, ip);
        status.addView(syncIcon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.setPadding(Ui.dp(this, 12), 0, 0, 0);
        syncTitle = text("", 15, true, R.color.text_primary);
        syncTitle.setId(R.id.text_sync_title);
        syncTitle.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        syncSub = text("", 12, false, R.color.text_secondary);
        st.addView(syncTitle);
        st.addView(syncSub);
        status.addView(st, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton now = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        now.setId(R.id.btn_sync_now);
        now.setText("立即同步");
        now.setTextColor(Ui.color(this, R.color.forest));
        now.setStrokeColorResource(R.color.forest);
        now.setCornerRadius(Ui.dp(this, 19));
        now.setOnClickListener(v -> startSync());
        status.addView(now, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        sync.addView(status);
        TextView restore = text("換新手機時登入同一個帳號，就會自動還原所有足跡、照片與徽章。", 12, false, R.color.text_secondary);
        sync.addView(restore, matchWrap(10));
        content.addView(sync);

        LinearLayout options = Rows.card(this);
        autoBackup = Rows.addSwitch(options, "自動備份", "打卡與日誌儲存後自動上傳", true, on -> savePreference("autoBackup", on));
        wifiOnly = Rows.addSwitch(options, "只在 Wi‑Fi 上傳照片", "節省行動數據，山上訊號差時會先存在手機", true,
                on -> savePreference("wifiOnlyUpload", on));
        content.addView(options);

        LinearLayout actions = Rows.card(this);
        Pages.actionRow(actions, "下載我的資料", R.color.text_primary, v -> startActivity(new Intent(this, DataStorageActivity.class)));
        Pages.actionRow(actions, "停用或刪除帳號", R.color.status_backfill_text,
                v -> startActivity(new Intent(this, AccountManageActivity.class)));
        content.addView(actions);

        renderSync();
        filling = false;
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            return;
        }
        Api.call(api.privacy(), this, this::fill, Api.toast(this));
        Api.call(api.preferences(), this, p -> {
            filling = true;
            autoBackup.setChecked(p.autoBackup);
            wifiOnly.setChecked(p.wifiOnlyUpload);
            filling = false;
        }, e -> { });
    }

    private void fill(Privacy p) {
        filling = true;
        int s = index(VIS, p.profileVisibility);
        scope.select(s);
        scopeDesc.setText(SCOPE_DESC[Math.max(0, s)]);
        String[] values = {p.footprintVisibility, p.photosVisibility, p.statsVisibility, p.badgesVisibility};
        for (int i = 0; i < values.length; i++) {
            sectionGroups[i].select(Math.max(0, index(VIS, values[i])));
        }
        friendGroup.select(Math.max(0, index(FRIEND_POLICY, p.friendRequestPolicy)));
        leaderboardGroup.select(Math.max(0, index(LEADERBOARD, p.leaderboardAudience)));
        searchable.setChecked(p.searchable);
        liveLocation.setChecked(p.shareLiveLocationInGroups);
        showEffective(p);
        filling = false;
    }

    // 提示：哪些項目被個人頁範圍限制了 / Note which sections are narrowed by the profile visibility
    private void showEffective(Privacy p) {
        if (p.effective == null) {
            return;
        }
        String[] keys = {"FOOTPRINTS", "PHOTOS", "STATS", "BADGES"};
        String[] own = {p.footprintVisibility, p.photosVisibility, p.statsVisibility, p.badgesVisibility};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.length; i++) {
            String eff = p.effective.get(keys[i]);
            if (eff != null && !eff.equals(own[i])) {
                sb.append(sb.length() > 0 ? "、" : "").append(SECTIONS[i][1]);
            }
        }
        effectiveNote.setText(sb.length() == 0 ? "各項內容不會比個人頁更公開。"
                : "因為個人頁設為「" + SCOPES[Math.max(0, index(VIS, p.profileVisibility))] + "」，" + sb + "實際上也只有這個範圍看得到。");
    }

    private void save(String field, Object value) {
        if (filling || !Session.isSignedIn()) {
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        changes.put(field, value);
        Api.call(api.updatePrivacy(changes), this, p -> {
            fill(p);
            Pages.saved(this);
        }, e -> {
            // 存失敗：提示並重新載入，讓畫面回到後端的值 / Failed: show why and reload the backend's values
            Api.toast(this).run(e);
            load();
        });
    }

    private void savePreference(String field, boolean value) {
        if (filling || !Session.isSignedIn()) {
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        changes.put(field, value);
        Api.call(api.updatePreferences(changes), this, p -> Pages.saved(this), Api.toast(this));
    }

    private static int index(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }

    // 立即同步：1.5 秒的同步中狀態後回到已同步（示範）/ Sync now: 1.5 s "syncing" state, then synced (demo)
    private void startSync() {
        if (syncing) {
            return;
        }
        syncing = true;
        renderSync();
        handler.postDelayed(() -> {
            syncing = false;
            renderSync();
        }, 1500);
    }

    private void renderSync() {
        syncTitle.setText(syncing ? "同步中…" : "已同步");
        syncSub.setText(syncing ? "正在上傳 3 張照片" : "上次同步：剛剛");
        Ui.tintBackground(syncIcon, syncing ? R.color.status_backfill_bg : R.color.sage);
        Ui.tint(syncIcon, syncing ? R.color.status_backfill_text : R.color.forest_dark);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}

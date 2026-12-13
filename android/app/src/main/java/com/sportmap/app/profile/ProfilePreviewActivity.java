package com.sportmap.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.PublicProfile;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 個人頁預覽（工作包 B）：切換「陌生人」「好友」，看別人看到的個人頁。被隱私設定藏起來的區塊會顯示鎖頭。
 * Profile preview (work package B): switch between "stranger" and "friend" to see what others see.
 * Sections hidden by privacy settings show a lock.
 */
public class ProfilePreviewActivity extends SimplePageActivity {

    private static final String[][] SECTIONS = {
            {"FOOTPRINTS", "足跡地圖"}, {"PHOTOS", "照片"}, {"STATS", "活動數據"}, {"BADGES", "徽章"}};

    private LinearLayout body;
    private String as = "PUBLIC";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("個人頁預覽");
        content.addView(text("以誰的身分看", 13, false, R.color.text_secondary), matchWrap(4));
        LinearLayout segment = new LinearLayout(this);
        segment.setId(R.id.segment_preview_as);
        new SegmentGroup(segment, new String[]{"陌生人", "好友"}, 0, i -> {
            as = i == 0 ? "PUBLIC" : "FRIEND";
            load();
        });
        content.addView(segment, matchWrap(6));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setId(R.id.preview_body);
        content.addView(body, matchWrap(8));

        android.widget.TextView edit = text("調整隱私設定", 14, true, R.color.forest);
        edit.setGravity(Gravity.CENTER);
        edit.setMinHeight(Ui.dp(this, 44));
        edit.setOnClickListener(v -> startActivity(new Intent(this, PrivacyActivity.class)));
        content.addView(edit, matchWrap(8));
        load();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            show(demo());
            return;
        }
        Api.call(ApiClient.create(ProfileApi.class).preview(as), this, this::show, Api.toast(this));
    }

    // 沒登入時的示範資料 / Demo data when not signed in
    private PublicProfile demo() {
        PublicProfile p = new PublicProfile();
        p.username = "trail_walker";
        p.displayName = "山林小徑";
        p.bio = "週末爬山、平日晨跑。目標是蓋滿 22 縣市的章！";
        p.region = "新北市";
        p.favoriteSports = Arrays.asList("HIKE", "RUN");
        p.profileVisible = true;
        boolean friend = "FRIEND".equals(as);
        p.sections = new LinkedHashMap<>();
        p.sections.put("FOOTPRINTS", friend);
        p.sections.put("PHOTOS", friend);
        p.sections.put("STATS", true);
        p.sections.put("BADGES", true);
        p.showOnLeaderboard = true;
        p.canSendFriendRequest = !friend;
        return p;
    }

    /** 畫出預覽（public 給測試）/ Draw the preview (public for tests) */
    public void show(PublicProfile p) {
        body.removeAllViews();
        LinearLayout head = Rows.card(this);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 16));
        View avatar = Avatars.create(this, p.displayName, p.avatarUrl, 72, 0);
        head.addView(avatar);
        TextView name = text(p.displayName, 20, true, R.color.text_primary);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        head.addView(name);
        TextView handle = text("@" + p.username, 13, false, R.color.text_secondary);
        handle.setGravity(Gravity.CENTER_HORIZONTAL);
        head.addView(handle);
        if (p.profileVisible) {
            if (p.bio != null && !p.bio.isEmpty()) {
                TextView bio = text(p.bio, 14, false, R.color.text_primary);
                bio.setGravity(Gravity.CENTER_HORIZONTAL);
                bio.setPadding(0, Ui.dp(this, 8), 0, 0);
                head.addView(bio);
            }
            StringBuilder extra = new StringBuilder();
            if (p.region != null && !p.region.isEmpty()) {
                extra.append(p.region);
            }
            if (p.favoriteSports != null) {
                for (String s : Sports.ORDER) {
                    if (p.favoriteSports.contains(s)) {
                        extra.append(extra.length() > 0 ? " · " : "").append(Sports.label(s));
                    }
                }
            }
            if (extra.length() > 0) {
                TextView e = text(extra.toString(), 12, false, R.color.text_secondary);
                e.setGravity(Gravity.CENTER_HORIZONTAL);
                e.setPadding(0, Ui.dp(this, 6), 0, 0);
                head.addView(e);
            }
        } else {
            TextView locked = text("這是私人帳號，只看得到名稱和頭像。", 13, false, R.color.text_secondary);
            locked.setId(R.id.text_preview_locked);
            locked.setGravity(Gravity.CENTER_HORIZONTAL);
            locked.setPadding(0, Ui.dp(this, 8), 0, 0);
            head.addView(locked);
        }
        body.addView(head);

        LinearLayout sections = Rows.card(this);
        Map<String, Boolean> map = p.sections == null ? new LinkedHashMap<>() : p.sections;
        for (String[] s : SECTIONS) {
            boolean visible = Boolean.TRUE.equals(map.get(s[0]));
            if (sections.getChildCount() > 0) {
                Rows.addDivider(sections);
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(this, 52));
            ImageView icon = new ImageView(this);
            icon.setImageResource(visible ? R.drawable.ic_check : R.drawable.ic_shield);
            Ui.tint(icon, visible ? R.color.forest : R.color.text_secondary);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView label = text(s[1], 15, false, R.color.text_primary);
            label.setPadding(Ui.dp(this, 12), 0, 0, 0);
            row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(text(visible ? "看得到" : "已隱藏", 13, true, visible ? R.color.forest : R.color.text_secondary));
            sections.addView(row);
        }
        body.addView(sections);

        body.addView(Pages.note(this, (p.showOnLeaderboard ? "會出現在對方的排行榜。" : "不會出現在對方的排行榜。")
                + (p.canSendFriendRequest ? "對方可以加你好友。" : "")));
    }
}

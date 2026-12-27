package com.sportmap.app.social;

import android.os.Bundle;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.sportmap.app.R;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.CreateGroupRequest;

import java.util.List;

/**
 * 畫面 13 發起揪團（工作包 H，功能 #27）：填表 → 發布成功。
 * 連得到後端時，按「發布揪團」會送到 POST /api/groups 存進資料庫，揪團列表與好友動態都會出現；
 * 打卡地點的選單也是從後端的地點清單來的。連不到後端時只在手機上示範發布畫面。
 *
 * Screen 13: create a group-up (work package H, feature #27): fill in the form → published.
 * With the backend reachable, 發布揪團 sends POST /api/groups and the group shows up in the list and the
 * friends' feed; the check-in place menu comes from the backend's places. Offline, only the screen is demoed.
 */
public class GroupCreateActivity extends BaseActivity {

    private static final String[] SPORT_LABELS = {"登山", "路跑", "水上", "自行車"};
    private static final String[] SPORT_KEYS = {"HIKE", "RUN", "WATER", "BIKE"};
    private static final String[] LEVEL_LABELS = {"新手友善", "中等", "進階"};
    private static final String[] SCOPE_LABELS = {"好友", "我的社團", "所有人"};
    private static final String[] SCOPE_NOTIFIED = {"你的好友", "社團成員", "附近的使用者"};

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private int max = 8;
    private int sport = 0;
    private int level = 1;
    private int scope = 0;
    private int pack = 0;              // 0 = 不標主題包 / 0 = no theme pack
    private boolean published = false;
    private boolean online = false;    // 地點清單有從後端載入，代表後端連得到 / Places loaded, so the backend is up
    private boolean sending = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_create);

        fillChips(findViewById(R.id.chips_sport), SPORT_LABELS, 0, i -> sport = i);
        fillChips(findViewById(R.id.chips_level), LEVEL_LABELS, 1, i -> level = i);
        fillChips(findViewById(R.id.chips_scope), SCOPE_LABELS, 0, i -> scope = i);
        // 主題包：第一個是「不標」/ Theme pack: the first chip means none
        String[] packs = new String[FriendsDemo.PACK_NAMES.length + 1];
        packs[0] = "不標";
        System.arraycopy(FriendsDemo.PACK_NAMES, 0, packs, 1, FriendsDemo.PACK_NAMES.length);
        fillChips(findViewById(R.id.chips_pack), packs, 0, i -> pack = i);

        MaterialAutoCompleteTextView place = findViewById(R.id.dropdown_place);
        String[] places = {"合歡山主峰（南投縣）", "七星山（台北市）", "日月潭環湖（南投縣）"};
        place.setSimpleItems(places);
        place.setText(places[0], false);
        loadPlaces(place);

        findViewById(R.id.btn_minus).setOnClickListener(v -> {
            max = Math.max(2, max - 1);
            renderMax();
        });
        findViewById(R.id.btn_plus).setOnClickListener(v -> {
            max = Math.min(30, max + 1);
            renderMax();
        });
        findViewById(R.id.btn_publish).setOnClickListener(v -> {
            if (published) {
                finish();   // 回到揪團列表 / Back to the group-up list
            } else {
                publish();
            }
        });
        findViewById(R.id.btn_restart).setOnClickListener(v -> {
            published = false;
            render();
        });
        renderMax();
        render();
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    // 打卡地點選單改用後端的 39 個地點 / Fill the place menu with the backend's places
    private void loadPlaces(MaterialAutoCompleteTextView menu) {
        ApiCalls.send(ApiClient.create(PlaceApi.class).listPlaces(), this, this::alive, (List<Place> result) -> {
            online = true;
            String[] items = new String[result.size()];
            for (int i = 0; i < result.size(); i++) {
                items[i] = result.get(i).name + "（" + result.get(i).county + "）";
            }
            menu.setSimpleItems(items);
        }, () -> ApiCalls.offline(this));
    }

    private void publish() {
        if (!online) {
            // 示範模式：只顯示發布成功畫面 / Demo mode: only show the published screen
            published = true;
            render();
            return;
        }
        if (sending) {
            return;
        }
        CreateGroupRequest r = new CreateGroupRequest();
        r.title = text(R.id.edit_name);
        r.sportType = SPORT_KEYS[sport];
        String place = text(R.id.dropdown_place);
        int bracket = place.indexOf('（');
        r.placeName = bracket > 0 ? place.substring(0, bracket) : place;
        r.date = text(R.id.edit_date);
        r.time = text(R.id.edit_time);
        r.meetingPoint = text(R.id.edit_meeting);
        r.maxMembers = max;
        r.level = LEVEL_LABELS[level];
        r.scope = SCOPE_LABELS[scope];
        r.description = text(R.id.edit_description);
        r.packCode = pack == 0 ? null : FriendsDemo.PACK_CODES[pack - 1];
        sending = true;
        ApiCalls.send(api.createGroup(r), this, this::alive, created -> {
            sending = false;
            published = true;
            render();
            ApiCalls.toast(this, "已存到資料庫，揪團列表和好友動態都看得到");
        }, () -> sending = false);
    }

    private String text(int id) {
        CharSequence s = ((TextView) findViewById(id)).getText();
        return s == null ? "" : s.toString().trim();
    }

    private interface OnPick {
        void pick(int index);
    }

    private void fillChips(ChipGroup group, String[] labels, int checked, @Nullable OnPick onPick) {
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(labels[i]);
            chip.setChecked(i == checked);
            if (onPick != null) {
                chip.setOnCheckedChangeListener((b, isChecked) -> {
                    if (isChecked) {
                        onPick.pick(index);
                    }
                });
            }
            group.addView(chip);
        }
    }

    private void renderMax() {
        ((TextView) findViewById(R.id.text_max)).setText(String.valueOf(max));
    }

    private void render() {
        TransitionManager.beginDelayedTransition(findViewById(R.id.create_root), new Fade().setDuration(180));
        findViewById(R.id.group_form).setVisibility(published ? View.GONE : View.VISIBLE);
        findViewById(R.id.group_published).setVisibility(published ? View.VISIBLE : View.GONE);
        // 真的存進資料庫後不提供「重新示範」/ No "demo again" once it is really saved
        findViewById(R.id.btn_restart).setVisibility(published && !online ? View.VISIBLE : View.GONE);
        ((MaterialButton) findViewById(R.id.btn_publish)).setText(published ? "回到揪團列表" : "發布揪團");
        CharSequence name = ((TextView) findViewById(R.id.edit_name)).getText();
        ((TextView) findViewById(R.id.text_published)).setText(name + " · 上限 " + max + " 人"
                + (pack == 0 ? "" : " · 主題包：" + FriendsDemo.PACK_NAMES[pack - 1]) + "\n已通知"
                + SCOPE_NOTIFIED[scope] + "，有人報名會通知你。");
    }
}

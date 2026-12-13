package com.sportmap.app.profile;

import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.profile.ProfileModels.Blocked;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 封鎖名單（工作包 B）：封鎖後雙方互相看不到個人頁、動態與排行榜名次，也不能加好友。點一下可以解除封鎖。
 * Block list (work package B): blocked users and you can't see each other's profile, feed or leaderboard entry.
 */
public class BlockedUsersActivity extends SimplePageActivity {

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private LinearLayout list;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("封鎖名單");
        content.addView(Pages.note(this, "封鎖後，你們互相看不到對方的個人頁、動態和排行榜名次，對方也不會知道被封鎖。"));
        list = Rows.card(this);
        list.setId(R.id.list_blocked);
        content.addView(list);
        MaterialButton add = addBottomPrimary("封鎖使用者", 1f);
        add.setOnClickListener(v -> {
            if (!Pages.requireSignIn(this)) {
                return;
            }
            Pages.prompt(this, "封鎖使用者", "輸入對方的使用者名稱。", "@使用者名稱", InputType.TYPE_CLASS_TEXT, null, "封鎖", name -> {
                Map<String, Object> body = new HashMap<>();
                body.put("username", name);
                Api.call(api.block(body), this, r -> {
                    render(r);
                    Pages.saved(this);
                }, Api.toast(this));
            });
        });
        if (Session.isSignedIn()) {
            Api.call(api.blocks(), this, this::render, Api.toast(this));
        } else {
            render(java.util.Collections.emptyList());
        }
    }

    private void render(List<Blocked> blocked) {
        list.removeAllViews();
        if (blocked.isEmpty()) {
            Pages.actionRow(list, "沒有封鎖任何人", R.color.text_secondary, v -> { });
            return;
        }
        for (Blocked b : blocked) {
            Pages.navRowTwoLine(list, R.drawable.ic_nav_profile, b.displayName, "@" + b.username + " · 封鎖於 " + Pages.date(b.blockedAt), v ->
                    Pages.confirm(this, "解除封鎖 @" + b.username, "解除後對方又能看到你的公開內容。", "解除封鎖", () ->
                            Api.call(api.unblock(b.userId), this, r -> {
                                render(r);
                                Pages.saved(this);
                            }, Api.toast(this))));
        }
    }
}

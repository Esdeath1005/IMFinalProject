package com.sportmap.app.social;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.PersonView;
import com.sportmap.app.social.api.SocialModels.RequestView;
import com.sportmap.app.social.api.SocialModels.RequestsView;
import com.sportmap.app.social.api.SocialModels.SendRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * 畫面 36 加好友（第二輪，工作包 N3）：用使用者名稱搜尋、收到的邀請（接受／拒絕）、送出的邀請（取消）、
 * 可能認識的人（只列有共同好友的人）。資料來自後端 /api/friends/**；連不到後端時顯示示範資料，按鈕只在手機上模擬。
 *
 * Screen 36: add friends (round 2, work package N3): search by user name, received requests (accept / decline),
 * sent requests (cancel) and people you may know (mutual friends only). Data comes from /api/friends/**; offline,
 * demo data is shown and buttons only act locally.
 */
public class AddFriendActivity extends SimplePageActivity {

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private boolean online = false;
    private String query = null;                 // 目前的搜尋字 / Current search text
    private List<PersonView> results = null;     // null = 還沒搜尋 / not searched yet
    private List<PersonView> suggestions = FriendsDemo.suggestions();
    private RequestsView requests = demoRequests();
    private String justAccepted = null;          // 剛接受的人，顯示「看朋友的獎章」/ Just accepted, offer their badges
    private String justAcceptedName = null;
    private LinearLayout body;
    private EditText input;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("加好友");

        // 搜尋列 / Search row
        LinearLayout search = Rows.card(this);
        search.setOrientation(LinearLayout.HORIZONTAL);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        input = new EditText(this);
        input.setTag("friend_search_input");
        input.setHint("用使用者名稱搜尋");
        input.setTextSize(15);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                search();
                return true;
            }
            return false;
        });
        search.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton go = smallPrimary("搜尋");
        go.setTag("friend_search_button");
        go.setOnClickListener(v -> search());
        search.addView(go, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        content.addView(search);

        String me = Session.username();
        TextView mine = text("我的使用者名稱：@" + (me == null || me.isEmpty() ? "trail_walker" : me), 12, false,
                R.color.text_secondary);
        mine.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, 0);
        content.addView(mine);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        content.addView(body);
        render();
        load();
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    private void load() {
        ApiCalls.send(api.friendRequests(), this, this::alive, r -> {
            online = true;
            requests = r;
            render();
        }, () -> ApiCalls.offline(this));
        ApiCalls.send(api.suggestions(), this, this::alive, s -> {
            suggestions = s;
            render();
        }, null);
    }

    private void search() {
        String q = input.getText().toString().trim().replace("@", "");
        if (q.length() < 2) {
            ApiCalls.toast(this, "請輸入至少 2 個字");
            return;
        }
        query = q;
        if (!online) {
            results = FriendsDemo.search(q);
            render();
            return;
        }
        ApiCalls.send(api.searchPeople(q), this, this::alive, r -> {
            results = r;
            render();
        }, null);
    }

    private void render() {
        body.removeAllViews();
        if (!online) {
            TextView demo = text("示範資料", 11, false, R.color.text_secondary);
            demo.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), 0, 0);
            body.addView(demo);
        }

        // 剛接受的人：看他的獎章 / Just accepted: open their badges
        if (justAccepted != null) {
            TextView ok = text("已成為好友，看" + justAcceptedName + "的獎章 →", 13, true, R.color.status_verified_text);
            ok.setTag("friend_accepted_link");
            ok.setBackgroundResource(R.drawable.bg_note_verified);
            int p = Ui.dp(this, 12);
            ok.setPadding(p, p, p, p);
            String username = justAccepted;
            String name = justAcceptedName;
            ok.setOnClickListener(v -> openBadges(username, name));
            body.addView(ok, margins(12));
        }

        // 搜尋結果 / Search results
        if (results != null) {
            addSection(body, "搜尋結果");
            LinearLayout card = Rows.card(this);
            if (results.isEmpty()) {
                TextView none = text("找不到這個使用者名稱", 14, false, R.color.text_secondary);
                none.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), 0, Ui.dp(this, 14));
                card.addView(none);
            }
            for (PersonView p : results) {
                card.addView(personRow(p));
            }
            body.addView(card);
        }

        // 收到的邀請 / Received requests
        addSection(body, "收到的邀請 " + requests.received.size());
        LinearLayout received = Rows.card(this);
        if (requests.received.isEmpty()) {
            TextView none = text("目前沒有新的邀請", 13, false, R.color.text_secondary);
            none.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), 0, Ui.dp(this, 12));
            received.addView(none);
        }
        for (RequestView r : requests.received) {
            LinearLayout row = row(r.displayName, "@" + r.username + subMutual(r.mutualFriends) + " · " + r.when);
            MaterialButton decline = smallOutlined("拒絕");
            decline.setOnClickListener(v -> respond(r, false));
            MaterialButton accept = smallPrimary("接受");
            accept.setTag("friend_accept_" + r.username);
            accept.setOnClickListener(v -> respond(r, true));
            row.addView(decline, buttonLp());
            row.addView(accept, buttonLp());
            received.addView(row);
        }
        body.addView(received);

        // 送出的邀請 / Sent requests
        if (!requests.sent.isEmpty()) {
            addSection(body, "等待對方回覆");
            LinearLayout sent = Rows.card(this);
            for (RequestView r : requests.sent) {
                LinearLayout row = row(r.displayName, "@" + r.username + " · " + r.when);
                MaterialButton cancel = smallOutlined("取消邀請");
                cancel.setOnClickListener(v -> cancel(r));
                row.addView(cancel, buttonLp());
                sent.addView(row);
            }
            body.addView(sent);
        }

        // 可能認識的人（只有共同好友的人）/ People you may know (mutual friends only)
        addSection(body, "可能認識的人");
        LinearLayout people = Rows.card(this);
        if (suggestions.isEmpty()) {
            TextView none = text("加更多好友之後，這裡會出現朋友的朋友", 13, false, R.color.text_secondary);
            none.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), 0, Ui.dp(this, 12));
            people.addView(none);
        }
        for (PersonView p : suggestions) {
            people.addView(personRow(p));
        }
        body.addView(people);

        TextView note = text("誰可以加你好友，可以在「隱私與雲端同步」設定。封鎖後對方搜尋不到你。", 12, false,
                R.color.text_secondary);
        note.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 8));
        body.addView(note);
    }

    // 一個人：依狀態顯示「加好友／取消邀請／接受／已是好友」/ One person with an action that fits their status
    private View personRow(PersonView p) {
        String sub;
        if ("NONE".equals(p.status) && !p.canRequest) {
            sub = "@" + p.username + " · 對方不接受好友邀請";
        } else {
            sub = "@" + p.username + subMutual(p.mutualFriends);
        }
        LinearLayout row = row(p.displayName, sub);
        MaterialButton action;
        switch (p.status == null ? "NONE" : p.status) {
            case "FRIEND":
                action = smallOutlined("看獎章");
                action.setOnClickListener(v -> openBadges(p.username, p.displayName));
                break;
            case "SENT":
                action = smallOutlined("取消邀請");
                action.setOnClickListener(v -> {
                    for (RequestView r : requests.sent) {
                        if (r.username.equals(p.username)) {
                            cancel(r);
                            return;
                        }
                    }
                    p.status = "NONE";
                    render();
                });
                break;
            case "RECEIVED":
                action = smallPrimary("接受");
                action.setOnClickListener(v -> {
                    for (RequestView r : requests.received) {
                        if (r.username.equals(p.username)) {
                            respond(r, true);
                            return;
                        }
                    }
                });
                break;
            default:
                action = smallPrimary("加好友");
                action.setEnabled(p.canRequest);
                action.setTag("friend_add_" + p.username);
                action.setOnClickListener(v -> send(p));
        }
        row.addView(action, buttonLp());
        return row;
    }

    private void send(PersonView p) {
        if (!online) {
            // 示範模式：只在手機上切換 / Demo mode: local only
            p.status = "SENT";
            requests.sent.add(new RequestView(-1, p.username, p.displayName, p.mutualFriends, "剛剛"));
            render();
            ApiCalls.toast(this, "示範模式：已送出邀請給" + p.displayName);
            return;
        }
        ApiCalls.send(api.sendFriendRequest(new SendRequest(p.username)), this, this::alive, r -> {
            requests = r;
            ApiCalls.toast(this, "已送出邀請給" + p.displayName + "，對方會收到通知");
            refreshLists();
        }, null);
    }

    private void respond(RequestView r, boolean accept) {
        if (!online) {
            requests.received.remove(r);
            if (accept) {
                justAccepted = r.username;
                justAcceptedName = r.displayName;
            }
            render();
            return;
        }
        ApiCalls.send(accept ? api.acceptFriendRequest(r.id) : api.declineFriendRequest(r.id), this, this::alive, res -> {
            requests = res;
            if (accept) {
                justAccepted = r.username;
                justAcceptedName = r.displayName;
                ApiCalls.toast(this, "你和" + r.displayName + "成為好友了");
            }
            refreshLists();
        }, null);
    }

    private void cancel(RequestView r) {
        if (!online || r.id < 0) {
            requests.sent.remove(r);
            if (results != null) {
                for (PersonView p : results) {
                    if (p.username.equals(r.username)) {
                        p.status = "NONE";
                    }
                }
            }
            for (PersonView p : suggestions) {
                if (p.username.equals(r.username)) {
                    p.status = "NONE";
                }
            }
            render();
            return;
        }
        ApiCalls.send(api.cancelFriendRequest(r.id), this, this::alive, res -> {
            requests = res;
            refreshLists();
        }, null);
    }

    // 送出或接受之後，重新拿搜尋結果和可能認識的人（狀態會變）/ Refresh results and suggestions after a change
    private void refreshLists() {
        render();
        if (query != null) {
            ApiCalls.send(api.searchPeople(query), this, this::alive, r -> {
                results = r;
                render();
            }, null);
        }
        ApiCalls.send(api.suggestions(), this, this::alive, s -> {
            suggestions = s;
            render();
        }, null);
    }

    private void openBadges(String username, String name) {
        startActivity(new Intent(this, FriendBadgesActivity.class)
                .putExtra(FriendBadgesActivity.EXTRA_USERNAME, username)
                .putExtra(FriendBadgesActivity.EXTRA_NAME, name));
    }

    private static RequestsView demoRequests() {
        RequestsView r = new RequestsView();
        r.received = new ArrayList<>(FriendsDemo.received());
        return r;
    }

    private static String subMutual(int n) {
        return n > 0 ? " · " + n + " 位共同好友" : "";
    }

    // 一列：頭像、名字、說明 / One row: avatar, name and a line below
    private LinearLayout row(String name, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 12);
        row.setPadding(p, Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        row.addView(Ui.avatar(this, name, ApiCalls.color("#5E6658"), 40, 0));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        texts.addView(text(name, 15, true, R.color.text_primary));
        texts.addView(text(sub, 12, false, R.color.text_secondary));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private MaterialButton smallPrimary(String label) {
        MaterialButton b = (MaterialButton) LayoutInflater.from(this).inflate(R.layout.item_primary_button, content, false);
        b.setText(label);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextSize(13);
        b.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        return b;
    }

    private MaterialButton smallOutlined(String label) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextSize(13);
        b.setTextColor(Ui.color(this, R.color.forest));
        b.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        return b;
    }

    private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 38));
        lp.setMarginStart(Ui.dp(this, 6));
        return lp;
    }

    private LinearLayout.LayoutParams margins(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        return lp;
    }
}

package com.sportmap.app.profile;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.tabs.TabLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.footprint.JournalActivity;
import com.sportmap.app.integration.IntegrationsActivity;
import com.sportmap.app.map.PlaceDetailActivity;
import com.sportmap.app.profile.ProfileModels.Channel;
import com.sportmap.app.profile.ProfileModels.Notification;
import com.sportmap.app.profile.ProfileModels.NotificationPage;
import com.sportmap.app.profile.ProfileModels.NotificationSettings;
import com.sportmap.app.postcard.PostcardDetailActivity;
import com.sportmap.app.social.GroupDetailActivity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 畫面 17 通知中心（工作包 B），已接後端：
 * 「全部通知」：未讀小圓點、點了標成已讀並開相關畫面、全部標為已讀。
 * 「通知設定」：每種通知分開開關「推播」與「Email」（帳號安全不能關）、勿擾時段。每次修改立刻存檔。
 * 沒登入（離線示範模式）時顯示原本的示範資料。
 *
 * Screen 17: notification center (work package B), wired to the backend: list with unread dots and mark-read,
 * and per-type push/email switches plus quiet hours. Demo data is shown when not signed in.
 */
public class NotificationsActivity extends SimplePageActivity {

    /** 0＝全部通知、1＝通知設定 / 0 = list, 1 = settings */
    public static final String EXTRA_TAB = "tab";

    // 示範資料：群組、圖示、圖示底色、圖示顏色、內容、時間、未讀、要開的畫面
    // Demo data: group, icon, icon background, icon color, text, time, unread, target screen
    private static final Object[][] DEMO = {
            {"今天", R.drawable.ic_sync, R.color.sage, R.color.forest_dark, "Strava 匯入 1 筆新活動「週六晨騎」，有 2 個地點等你確認", "10 分鐘前", true, IntegrationsActivity.class},
            {"今天", R.drawable.ic_heart, R.color.status_backfill_bg, R.color.status_backfill_text, "阿哲、小美 和另外 10 人為你的日誌「合歡山主峰 雪季登頂」加油", "1 小時前", true, JournalActivity.class},
            {"今天", R.drawable.ic_team, R.color.rarity_rare_bg, R.color.rarity_rare, "大熊 報名了你的揪團「合歡山雪季看星星」（3 / 8 人）", "3 小時前", true, GroupDetailActivity.class},
            {"本週", R.drawable.ic_calendar, R.color.sand, R.color.text_primary, "揪團提醒：「12/14 七星山日出團」週日 04:30 在小油坑停車場集合", "昨天", false, GroupDetailActivity.class},
            {"本週", R.drawable.ic_snow, R.color.rarity_epic_bg, R.color.rarity_epic, "季節限定開始！12/1–2/28 在合歡山打卡可得「雪季限定」徽章", "12/1", false, PlaceDetailActivity.class},
            {"本週", R.drawable.ic_star, R.color.rarity_rare_bg, R.color.rarity_rare, "團體挑戰「12 月合力點亮 30 個地點」已完成 60%", "11/30", false, null},
    };

    private static final String POSTCARD_LINK = "sportmap://postcards/";

    private final ProfileApi api = ApiClient.create(ProfileApi.class);
    private boolean demoAllRead = false;
    private int currentTab = 0;
    private boolean filling = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("通知");

        TabLayout tabs = new TabLayout(this);
        tabs.setId(R.id.notification_tabs);
        tabs.setBackgroundColor(Ui.color(this, R.color.background));
        tabs.setSelectedTabIndicatorColor(Ui.color(this, R.color.forest));
        tabs.setTabTextColors(Ui.color(this, R.color.text_secondary), Ui.color(this, R.color.text_primary));
        tabs.addTab(tabs.newTab().setText("全部通知"));
        tabs.addTab(tabs.newTab().setText("通知設定"));
        LinearLayout.LayoutParams tlp = matchWrap(0);
        tlp.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        top.addView(tabs, tlp);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                render(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        int start = getIntent().getIntExtra(EXTRA_TAB, 0);
        if (start == 1) {
            tabs.getTabAt(1).select();
        } else {
            render(0);
        }
    }

    private void render(int tab) {
        currentTab = tab;
        content.removeAllViews();
        content.setAlpha(0f);
        content.animate().alpha(1f).setDuration(180).start();
        if (tab == 0) {
            if (Session.isSignedIn()) {
                Api.call(api.notifications(false, 0, 50), this, page -> {
                    if (currentTab == 0) {
                        renderList(page);
                    }
                }, Api.toast(this));
            } else {
                renderDemoList();
            }
        } else if (Session.isSignedIn()) {
            Api.call(api.notificationSettings(), this, s -> {
                if (currentTab == 1) {
                    renderSettings(s);
                }
            }, Api.toast(this));
        } else {
            renderDemoSettings();
        }
    }

    // ===== 通知列表 / List =====

    private void header(int unread, View.OnClickListener markAll) {
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView count = text(unread > 0 ? unread + " 則未讀" : "沒有未讀通知", 13, false, R.color.text_secondary);
        count.setId(R.id.text_unread);
        head.addView(count, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView all = text("全部標為已讀", 13, true, R.color.forest);
        all.setId(R.id.btn_mark_all_read);
        all.setGravity(Gravity.CENTER_VERTICAL);
        all.setMinHeight(Ui.dp(this, 44));
        all.setOnClickListener(markAll);
        head.addView(all);
        content.addView(head, matchWrap(6));
    }

    private void renderList(NotificationPage page) {
        content.removeAllViews();
        header((int) page.unreadCount, v -> Api.call(api.markAllRead(), this, r -> render(0), Api.toast(this)));
        if (page.items == null || page.items.isEmpty()) {
            content.addView(Pages.note(this, "還沒有通知。"));
            return;
        }
        LocalDate today = LocalDate.now();
        String lastGroup = "";
        for (Notification n : page.items) {
            String group = group(n.createdAt, today);
            if (!group.equals(lastGroup)) {
                lastGroup = group;
                TextView g = text(group, 13, false, R.color.text_secondary);
                g.setPadding(0, Ui.dp(this, 8), 0, 0);
                content.addView(g);
            }
            boolean postcard = n.link != null && n.link.startsWith(POSTCARD_LINK);
            int[] style = postcard ? new int[]{R.drawable.ic_mail, R.color.sage, R.color.forest_dark} : style(n.type);
            String body = n.title + (n.body == null || n.body.isEmpty() ? "" : "\n" + n.body);
            View row = itemView(style[0], style[1], style[2], body, Pages.ago(n.createdAt), !n.read);
            row.setOnClickListener(v -> {
                if (!n.read) {
                    Api.call(api.markRead(n.id), this, r -> render(0), e -> { });
                }
                Intent target = linkTarget(n.link);
                if (target != null) {
                    startActivity(target);
                }
            });
            content.addView(row, matchWrap(8));
        }
    }

    private static String group(String iso, LocalDate today) {
        try {
            LocalDate d = Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate();
            if (d.equals(today)) {
                return "今天";
            }
            return d.isAfter(today.minusDays(7)) ? "本週" : "更早";
        } catch (RuntimeException e) {
            return "更早";
        }
    }

    // 通知類型 → 圖示、底色、顏色 / Notification type to icon, background and color
    private static int[] style(String type) {
        if (type == null) {
            return new int[]{R.drawable.ic_bell, R.color.sand, R.color.text_primary};
        }
        switch (type) {
            case "SECURITY": return new int[]{R.drawable.ic_shield, R.color.sage, R.color.forest_dark};
            case "BADGE_UNLOCK": return new int[]{R.drawable.ic_star, R.color.rarity_rare_bg, R.color.rarity_rare};
            case "LIKE_COMMENT": return new int[]{R.drawable.ic_heart, R.color.status_backfill_bg, R.color.status_backfill_text};
            case "FRIEND_ACTIVITY": return new int[]{R.drawable.ic_team, R.color.rarity_rare_bg, R.color.rarity_rare};
            case "EVENT_REMINDER": return new int[]{R.drawable.ic_calendar, R.color.sand, R.color.text_primary};
            default: return new int[]{R.drawable.ic_bell, R.color.sand, R.color.text_primary};
        }
    }

    // 通知裡的連結 → 要開的畫面 / Notification link to a screen
    private Intent linkTarget(String link) {
        if (link == null) {
            return null;
        }
        if (link.startsWith("sportmap://settings/security")) {
            return new Intent(this, SecurityActivity.class);
        }
        if (link.startsWith("sportmap://settings/subscription")) {
            return new Intent(this, SubscriptionActivity.class);
        }
        if (link.startsWith("sportmap://onboarding")) {
            return new Intent(this, ProfileEditActivity.class);
        }
        if (link.startsWith(POSTCARD_LINK)) {
            try {
                return PostcardDetailActivity.intent(this, Long.parseLong(link.substring(POSTCARD_LINK.length())), false);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private void renderDemoList() {
        int unread = 0;
        for (Object[] item : DEMO) {
            if ((boolean) item[6] && !demoAllRead) {
                unread++;
            }
        }
        header(unread, v -> {
            demoAllRead = true;
            render(0);
        });
        String lastGroup = "";
        for (Object[] item : DEMO) {
            if (!item[0].equals(lastGroup)) {
                lastGroup = (String) item[0];
                TextView g = text(lastGroup, 13, false, R.color.text_secondary);
                g.setPadding(0, Ui.dp(this, 8), 0, 0);
                content.addView(g);
            }
            View row = itemView((int) item[1], (int) item[2], (int) item[3], (String) item[4], (String) item[5],
                    (boolean) item[6] && !demoAllRead);
            Class<?> target = (Class<?>) item[7];
            if (target != null) {
                row.setOnClickListener(v -> startActivity(new Intent(this, target)));
            }
            content.addView(row, matchWrap(8));
        }
    }

    private View itemView(int iconRes, int iconBg, int iconInk, String bodyText, String when, boolean unread) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        GradientDrawable bg = Ui.rounded(unread ? Ui.color(this, R.color.surface) : 0x00000000, Ui.dp(this, 14));
        bg.setStroke(Ui.dp(this, 1), Ui.color(this, R.color.border));
        row.setBackground(bg);
        row.setClickable(true);
        row.setFocusable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(icon, iconBg);
        Ui.tint(icon, iconInk);
        int p = Ui.dp(this, 10);
        icon.setPadding(p, p, p, p);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        TextView body = text(bodyText, 14, false, R.color.text_primary);
        body.setLineSpacing(Ui.dp(this, 2), 1f);
        texts.addView(body);
        TextView time = text(when, 12, false, R.color.text_secondary);
        time.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(time);
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View dot = new View(this);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, R.color.status_backfill_dot);
        dot.setVisibility(unread ? View.VISIBLE : View.INVISIBLE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10));
        dlp.topMargin = Ui.dp(this, 6);
        row.addView(dot, dlp);
        row.setContentDescription((unread ? "未讀，" : "") + bodyText + "，" + when);
        return row;
    }

    // ===== 通知設定 / Settings =====

    private void renderSettings(NotificationSettings s) {
        filling = true;
        content.removeAllViews();
        LinearLayout head = new LinearLayout(this);
        head.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), 0);
        head.addView(text("通知類型", 13, true, R.color.text_secondary), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text("推播        Email", 13, true, R.color.text_secondary));
        content.addView(head);

        LinearLayout card = Rows.card(this);
        card.setId(R.id.card_notification_channels);
        for (Channel ch : s.channels) {
            if (card.getChildCount() > 0) {
                Rows.addDivider(card);
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(this, 56));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(ch.label, 15, false, R.color.text_primary));
            if (!ch.configurable) {
                texts.addView(text("帳號安全通知一律開啟", 12, false, R.color.text_secondary));
            }
            row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            MaterialSwitch push = new MaterialSwitch(this);
            push.setChecked(ch.push);
            push.setEnabled(ch.configurable);
            push.setContentDescription(ch.label + " 推播");
            push.setOnCheckedChangeListener((b, on) -> saveChannel(ch.type, "push", on));
            row.addView(push);
            MaterialSwitch email = new MaterialSwitch(this);
            email.setChecked(ch.email);
            email.setEnabled(ch.configurable);
            email.setContentDescription(ch.label + " Email");
            email.setOnCheckedChangeListener((b, on) -> saveChannel(ch.type, "email", on));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            elp.setMarginStart(Ui.dp(this, 10));
            row.addView(email, elp);
            card.addView(row);
        }
        content.addView(card);

        LinearLayout quiet = Rows.card(this);
        MaterialSwitch dnd = Rows.addSwitch(quiet, "勿擾時段", "這段時間不跳推播，通知中心照樣收到；帳號安全提醒不受影響",
                s.quietHours.enabled, on -> saveQuiet("enabled", on));
        dnd.setId(R.id.switch_dnd);
        Pages.navRow(quiet, 0, "開始", hhmm(s.quietHours.start), v -> pickTime("start", s.quietHours.start));
        Pages.navRow(quiet, 0, "結束", hhmm(s.quietHours.end), v -> pickTime("end", s.quietHours.end));
        content.addView(quiet);
        content.addView(Pages.note(this, "推播目前由 App 讀取通知中心後顯示，正式上線可改接 Firebase Cloud Messaging。"));
        filling = false;
    }

    private static String hhmm(String time) {
        return time == null || time.length() < 5 ? "" : time.substring(0, 5);
    }

    private void pickTime(String which, String current) {
        int h = 22;
        int m = 0;
        try {
            h = Integer.parseInt(current.substring(0, 2));
            m = Integer.parseInt(current.substring(3, 5));
        } catch (RuntimeException ignored) {
            // 用預設時間 / Use the default time
        }
        new TimePickerDialog(this, (view, hour, minute) ->
                saveQuiet(which, String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)), h, m, true).show();
    }

    private void saveChannel(String type, String field, boolean on) {
        if (filling) {
            return;
        }
        Map<String, Object> ch = new HashMap<>();
        ch.put("type", type);
        ch.put(field, on);
        List<Object> channels = new ArrayList<>();
        channels.add(ch);
        Map<String, Object> body = new HashMap<>();
        body.put("channels", channels);
        Api.call(api.updateNotificationSettings(body), this, s -> Pages.saved(this), e -> {
            Api.toast(this).run(e);
            render(1);
        });
    }

    private void saveQuiet(String field, Object value) {
        if (filling) {
            return;
        }
        Map<String, Object> quiet = new HashMap<>();
        quiet.put(field, value);
        Map<String, Object> body = new HashMap<>();
        body.put("quietHours", quiet);
        Api.call(api.updateNotificationSettings(body), this, s -> {
            Pages.saved(this);
            renderSettings(s);
        }, Api.toast(this));
    }

    private void renderDemoSettings() {
        content.addView(Pages.note(this, "登入後可以分別設定推播與 Email。以下為示範。"));
        LinearLayout card = Rows.card(this);
        String[][] switches = {
                {"好友動態", "好友點亮新地點、發日誌"}, {"按讚與留言", "有人為你的日誌加油或留言"},
                {"徽章解鎖", "解鎖新徽章、團體挑戰進度"}, {"賽事提醒", "收藏的賽事快要開始"}, {"系統公告", "新功能與活動"}};
        for (String[] s : switches) {
            Rows.addSwitch(card, s[0], s[1], true, on -> { });
        }
        content.addView(card);
        LinearLayout quiet = Rows.card(this);
        Pages.navRow(quiet, 0, "勿擾時段", "22:00 – 07:00", v -> { });
        content.addView(quiet);
    }
}

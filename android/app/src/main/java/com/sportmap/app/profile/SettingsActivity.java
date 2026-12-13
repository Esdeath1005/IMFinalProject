package com.sportmap.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;

import java.util.Locale;

/**
 * 設定總覽（工作包 A＋B）：分區列出所有設定，上方可以搜尋（例如打「密碼」「深色」「刪除」）。
 * Settings hub (work packages A+B): every setting grouped by section, with a search box at the top.
 */
public class SettingsActivity extends SimplePageActivity {

    /** 一個設定項目：區塊、名稱、說明、搜尋關鍵字、要開的畫面 / One setting: section, title, hint, keywords, screen */
    static final class Item {
        final String section;
        final String title;
        final String hint;
        final String keywords;
        final Class<?> target;
        final int icon;
        final String extraKey;
        final int extraValue;

        Item(String section, int icon, String title, String hint, String keywords, Class<?> target) {
            this(section, icon, title, hint, keywords, target, null, 0);
        }

        Item(String section, int icon, String title, String hint, String keywords, Class<?> target, String extraKey, int extraValue) {
            this.section = section;
            this.icon = icon;
            this.title = title;
            this.hint = hint;
            this.keywords = keywords;
            this.target = target;
            this.extraKey = extraKey;
            this.extraValue = extraValue;
        }

        boolean matches(String q) {
            return q.isEmpty() || (section + title + hint + keywords).toLowerCase(Locale.ROOT).contains(q);
        }
    }

    static final Item[] ITEMS = {
            new Item("個人資料", R.drawable.ic_nav_profile, "編輯個人資料", "頭像、暱稱、@ID、自我介紹", "名字 生日 性別 地區 運動 avatar", ProfileEditActivity.class),
            new Item("個人資料", R.drawable.ic_add_friend, "個人頁預覽", "看看別人看到的樣子", "公開 好友 陌生人", ProfilePreviewActivity.class),
            new Item("帳號與登入", R.drawable.ic_mail, "帳號與登入", "Email、手機、密碼、Google 連結", "email 手機 電話 密碼 google apple facebook 連結", AccountActivity.class),
            new Item("安全性", R.drawable.ic_shield, "安全性", "兩步驟驗證、登入裝置、登入紀錄", "2fa 驗證器 簡訊 裝置 登出 紀錄 異常 備用碼", SecurityActivity.class),
            new Item("隱私", R.drawable.ic_shield, "隱私與雲端同步", "公開範圍、排行榜、加好友", "公開 足跡 照片 數據 徽章 排行榜 好友 搜尋 同步 備份", PrivacyActivity.class),
            new Item("隱私", R.drawable.ic_pin_outline, "隱私區域", "隱藏住家附近的位置", "住家 家 公司 位置 strava", PrivacyZonesActivity.class),
            new Item("隱私", R.drawable.ic_close, "封鎖名單", "封鎖或解除封鎖", "封鎖 黑名單", BlockedUsersActivity.class),
            new Item("通知", R.drawable.ic_bell, "通知設定", "推播、Email、勿擾時段", "推播 email 勿擾 按讚 留言 徽章 賽事 公告", NotificationsActivity.class, NotificationsActivity.EXTRA_TAB, 1),
            new Item("偏好設定", R.drawable.ic_sun, "偏好設定", "語言、單位、時區、深色模式、地圖", "語言 英文 公里 英里 時區 深色 主題 地圖 圖層", PreferencesActivity.class),
            new Item("資料與儲存", R.drawable.ic_cloud, "資料與儲存", "下載我的資料、快取、離線地圖、照片品質", "下載 匯出 個資 gdpr 快取 清除 離線 地圖 照片 原圖 壓縮", DataStorageActivity.class),
            new Item("訂閱與付款", R.drawable.ic_star, "訂閱與付款", "方案、續訂日期、付款紀錄", "pro 訂閱 付款 取消 續訂 方案", SubscriptionActivity.class),
            new Item("帳號管理", R.drawable.ic_warn, "帳號管理", "暫時停用、刪除帳號", "停用 刪除 註銷", AccountManageActivity.class),
            new Item("支援與法律", R.drawable.ic_flag, "支援與法律", "幫助中心、回報問題、條款、版本", "幫助 回報 問題 意見 回饋 條款 隱私權 授權 版本", SupportActivity.class),
    };

    private LinearLayout list;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("設定");

        TextInputLayout search = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        search.setId(R.id.field_settings_search);
        search.setHint("搜尋設定（例如：密碼、深色、刪除）");
        TextInputEditText edit = new TextInputEditText(search.getContext());
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setSingleLine(true);
        search.addView(edit);
        LinearLayout.LayoutParams slp = matchWrap(0);
        slp.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 4));
        top.addView(search, slp);

        if (!Session.isSignedIn()) {
            content.addView(Pages.notice(this, Session.isOfflineDemo()
                    ? "目前是離線示範模式：可以瀏覽設定畫面，但修改不會存檔。" : "登入後才能修改設定。", false));
        }
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setId(R.id.list_settings_items);
        content.addView(list, matchWrap(0));

        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                render(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        render("");
    }

    /** 依搜尋字串重畫清單（public 給測試）/ Redraw the list for a query (public for tests) */
    public int render(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        list.removeAllViews();
        String lastSection = null;
        LinearLayout card = null;
        int shown = 0;
        for (Item item : ITEMS) {
            if (!item.matches(q)) {
                continue;
            }
            if (!item.section.equals(lastSection)) {
                lastSection = item.section;
                TextView heading = text(item.section, 13, true, R.color.text_secondary);
                heading.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), 0, 0);
                list.addView(heading);
                card = Rows.card(this);
                list.addView(card);
            }
            Pages.navRowTwoLine(card, item.icon, item.title, item.hint, v -> {
                Intent intent = new Intent(this, item.target);
                if (item.extraKey != null) {
                    intent.putExtra(item.extraKey, item.extraValue);
                }
                startActivity(intent);
            });
            shown++;
        }
        if (shown == 0) {
            list.addView(Pages.note(this, "找不到「" + query.trim() + "」相關的設定。"));
        }
        return shown;
    }
}

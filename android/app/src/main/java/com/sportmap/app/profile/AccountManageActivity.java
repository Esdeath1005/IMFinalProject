package com.sportmap.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.auth.WelcomeActivity;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.profile.ProfileModels.AccountStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * 設定 → 帳號管理（工作包 B）：
 * - 暫時停用：個人頁、足跡、排行榜名次對別人隱藏，所有裝置登出；再登入就恢復
 * - 永久刪除：先確認密碼、再輸入自己的 @ID 二次確認；30 天反悔期，期間登入就自動取消
 *
 * Settings → account management (work package B): deactivate (hidden and signed out until the next login) and
 * delete (password, then typing your @username; 30-day grace period cancelled by logging in).
 */
public class AccountManageActivity extends SimplePageActivity {

    private final ProfileApi api = com.sportmap.app.common.network.ApiClient.create(ProfileApi.class);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("帳號管理");

        addSection(content, "暫時停用帳號");
        content.addView(Pages.note(this, "停用期間，你的個人頁、足跡和排行榜名次會對其他人隱藏，所有裝置都會登出。想回來時直接登入就會恢復，資料都還在。"));
        LinearLayout pause = Rows.card(this);
        Pages.actionRow(pause, "暫時停用帳號", R.color.text_primary, v -> deactivate()).setId(R.id.btn_deactivate);
        content.addView(pause);

        addSection(content, "刪除帳號");
        content.addView(Pages.notice(this, "刪除後 30 天內重新登入可以取消。30 天後，所有足跡、照片、徽章、好友與設定都會永久刪除，無法復原。"
                + "付款紀錄會依法去識別化保存。", false));
        content.addView(Pages.note(this, "刪除前，建議先到「資料與儲存」下載你的資料。"));
        LinearLayout delete = Rows.card(this);
        Pages.actionRow(delete, "下載我的資料", R.color.text_primary, v -> startActivity(new Intent(this, DataStorageActivity.class)));
        Pages.actionRow(delete, "永久刪除帳號", R.color.status_backfill_text, v -> delete()).setId(R.id.btn_delete_account);
        content.addView(delete);
    }

    private void deactivate() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Pages.confirm(this, "暫時停用帳號", "確定要停用嗎？所有裝置會立刻登出，再次登入就會恢復。", "停用", () ->
                Reauth.call(this, api::deactivate, this::leave));
    }

    // 二次確認：輸入自己的 @ID / Second confirmation: type your own @username
    private void delete() {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        String me = Session.username() == null ? "" : Session.username();
        Pages.prompt(this, "永久刪除帳號", "這個動作 30 天後無法復原。請輸入你的使用者名稱 @" + me + " 確認。", "@" + me,
                InputType.TYPE_CLASS_TEXT, null, "刪除帳號", typed -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("confirmUsername", typed);
                    Reauth.call(this, t -> api.deleteAccount(t, body), this::leave);
                });
    }

    private void leave(AccountStatus status) {
        String when = status.deletionScheduledAt == null ? "" : "\n預計刪除時間：" + Pages.dateTime(status.deletionScheduledAt);
        new MaterialAlertDialogBuilder(this)
                .setTitle("PENDING_DELETION".equals(status.status) ? "已申請刪除帳號" : "帳號已停用")
                .setMessage(status.message + when)
                .setCancelable(false)
                .setPositiveButton("好", (d, w) -> {
                    Session.clear();
                    Reauth.clear();
                    Intent intent = new Intent(this, WelcomeActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                })
                .show();
    }
}

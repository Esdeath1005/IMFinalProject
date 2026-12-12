package com.sportmap.app.trip;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.checkin.CheckInActivity;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.footprint.JournalActivity;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 畫面 28 行進中：安全分享與逾時提醒（工作包 I）。
 * 狀態：行進中 → 超過預計下山時間（30 分鐘倒數）→ 已通知緊急聯絡人 → 平安結束。
 *
 * 有 EXTRA_TRIP_ID（從「規劃行程」按出發）：狀態由後端決定（TripSafetyService 每分鐘檢查逾時），
 * 這裡每 20 秒重新讀一次；按鈕呼叫後端；「示範」按鈕呼叫 demo-skip 跳過等待，走的是同一套規則。
 * 沒有 EXTRA_TRIP_ID：純畫面示範，按鈕只在手機上切換狀態。
 * 已走距離、海拔、最後位置目前是示範資料（GPS 定位之後接）。
 *
 * Screen 28: on trip, safety sharing and overdue alerts (work package I).
 * States: active → overdue (30-minute countdown) → emergency contact notified → safely finished.
 * With EXTRA_TRIP_ID (from 出發 on the plan screen) the backend owns the status (TripSafetyService checks every
 * minute); this screen reloads every 20 seconds, buttons call the backend, and the 示範 buttons call demo-skip,
 * which uses the same rules. Without it the screen is a local demo. Distance walked, elevation and the last
 * position are still demo data until GPS is connected.
 */
public class TripLiveActivity extends BaseActivity {

    public enum Mode { ACTIVE, OVERDUE, NOTIFIED, SAFE }

    /** 後端的行程 id；沒給就是純畫面示範 / Backend trip id; without it the screen is a local demo */
    public static final String EXTRA_TRIP_ID = "trip_id";
    private static final long POLL_MS = 20_000;

    private static final int COUNTDOWN_SECONDS = 30 * 60;

    private Mode mode = Mode.ACTIVE;
    private boolean sos = false;
    private int secondsLeft = COUNTDOWN_SECONDS;
    private LinearLayout content;
    private TextView countdown;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private long tripId = -1;
    private boolean polling = false;
    // 畫面上的文字，預設是原型的示範內容，有後端行程時換掉 / Screen text; prototype demo values until a trip loads
    private String placeName = "合歡山主峰";
    private String backTime = TripPlanActivity.hhmm(TripPlanActivity.walkingMinutes(4.4, 312) + 30 + 5 * 60);
    private String remaining = "1 時 20 分";
    private String elapsed = "1:25";
    private String contact = "媽媽";
    private String backWord = "下山";   // 登山以外是「結束」/ 結束 (end) for non-hikes

    // 每 20 秒向後端重新讀一次狀態 / Reload the status from the backend every 20 seconds
    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            load();
            handler.postDelayed(this, POLL_MS);
        }
    };

    // 每秒倒數一次 / Tick once per second
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (mode == Mode.OVERDUE && secondsLeft > 0) {
                secondsLeft--;
                if (countdown != null) {
                    countdown.setText(format(secondsLeft));
                }
                handler.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_live);
        content = findViewById(R.id.live_content);
        tripId = getIntent().getLongExtra(EXTRA_TRIP_ID, -1);
        render();
        // 輪詢在 onStart 開始 / Polling starts in onStart
    }

    private boolean live() {
        return tripId > 0;
    }

    private void load() {
        api().getTrip(tripId).enqueue(callback());
    }

    private TripApi api() {
        return ApiClient.create(TripApi.class);
    }

    // 後端回傳行程後更新畫面 / Update the screen with the trip the backend returned
    private Callback<Trip> callback() {
        return new Callback<Trip>() {
            @Override
            public void onResponse(@NonNull Call<Trip> call, @NonNull Response<Trip> response) {
                if (isFinishing()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    apply(response.body());
                } else {
                    Toast.makeText(TripLiveActivity.this, "操作失敗（" + response.code() + "）", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<Trip> call, @NonNull Throwable t) {
                if (!isFinishing()) {
                    Toast.makeText(TripLiveActivity.this, "連不到後端，狀態可能不是最新的", Toast.LENGTH_SHORT).show();
                }
            }
        };
    }

    /** 套用後端的行程狀態（測試也會直接呼叫）/ Apply a trip from the backend (tests call it too) */
    public void apply(Trip t) {
        placeName = t.placeName != null ? t.placeName : t.title;
        backWord = "HIKE".equals(t.sportType) ? "下山" : "結束";
        backTime = t.returnAt != null && t.returnAt.length() >= 16 ? t.returnAt.substring(11, 16) : backTime;
        contact = t.contactName != null ? t.contactName : "緊急聯絡人";
        long left = Math.max(0, t.secondsUntilReturn);
        remaining = (left / 3600) + " 時 " + (left % 3600 / 60) + " 分";
        if (t.startAt != null && t.returnAt != null) {
            long planned = java.time.Duration.between(java.time.LocalDateTime.parse(t.startAt),
                    java.time.LocalDateTime.parse(t.returnAt)).getSeconds();
            long gone = Math.max(0, planned - t.secondsUntilReturn);
            elapsed = (gone / 3600) + ":" + String.format(Locale.US, "%02d", gone % 3600 / 60);
        }
        Mode next;
        switch (t.status == null ? "" : t.status) {
            case "OVERDUE": next = Mode.OVERDUE; break;
            case "NOTIFIED": next = Mode.NOTIFIED; break;
            case "DONE": next = Mode.SAFE; break;
            default: next = Mode.ACTIVE; break;
        }
        if (next == Mode.SAFE) {
            handler.removeCallbacks(poll);   // 結束了就不用再讀 / Nothing to poll once finished
            polling = false;
        }
        if (next == Mode.OVERDUE && t.secondsUntilNotify != null) {
            setMode(next, (int) Math.min(Integer.MAX_VALUE, t.secondsUntilNotify));
        } else if (next != mode || next == Mode.ACTIVE) {
            setMode(next, COUNTDOWN_SECONDS);
        }
    }

    // 按鈕：有後端行程就呼叫後端，沒有就只在畫面上切換 / Buttons call the backend for a real trip, else switch locally
    private void act(Call<Trip> call, Mode localNext) {
        if (live()) {
            call.enqueue(callback());
        } else {
            setMode(localNext);
        }
    }

    private void setMode(Mode newMode) {
        setMode(newMode, COUNTDOWN_SECONDS);
    }

    private void setMode(Mode newMode, int countdownSeconds) {
        mode = newMode;
        handler.removeCallbacks(tick);
        if (mode == Mode.OVERDUE) {
            secondsLeft = countdownSeconds;
            handler.postDelayed(tick, 1000);
        }
        TransitionManager.beginDelayedTransition(findViewById(R.id.live_root), new Fade().setDuration(180));
        render();
    }

    private static String format(int seconds) {
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    private void render() {
        // 分享狀態標籤 / Sharing status chip
        TextView status = findViewById(R.id.text_share_status);
        boolean sharing = mode != Mode.SAFE;
        status.setText(sharing ? "● 位置分享中" : "已停止分享");
        int bg = mode == Mode.ACTIVE ? R.color.forest : sharing ? R.color.status_emergency : R.color.text_secondary;
        status.setBackground(Ui.rounded(Ui.color(this, bg), Ui.dp(this, 16)));

        content.removeAllViews();
        countdown = null;
        switch (mode) {
            case ACTIVE: renderActive(); break;
            case OVERDUE: renderOverdue(); break;
            case NOTIFIED: renderNotified(); break;
            default: renderSafe(); break;
        }
    }

    private void renderActive() {
        TextView title = text("行進中 · " + placeName, 12, false, R.color.text_secondary);
        title.setId(R.id.text_live_title);
        content.addView(title);
        TextView ret = text("預計 " + backTime + " " + backWord + "，還有 " + remaining, 22, true, R.color.text_primary);
        ret.setId(R.id.text_live_return);
        content.addView(ret, wrap(2));
        LinearLayout stats = new LinearLayout(this);
        // 已走、海拔是示範資料，等 GPS / Walked and elevation are demo data until GPS is connected
        String[][] s = {{"已出發", elapsed}, {"已走", "2.6 km"}, {"海拔", "3,402 m"}};
        for (String[] item : s) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setBackgroundResource(R.drawable.bg_card);
            box.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            TextView l = text(item[0], 11, false, R.color.text_secondary);
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView v = text(item[1], 16, true, R.color.text_primary);
            v.setGravity(Gravity.CENTER_HORIZONTAL);
            box.addView(l);
            box.addView(v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            stats.addView(box, lp);
        }
        content.addView(stats, wrap(12));
        TextView info = text(contact + " 正在查看你的位置 · 最後更新 1 分鐘前\n小美、大熊 在你附近 50 m 內", 13, false, R.color.text_primary);
        info.setBackgroundResource(R.drawable.bg_card);
        info.setLineSpacing(Ui.dp(this, 4), 1f);
        int p = Ui.dp(this, 14);
        info.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
        content.addView(info, wrap(12));

        MaterialButton checkIn = primary("到達山頂，打卡", R.color.forest_dark);
        checkIn.setOnClickListener(v -> startActivity(new Intent(this, CheckInActivity.class)));
        content.addView(checkIn, buttonParams(12));
        LinearLayout row = new LinearLayout(this);
        MaterialButton safe = outlined("已平安" + backWord);
        safe.setOnClickListener(v -> act(live() ? api().safe(tripId) : null, Mode.SAFE));
        row.addView(safe, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        MaterialButton help = primary("緊急求救", R.color.status_emergency);
        help.setId(R.id.btn_sos);
        help.setOnClickListener(v -> {
            sos = true;
            act(live() ? api().sos(tripId) : null, Mode.NOTIFIED);
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f);
        hlp.setMarginStart(Ui.dp(this, 10));
        row.addView(help, hlp);
        content.addView(row, wrap(10));
        MaterialButton demo = demoButton("示範：模擬超過預計" + backWord + "時間");
        demo.setId(R.id.btn_demo_overdue);
        demo.setOnClickListener(v -> act(live() ? api().demoSkip(tripId) : null, Mode.OVERDUE));
        content.addView(demo, buttonParams(10));
    }

    private void renderOverdue() {
        LinearLayout alert = new LinearLayout(this);
        alert.setOrientation(LinearLayout.VERTICAL);
        alert.setBackground(Ui.rounded(Ui.color(this, R.color.status_backfill_bg), Ui.dp(this, 16)));
        int p = Ui.dp(this, 16);
        alert.setPadding(p, p, p, p);
        alert.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        alert.addView(text("已超過預計" + backWord + "時間 " + backTime, 13, true, R.color.status_backfill_text));
        alert.addView(text("你還好嗎？", 22, true, R.color.status_backfill_text), wrap(4));
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(text("如果 ", 14, false, R.color.status_backfill_text));
        countdown = text(format(secondsLeft), 18, true, R.color.status_backfill_text);
        countdown.setId(R.id.text_countdown);
        line.addView(countdown);
        line.addView(text(" 內沒有回應，", 14, false, R.color.status_backfill_text));
        alert.addView(line, wrap(6));
        alert.addView(text("會通知緊急聯絡人 " + contact + "。", 14, false, R.color.status_backfill_text));
        content.addView(alert);

        MaterialButton fine = primary("我很平安，結束行程", R.color.forest_dark);
        fine.setOnClickListener(v -> act(live() ? api().safe(tripId) : null, Mode.SAFE));
        content.addView(fine, buttonParams(12));
        MaterialButton extend = outlined("還在路上，延長 30 分鐘");
        extend.setOnClickListener(v -> act(live() ? api().extend(tripId) : null, Mode.ACTIVE));
        content.addView(extend, buttonParams(10));
        MaterialButton help = primary("我需要幫助", R.color.status_emergency);
        help.setOnClickListener(v -> {
            sos = true;
            act(live() ? api().sos(tripId) : null, Mode.NOTIFIED);
        });
        content.addView(help, buttonParams(10));
        MaterialButton demo = demoButton("示範：跳到 30 分鐘後");
        demo.setId(R.id.btn_demo_timeout);
        demo.setOnClickListener(v -> {
            sos = false;
            act(live() ? api().demoSkip(tripId) : null, Mode.NOTIFIED);
        });
        content.addView(demo, buttonParams(10));
    }

    private void renderNotified() {
        LinearLayout alert = new LinearLayout(this);
        alert.setOrientation(LinearLayout.VERTICAL);
        alert.setBackground(Ui.rounded(Ui.color(this, R.color.status_emergency), Ui.dp(this, 16)));
        int p = Ui.dp(this, 16);
        alert.setPadding(p, p, p, p);
        alert.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        alert.addView(text(sos ? "你按下了緊急求救" : "30 分鐘內沒有回應", 13, true, R.color.text_on_dark));
        TextView title = text("已通知 " + contact, 20, true, R.color.text_on_dark);
        title.setId(R.id.text_notified);
        alert.addView(title, wrap(4));
        // 位置是示範資料，等 GPS / The position is demo data until GPS is connected
        TextView detail = text("傳送了最後位置 24.1425, 121.2710（08:47），並持續每 5 分鐘更新。", 14, false, R.color.text_on_dark);
        detail.setLineSpacing(Ui.dp(this, 3), 1f);
        alert.addView(detail, wrap(6));
        content.addView(alert);
        TextView rescue = text("山區救援請撥 119（手機沒訊號時可撥 112）\n最近的登山口：松雪樓，距離約 1.2 km", 13, false, R.color.text_primary);
        rescue.setBackgroundResource(R.drawable.bg_card);
        rescue.setLineSpacing(Ui.dp(this, 4), 1f);
        rescue.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        content.addView(rescue, wrap(12));
        MaterialButton safe = primary("我已平安，通知 " + contact, R.color.forest_dark);
        safe.setOnClickListener(v -> act(live() ? api().safe(tripId) : null, Mode.SAFE));
        content.addView(safe, buttonParams(12));
    }

    private void renderSafe() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(0, Ui.dp(this, 10), 0, 0);
        ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check);
        check.setBackgroundResource(R.drawable.bg_circle);
        Ui.tint(check, R.color.forest_dark);
        int p = Ui.dp(this, 18);
        check.setPadding(p, p, p, p);
        col.addView(check, new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72)));
        TextView title = text("行程結束，平安" + backWord, 22, true, R.color.text_primary);
        title.setId(R.id.text_trip_done);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(title, wrap(12));
        TextView sub = text("已停止分享位置，並通知 " + contact + " 你已平安。", 14, false, R.color.text_secondary);
        sub.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(sub, wrap(6));
        content.addView(col);
        MaterialButton journal = primary("寫這次的日誌", R.color.forest_dark);
        journal.setOnClickListener(v -> startActivity(new Intent(this, JournalActivity.class)));
        content.addView(journal, buttonParams(18));
        // 真的行程結束就回我的行程；純示範可以重來 / A real trip goes back to my trips; the local demo can restart
        TextView again = text(live() ? "回到我的行程" : "重新示範", 14, true, R.color.forest);
        again.setGravity(Gravity.CENTER);
        again.setMinHeight(Ui.dp(this, 44));
        again.setOnClickListener(v -> {
            if (live()) {
                finish();
                return;
            }
            sos = false;
            setMode(Mode.ACTIVE);
        });
        content.addView(again, wrap(6));
    }

    // ===== 小工具 / Helpers =====

    private TextView text(String s, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(this, colorRes));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private LinearLayout.LayoutParams wrap(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        return lp;
    }

    private LinearLayout.LayoutParams buttonParams(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        lp.topMargin = Ui.dp(this, topDp);
        return lp;
    }

    private MaterialButton primary(String label, int colorRes) {
        MaterialButton b = (MaterialButton) getLayoutInflater().inflate(R.layout.item_primary_button, content, false);
        b.setText(label);
        b.setTextSize(15);
        b.setBackgroundTintList(ColorStateList.valueOf(Ui.color(this, colorRes)));
        return b;
    }

    private MaterialButton outlined(String label) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setTextSize(15);
        b.setTextColor(Ui.color(this, R.color.forest));
        b.setStrokeColorResource(R.color.forest);
        b.setCornerRadius(Ui.dp(this, 26));
        return b;
    }

    // 示範用按鈕（虛線框）/ Demo-only button (dashed look)
    private MaterialButton demoButton(String label) {
        MaterialButton b = outlined(label);
        b.setTextSize(13);
        b.setStrokeColorResource(R.color.moss);
        return b;
    }

    /** 測試用 / For tests */
    public Mode getMode() {
        return mode;
    }

    // 畫面不在前景就不輪詢，回來時立刻更新一次 / Stop polling in the background; refresh at once on return
    @Override
    protected void onStart() {
        super.onStart();
        if (live() && mode != Mode.SAFE) {
            handler.removeCallbacks(poll);
            handler.post(poll);
            polling = true;
        }
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(poll);
        polling = false;
        super.onStop();
    }

    /** 測試用：是否正在輪詢 / For tests: whether polling is scheduled */
    public boolean isPolling() {
        return polling;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(poll);
        super.onDestroy();
    }
}

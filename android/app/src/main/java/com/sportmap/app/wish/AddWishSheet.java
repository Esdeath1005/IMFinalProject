package com.sportmap.app.wish;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.network.PlaceApi;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.trip.TripPlanActivity;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 新增願望的選單：搜尋地點、選月份（可以不選）、加入。
 * The "add a wish" sheet: search for a place, pick a month (optional), add.
 */
class AddWishSheet {

    interface OnAdded {
        void onAdded(WishApi.Wish wish);
    }

    // 測試時可以換成假的 / Replaced with a fake in tests
    @VisibleForTesting
    static PlaceApi placeApi = ApiClient.create(PlaceApi.class);

    private final Context context;
    private final int year;
    private final Set<String> taken;     // 這一年已經有的地點 / Places already wished for this year
    private final LocalDate today;
    private final OnAdded onAdded;
    private final BottomSheetDialog dialog;
    private final View root;
    private final EditText search;
    private final MaterialButton submit;

    @Nullable
    private List<Place> places;          // null = 還在讀 / null while loading
    @Nullable
    private Place picked;
    private int month;                   // 0 = 不選 / 0 = none
    private boolean sending;

    AddWishSheet(Context context, int year, int month, Set<String> taken, LocalDate today, OnAdded onAdded) {
        this.context = context;
        this.year = year;
        this.month = month;
        this.taken = taken;
        this.today = today;
        this.onAdded = onAdded;
        dialog = new BottomSheetDialog(context);
        root = LayoutInflater.from(context).inflate(R.layout.sheet_add_wish, null, false);
        search = root.findViewById(R.id.input_wish_search);
        submit = root.findViewById(R.id.btn_wish_submit);
    }

    void show() {
        ((TextView) root.findViewById(R.id.text_wish_month_question))
                .setText("想在 " + year + " 年的哪個月去？可以先不選。");
        // 清單佔畫面 36% 高，月份和按鈕才放得下 / The list takes 36% of the screen, leaving room for the months and the button
        View scroll = root.findViewById(R.id.scroll_wish_places);
        scroll.getLayoutParams().height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.36f);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                renderPlaces();
            }
        });
        submit.setOnClickListener(v -> send());
        renderPlaces();
        renderMonths();
        renderSubmit();

        dialog.setContentView(root);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.show();
        loadPlaces();
    }

    private void loadPlaces() {
        placeApi.listPlaces().enqueue(new Callback<List<Place>>() {
            @Override
            public void onResponse(@NonNull Call<List<Place>> call, @NonNull Response<List<Place>> response) {
                places = response.isSuccessful() && response.body() != null ? response.body() : DemoData.places();
                renderPlaces();
            }

            // 連不到後端：先列示範地點，按加入時會說明連不到 / Unreachable: list the demo places; adding then explains the failure
            @Override
            public void onFailure(@NonNull Call<List<Place>> call, @NonNull Throwable t) {
                places = DemoData.places();
                renderPlaces();
            }
        });
    }

    private void renderPlaces() {
        LinearLayout list = root.findViewById(R.id.list_wish_places);
        list.removeAllViews();
        if (places == null) {
            list.addView(message("正在讀取地點…"));
            return;
        }
        List<Place> found = TripPlanActivity.filterPlaces(places, search.getText().toString(), null);
        for (Place p : found) {
            list.addView(placeRow(p));
        }
        if (found.isEmpty()) {
            list.addView(message("找不到符合的地點"));
        }
    }

    private View placeRow(Place p) {
        boolean has = taken.contains(p.name);
        boolean on = picked != null && picked.id == p.id;
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(8), dp(6), dp(8), dp(6));
        row.setSelected(on);
        row.setEnabled(!has);
        row.setAlpha(has ? 0.5f : 1f);
        if (on) {
            row.setBackground(Ui.rounded(Ui.color(context, R.color.sage), dp(12)));
        }
        View dot = new View(context);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(p.sportType));
        row.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        String sub = p.county + " · " + Sports.label(p.sportType) + (has ? " · 這一年已經有了" : "");
        texts.addView(line(p.name, 15, on, R.color.text_primary));
        texts.addView(line(sub, 12, false, R.color.text_secondary));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setContentDescription(p.name + "，" + sub);
        if (!has) {
            row.setOnClickListener(v -> {
                picked = p;
                // 收起鍵盤，才看得到月份和加入按鈕 / Hide the keyboard so the months and the button are visible
                search.clearFocus();
                InputMethodManager keyboard = context.getSystemService(InputMethodManager.class);
                keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
                renderPlaces();
                renderSubmit();
            });
        }
        return row;
    }

    // 6 欄 2 列；已經過去的月份不能選，再點一次選中的月份會取消
    // Two rows of six; past months are disabled and tapping the chosen month clears it
    private void renderMonths() {
        LinearLayout grid = root.findViewById(R.id.grid_wish_add_months);
        grid.removeAllViews();
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(context);
            for (int c = 0; c < 6; c++) {
                int m = r * 6 + c + 1;
                boolean on = month == m;
                boolean past = WishlistFragment.isPast(year, m, today);
                TextView pill = line(m + " 月", 13, on, on ? R.color.text_on_dark : R.color.text_primary);
                pill.setGravity(Gravity.CENTER);
                GradientDrawable bg = Ui.rounded(Ui.color(context, on ? R.color.forest_dark : R.color.surface), dp(18));
                bg.setStroke(dp(1), Ui.color(context, on ? R.color.forest_dark : R.color.border));
                pill.setBackground(bg);
                pill.setSelected(on);
                pill.setEnabled(!past);
                pill.setAlpha(past ? 0.4f : 1f);
                if (!past) {
                    pill.setOnClickListener(v -> {
                        month = month == m ? 0 : m;
                        renderMonths();
                    });
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
                lp.topMargin = dp(6);
                lp.setMarginStart(c == 0 ? 0 : dp(6));
                row.addView(pill, lp);
            }
            grid.addView(row);
        }
    }

    private void renderSubmit() {
        boolean ready = picked != null && !sending;
        submit.setEnabled(ready);
        // 主要按鈕的樣式沒有停用色，所以自己換 / The primary button style has no disabled color, so set it here
        Ui.tintBackground(submit, ready ? R.color.forest_dark : R.color.text_secondary);
        submit.setText(sending ? "加入中…" : picked == null ? "先選一個地點" : "加入「" + picked.name + "」");
    }

    private void send() {
        if (picked == null || sending) {
            return;
        }
        sending = true;
        renderSubmit();
        WishApi.CreateRequest request = new WishApi.CreateRequest();
        request.placeId = picked.id;
        request.targetYear = year;
        request.targetMonth = month == 0 ? null : month;
        WishlistFragment.api.create(request).enqueue(new Callback<WishApi.Wish>() {
            @Override
            public void onResponse(@NonNull Call<WishApi.Wish> call, @NonNull Response<WishApi.Wish> response) {
                if (response.isSuccessful() && response.body() != null) {
                    dialog.dismiss();
                    onAdded.onAdded(response.body());
                } else {
                    failed(ApiError.from(response).message);
                }
            }

            @Override
            public void onFailure(@NonNull Call<WishApi.Wish> call, @NonNull Throwable t) {
                failed(ApiError.network().message);
            }
        });
    }

    // 選單留著，選好的地點不會不見 / Keep the sheet open with the choices intact
    private void failed(String reason) {
        sending = false;
        renderSubmit();
        Toast.makeText(context, reason, Toast.LENGTH_LONG).show();
    }

    private View message(String text) {
        TextView t = line(text, 14, false, R.color.text_secondary);
        t.setPadding(0, dp(16), 0, 0);
        return t;
    }

    private TextView line(String text, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(sp);
        t.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setTextColor(Ui.color(context, colorRes));
        return t;
    }

    private int dp(int value) {
        return Ui.dp(context, value);
    }
}

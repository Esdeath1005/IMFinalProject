package com.sportmap.app.map;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.ApiError;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.BaseActivity;
import com.sportmap.app.common.ui.Ui;

import java.time.LocalDate;

/**
 * 地點詳情的「加入願望」按鈕與選年月的下拉選單。只有後端真的存好才會變成「願望 2027/1」。
 * The wish button on the place detail screen and its year/month sheet. The button turns into 願望 2027/1 only after the
 * backend has really saved the wish.
 */
final class WishSheet {

    private final BaseActivity activity;
    private final MaterialButton button;
    private final long placeId;
    private final String placeName;
    private final WishApi api = ApiClient.create(WishApi.class);
    @Nullable
    private WishApi.Wish wish;
    private int year;
    @Nullable
    private Integer month;

    WishSheet(BaseActivity activity, MaterialButton button, long placeId, String placeName) {
        this.activity = activity;
        this.button = button;
        this.placeId = placeId;
        this.placeName = placeName;
        button.setOnClickListener(v -> {
            if (wish != null) {
                askRemove();
            } else {
                open();
            }
        });
    }

    /** 查今年和明年有沒有這個地點的願望；查不到就維持「加入願望」/ Look for a wish for this place this year and next */
    void load() {
        int now = LocalDate.now().getYear();
        for (int y = now; y <= now + 1; y++) {
            Api.call(api.year(y), activity, body -> {
                if (body == null || body.wishes == null || wish != null) {
                    return;
                }
                for (WishApi.Wish w : body.wishes) {
                    if (w.placeId == placeId && w.fulfilledAt == null) {
                        show(w);
                        return;
                    }
                }
            }, e -> { });
        }
    }

    private void show(@Nullable WishApi.Wish w) {
        wish = w;
        button.setText(w == null ? "加入願望" : "願望 " + w.targetYear + (w.targetMonth != null ? "/" + w.targetMonth : ""));
        button.setIconResource(w == null ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_filled);
    }

    private void open() {
        if (placeId <= 0 || !Session.isSignedIn()) {
            toast(placeId <= 0 ? "找不到這個地點，沒辦法加入願望" : "登入並連上後端後，才能加入願望清單");
            return;
        }
        LocalDate today = LocalDate.now();
        year = today.getYear();
        month = today.getMonthValue();

        BottomSheetDialog sheet = new BottomSheetDialog(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Ui.color(activity, R.color.background));
        int pad = Ui.dp(activity, 20);
        box.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(activity);
        title.setText("想什麼時候去" + placeName + "？");
        title.setTextAppearance(R.style.TextAppearance_SportMap_Section);
        title.setTextSize(18);
        box.addView(title);

        ChipGroup years = group(R.id.chips_wish_year);
        ChipGroup months = group(R.id.chips_wish_month);
        MaterialButton save = (MaterialButton) LayoutInflater.from(activity).inflate(R.layout.item_primary_button, box, false);
        save.setId(R.id.btn_save_wish);
        for (int y = today.getYear(); y <= today.getYear() + 1; y++) {
            int value = y;
            Chip chip = chip(years, y + " 年", y == year);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    year = value;
                    fillMonths(months, today, save);
                }
            });
        }
        years.setSelectionRequired(true);
        fillMonths(months, today, save);
        box.addView(years, spaced(12));
        TextView hint = new TextView(activity);
        hint.setText("月份可以不選，之後再排。");
        hint.setTextAppearance(R.style.TextAppearance_SportMap_Secondary);
        box.addView(hint, spaced(8));
        box.addView(months, spaced(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 50));
        lp.topMargin = Ui.dp(activity, 16);
        box.addView(save, lp);
        save.setOnClickListener(v -> add(sheet, save));
        sheet.setContentView(box);
        sheet.getBehavior().setSkipCollapsed(true);
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        sheet.show();
    }

    // 今年只列還沒過的月份 / This year lists only the months that are not over
    private void fillMonths(ChipGroup months, LocalDate today, MaterialButton save) {
        months.removeAllViews();
        int first = year == today.getYear() ? today.getMonthValue() : 1;
        if (month != null && month < first) {
            month = null;
        }
        for (int m = first; m <= 12; m++) {
            int value = m;
            Chip chip = chip(months, m + " 月", month != null && month == m);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    month = value;
                } else if (month != null && month == value) {
                    month = null;   // 再點一次取消月份 / Tapping again clears the month
                }
                label(save);
            });
        }
        label(save);
    }

    private void label(MaterialButton save) {
        save.setText("加入 " + year + " 年" + (month != null ? " " + month + " 月" : "") + "的願望");
    }

    private void add(BottomSheetDialog sheet, MaterialButton save) {
        save.setEnabled(false);
        WishApi.Request request = new WishApi.Request(placeId, year, month);
        Api.call(api.add(request), activity, saved -> {
            sheet.dismiss();
            if (saved == null) {
                load();
            } else {
                show(saved);
            }
            toast("已加入願望清單");
        }, e -> {
            save.setEnabled(true);
            toast(problem(e));
        });
    }

    private void askRemove() {
        new MaterialAlertDialogBuilder(activity)
                .setTitle("移除這個願望？")
                .setMessage(placeName + "會從你的願望清單移除。")
                .setNegativeButton("取消", null)
                .setPositiveButton("移除", (d, which) -> Api.call(api.remove(wish.id), activity, ok -> {
                    show(null);
                    toast("已移除願望");
                }, e -> toast(problem(e))))
                .show();
    }

    // 404 = 第 3 份的後端還沒做好 / 404 = share 3's backend is not built yet
    static String problem(ApiError e) {
        return e.status == 404 ? "願望清單還沒開放，這次沒有存起來" : e.message;
    }

    private ChipGroup group(int id) {
        ChipGroup g = new ChipGroup(activity);
        g.setId(id);
        g.setSingleSelection(true);
        g.setChipSpacingHorizontal(Ui.dp(activity, 8));
        return g;
    }

    private Chip chip(ChipGroup group, String label, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(activity).inflate(R.layout.item_chip, group, false);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setGravity(Gravity.CENTER);
        group.addView(chip);
        chip.setChecked(checked);
        return chip;
    }

    private LinearLayout.LayoutParams spaced(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(activity, topDp);
        return lp;
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }
}

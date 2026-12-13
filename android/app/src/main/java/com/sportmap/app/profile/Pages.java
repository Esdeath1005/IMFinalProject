package com.sportmap.app.profile;

import android.app.Activity;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.Ui;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 設定頁共用的小元件：可點的列、選項列、對話框、「已更新」提示、時間格式。風格和隱私、通知頁一致。
 * Shared pieces for settings screens: tappable rows, option rows, dialogs, the "updated" toast and time formats.
 * Same look as the privacy and notification screens.
 */
public final class Pages {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /** 對話框按「確定」/ Dialog confirmed */
    public interface OnText {
        void onText(String text);
    }

    private Pages() {
    }

    /**
     * 卡片裡加一列「標題＋右邊的值＋箭頭」，回傳顯示值的 TextView（之後可以更新）。
     * Adds a "title, value, chevron" row to a card; returns the value TextView for later updates.
     */
    public static TextView navRow(LinearLayout card, int iconRes, String title, String value, View.OnClickListener onClick) {
        Context c = card.getContext();
        if (card.getChildCount() > 0) {
            Rows.addDivider(card);
        }
        View row = LayoutInflater.from(c).inflate(R.layout.item_nav_row, card, false);
        ImageView icon = row.findViewById(R.id.image_icon);
        if (iconRes == 0) {
            icon.setVisibility(View.GONE);
        } else {
            icon.setImageResource(iconRes);
        }
        ((TextView) row.findViewById(R.id.text_label)).setText(title);
        TextView status = row.findViewById(R.id.text_status);
        status.setText(value == null ? "" : value);
        row.setOnClickListener(onClick);
        row.setContentDescription(title);
        card.addView(row);
        return status;
    }

    /** 兩行的導覽列：標題＋下方灰色說明 / A two-line nav row: title with a grey subtitle below */
    public static View navRowTwoLine(LinearLayout card, int iconRes, String title, String subtitle, View.OnClickListener onClick) {
        TextView status = navRow(card, iconRes, title, "", onClick);
        View row = (View) status.getParent();
        TextView label = row.findViewById(R.id.text_label);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(title);
        if (subtitle != null && !subtitle.isEmpty()) {
            int start = sb.length() + 1;
            sb.append("\n").append(subtitle);
            sb.setSpan(new android.text.style.AbsoluteSizeSpan(12, true), start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.color(card.getContext(), R.color.text_secondary)),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        label.setText(sb);
        label.setLineSpacing(Ui.dp(card.getContext(), 2), 1f);
        row.setPadding(row.getPaddingLeft(), Ui.dp(card.getContext(), 8), row.getPaddingRight(), Ui.dp(card.getContext(), 8));
        return row;
    }

    /** 卡片裡一列只有文字的動作（例如「登出所有裝置」）/ A text-only action row */
    public static TextView actionRow(LinearLayout card, String label, int colorRes, View.OnClickListener onClick) {
        Context c = card.getContext();
        if (card.getChildCount() > 0) {
            Rows.addDivider(card);
        }
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(15);
        t.setTextColor(Ui.color(c, colorRes));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(Ui.dp(c, 50));
        t.setBackgroundResource(android.R.drawable.list_selector_background);
        t.setOnClickListener(onClick);
        card.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    /** 卡片裡一列「標題＋說明＋多選一切換」/ A "title, description, segmented choice" row */
    public static SegmentGroup segmentRow(LinearLayout card, String title, String desc, String[] labels, int initial,
                                          SegmentGroup.OnChangeListener listener) {
        Context c = card.getContext();
        if (card.getChildCount() > 0) {
            Rows.addDivider(card);
        }
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        box.addView(label(c, title, 15, R.color.text_primary));
        if (desc != null && !desc.isEmpty()) {
            TextView d = label(c, desc, 12, R.color.text_secondary);
            d.setPadding(0, Ui.dp(c, 2), 0, 0);
            box.addView(d);
        }
        LinearLayout segment = new LinearLayout(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        box.addView(segment, lp);
        SegmentGroup group = new SegmentGroup(segment, labels, Math.max(0, initial), listener);
        card.addView(box);
        return group;
    }

    /** 說明文字 / Helper text */
    public static TextView note(Context c, String s) {
        TextView t = label(c, s, 12, R.color.text_secondary);
        t.setLineSpacing(Ui.dp(c, 2), 1f);
        t.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4), 0);
        return t;
    }

    /** 提示框（綠色＝好消息，褐色＝注意）/ A notice box: green for good news, clay for warnings */
    public static TextView notice(Context c, String s, boolean good) {
        TextView t = label(c, s, 13, good ? R.color.status_verified_text : R.color.status_backfill_text);
        t.setBackgroundResource(good ? R.drawable.bg_note_verified : R.drawable.bg_note_backfill);
        int p = Ui.dp(c, 12);
        t.setPadding(p, Ui.dp(c, 10), p, Ui.dp(c, 10));
        t.setLineSpacing(Ui.dp(c, 2), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 12);
        t.setLayoutParams(lp);
        return t;
    }

    public static TextView label(Context c, String s, int sp, int colorRes) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(c, colorRes));
        return t;
    }

    /** 每次改設定都跳「已更新」/ Shown after every saved change */
    public static void saved(Context c) {
        Toast.makeText(c, "已更新", Toast.LENGTH_SHORT).show();
    }

    /**
     * 沒登入（訪客或離線示範模式）時提示並回傳 false。
     * Returns false with a message when nobody is signed in (guest or offline demo).
     */
    public static boolean requireSignIn(Context c) {
        if (Session.isSignedIn()) {
            return true;
        }
        Toast.makeText(c, Session.isOfflineDemo() ? "離線示範模式不會存檔，請連上後端再登入" : "請先登入", Toast.LENGTH_SHORT).show();
        return false;
    }

    // ===== 對話框 / Dialogs =====

    /** 輸入一行文字的對話框 / A one-line input dialog */
    public static void prompt(Activity a, String title, String message, String hint, int inputType, String prefill,
                              String okLabel, OnText onOk) {
        TextInputLayout layout = new TextInputLayout(a, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        if (prefill != null) {
            edit.setText(prefill);
        }
        layout.addView(edit);
        if ((inputType & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0) {
            layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        }
        FrameLayout wrap = new FrameLayout(a);
        int p = Ui.dp(a, 20);
        wrap.setPadding(p, Ui.dp(a, 8), p, 0);
        wrap.addView(layout);
        new MaterialAlertDialogBuilder(a)
                .setTitle(title)
                .setMessage(message)
                .setView(wrap)
                .setNegativeButton("取消", null)
                .setPositiveButton(okLabel, (d, w) -> {
                    CharSequence s = edit.getText();
                    onOk.onText(s == null ? "" : s.toString().trim());
                })
                .show();
    }

    /** 確認對話框 / A confirmation dialog */
    public static void confirm(Activity a, String title, String message, String okLabel, Runnable onOk) {
        new MaterialAlertDialogBuilder(a)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton(okLabel, (d, w) -> onOk.run())
                .show();
    }

    // ===== 時間 / Times =====

    /** ISO 時間 → 2026/12/13 04:30（手機時區）/ ISO time to a local date-time */
    public static String dateTime(String iso) {
        Instant t = parse(iso);
        return t == null ? "" : DATE_TIME.format(t.atZone(ZoneId.systemDefault()));
    }

    public static String date(String iso) {
        Instant t = parse(iso);
        return t == null ? "" : DATE.format(t.atZone(ZoneId.systemDefault()));
    }

    /** 剛剛、5 分鐘前、3 小時前、2 天前、或日期 / "just now", "5 min ago", … or a date */
    public static String ago(String iso) {
        Instant t = parse(iso);
        if (t == null) {
            return "";
        }
        long minutes = Duration.between(t, Instant.now()).toMinutes();
        if (minutes < 1) {
            return "剛剛";
        }
        if (minutes < 60) {
            return minutes + " 分鐘前";
        }
        if (minutes < 60 * 24) {
            return (minutes / 60) + " 小時前";
        }
        if (minutes < 60 * 24 * 7) {
            return (minutes / 60 / 24) + " 天前";
        }
        return date(iso);
    }

    private static Instant parse(String iso) {
        if (iso == null || iso.isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(iso);
        } catch (RuntimeException e) {
            try {
                return java.time.OffsetDateTime.parse(iso).toInstant();
            } catch (RuntimeException e2) {
                return null;
            }
        }
    }
}

package com.sportmap.app.goal;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sportmap.app.R;
import com.sportmap.app.common.ui.Ui;

/** 兩個主題包畫面共用的元件 / Views shared by the two pack screens */
final class PackUi {

    // 找元件用的標籤（測試會用到）/ Tags for finding views (used by tests)
    static final String TAG_DEMO = "pack_demo";

    private PackUi() {
    }

    /**
     * 圖示代碼 → 圖。先找共用圖示，再找 drawable/ic_pack_代碼，都沒有就用星星。
     * 組員要新圖示時，加一個 ic_pack_代碼.xml 就會自動用到。
     *
     * Icon key to drawable: a shared icon, then drawable/ic_pack_key, else a star. Adding ic_pack_key.xml is
     * all a teammate needs to do for a new icon.
     */
    static int icon(Context c, String key) {
        if (key == null) {
            return R.drawable.ic_star;
        }
        switch (key) {
            case "pin": return R.drawable.ic_pin_outline;
            case "mountain": return R.drawable.ic_mountain;
            case "snow": return R.drawable.ic_snow;
            case "moon": return R.drawable.ic_moon;
            case "bike": return R.drawable.ic_bike;
            case "wave": return R.drawable.ic_wave;
            case "sun": return R.drawable.ic_sun;
            case "run": return R.drawable.ic_run;
            case "flag": return R.drawable.ic_flag;
            case "target": return R.drawable.ic_target;
            case "route": return R.drawable.ic_route;
            case "star": return R.drawable.ic_star;
            default:
                int id = c.getResources().getIdentifier("ic_pack_" + key, "drawable", c.getPackageName());
                return id == 0 ? R.drawable.ic_star : id;
        }
    }

    /** 圓角方塊裡的圖示 / An icon in a rounded square */
    static ImageView iconBox(Context c, String key, int sizeDp, int fillColor, int inkRes) {
        ImageView image = new ImageView(c);
        image.setImageResource(icon(c, key));
        Ui.tint(image, inkRes);
        image.setBackground(Ui.rounded(fillColor, Ui.dp(c, sizeDp >= 56 ? 16 : 12)));
        int p = Ui.dp(c, sizeDp >= 56 ? 13 : 10);
        image.setPadding(p, p, p, p);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return image;
    }

    /** 進度條 / A progress bar */
    static LinearLayout bar(Context c, int current, int target, int heightDp, int trackColor, int fillColor) {
        float done = target <= 0 ? 0 : Math.max(0, Math.min(1f, current / (float) target));
        LinearLayout track = new LinearLayout(c);
        track.setBackground(Ui.rounded(trackColor, Ui.dp(c, heightDp / 2f)));
        View fill = new View(c);
        fill.setBackground(Ui.rounded(fillColor, Ui.dp(c, heightDp / 2f)));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, done));
        track.addView(new View(c), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1 - done));
        track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return track;
    }

    static TextView text(Context c, String s, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(c, colorRes));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    /** 標題列右邊的「示範資料」/ The 示範資料 label at the right of the header */
    static void showDemoTag(Activity a, boolean demo) {
        LinearLayout header = (LinearLayout) a.findViewById(R.id.text_page_title).getParent();
        View tag = header.findViewWithTag(TAG_DEMO);
        if (tag == null) {
            TextView t = text(a, "示範資料", 12, false, R.color.text_secondary);
            t.setTag(TAG_DEMO);
            t.setPadding(0, 0, Ui.dp(a, 8), 0);
            header.addView(t);
            tag = t;
        }
        tag.setVisibility(demo ? View.VISIBLE : View.GONE);
    }
}

package com.sportmap.app.profile;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.sportmap.app.common.demo.DemoData;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Ui;

/**
 * 頭像：有照片就顯示圓形照片，沒有就用原本的「彩色圓底＋名字第一個字」。
 * Avatar: a round photo when there is one, otherwise the usual colored circle with the first character.
 */
public final class Avatars {

    private Avatars() {
    }

    public static View create(Context c, String name, String avatarUrl, int sizeDp, int ringColor) {
        String shown = name == null || name.isEmpty() ? "我" : name;
        String url = ApiClient.fileUrl(avatarUrl);
        if (url == null) {
            return Ui.avatar(c, shown, DemoData.avatarColor("我"), sizeDp, ringColor);
        }
        ImageView image = new ImageView(c);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(DemoData.avatarColor("我"));
        if (ringColor != 0) {
            bg.setStroke(Ui.dp(c, 3), ringColor);
            int p = Ui.dp(c, 3);
            image.setPadding(p, p, p, p);
        }
        image.setBackground(bg);
        image.setContentDescription(shown + " 的頭像");
        int size = Ui.dp(c, sizeDp);
        image.setLayoutParams(new ViewGroup.LayoutParams(size, size));
        Glide.with(c).load(url).circleCrop().into(image);
        return image;
    }
}

package com.sportmap.app.postcard;

import android.graphics.Canvas;
import android.graphics.Paint;

import androidx.core.graphics.PathParser;

/**
 * 示範明信片正面的插畫，路徑和顏色照原型（334×220）。只給示範資料用，真的明信片用照片。
 * The front art of demo postcards, with the prototype's paths and colors (334×220). Real postcards use a photo.
 */
final class PostcardScenes {

    // 天空、遠景、雪、中景、近景 / Sky, far, snow, middle, near
    private static final String[][] XUESHAN = {
            {"#E9CFB4", null}, {"#8C8794", "M0 160 60 112l40 14 74-98 80 104 30-18 50 46v60H0z"},
            {"#FFFDF8", "M174 28l-34 45 19-7 14 12 15-13 21 9z"},
            {"#5D7467", "M0 180 70 140l70 30 90-46 104 52v44H0z"}, {"#1F3B26", "M0 204 90 172l80 28 94-24 70 20v24H0z"}};
    private static final String[][] LIUQIU = {
            {"#CFE3EC", null}, {"#6FA3C4", "M0 110h334v110H0z"}, {"#FFFDF8", "M236 110q10-34 44-36 30 4 42 36z"},
            {"#2F6DA8", "M0 142q28-12 56 0t56 0 56 0 56 0 56 0 54 0v78H0z"}, {"#E3D3AE", "M0 196q90-30 190-8t144-14v46H0z"}};
    private static final String[][] HEHUAN = {
            {"#B9D0DC", null}, {"#8FA5A8", "M0 140 70 70l45 40 62-72 66 74 42-34 49 50v92H0z"},
            {"#FFFDF8", "M177 38l-31 36 17-5 13 9 12-10 21 6z"},
            {"#DDE6E4", "M0 172 80 128l74 28 96-40 84 38v66H0z"}, {"#2F5D3A", "M0 206 74 178l88 20 92-30 80 24v28H0z"}};

    private PostcardScenes() {
    }

    static void draw(Canvas canvas, String scene, Paint paint) {
        String[][] layers = "xueshan".equals(scene) ? XUESHAN : "liuqiu".equals(scene) ? LIUQIU : HEHUAN;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(android.graphics.Color.parseColor(layers[0][0]));
        canvas.drawRect(0, 0, 334, 220, paint);
        paint.setColor(0xE6FFFDF8);
        canvas.drawCircle(258, 50, 19, paint);
        for (int i = 1; i < layers.length; i++) {
            paint.setColor(android.graphics.Color.parseColor(layers[i][0]));
            canvas.drawPath(PathParser.createPathFromPathData(layers[i][1]), paint);
        }
    }
}

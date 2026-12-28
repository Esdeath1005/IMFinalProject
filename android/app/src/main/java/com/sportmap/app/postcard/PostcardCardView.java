package com.sportmap.app.postcard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.PathParser;

import com.sportmap.app.R;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;

/**
 * 一張明信片：正面是照片，背面是文字、郵票、郵戳和收寄件人。照原型的 350×236 畫，再放大到畫面寬度。
 * A postcard: the photo on the front; message, stamp, postmark and names on the back. Drawn on the prototype's 350×236
 * grid and scaled to the available width.
 */
public class PostcardCardView extends View {

    private static final float W = 350;
    private static final float H = 236;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Typeface handwritingFont;

    private boolean back;
    private boolean compact;            // 清單裡的小圖，不寫字 / A thumbnail in a list, without labels
    private Bitmap photo;
    private String photoHint = "照片載入中…";
    private String scene;
    private String message = "";
    private String to = "";
    private String from = "";
    private boolean handwriting = true;
    private Postcard.Postmark postmark;
    private Postcard.Stamp stamp;
    private float postmarkShown = 1;    // 0＝還沒蓋、1＝蓋好 / 0 = not stamped yet, 1 = stamped

    public PostcardCardView(Context context) {
        this(context, null);
    }

    public PostcardCardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        // 有 res/font/postcard_handwriting 就用它，沒有就先用明體；字體檔要組長確認授權後才能放
        // Uses res/font/postcard_handwriting once the team lead has cleared and added it; a serif font until then
        int font = getResources().getIdentifier("postcard_handwriting", "font", context.getPackageName());
        Typeface custom = font == 0 ? null : ResourcesCompat.getFont(context, font);
        handwritingFont = custom != null ? custom : Typeface.SERIF;
        describe();
    }

    /** 顯示一張已送達的明信片 / Shows a delivered postcard */
    void bind(Postcard p, String toName, String fromName) {
        scene = p.demoScene;
        postmark = p.postmark;
        stamp = p.stamp;
        write(p.message, toName, fromName, p.handwriting);
    }

    /** 背面的文字 / What is written on the back */
    void write(String newMessage, String toName, String fromName, boolean hand) {
        message = newMessage == null ? "" : newMessage;
        to = toName == null ? "" : toName;
        from = fromName == null ? "" : fromName;
        handwriting = hand;
        refresh();
    }

    void setPostmark(Postcard.Postmark mark, @Nullable Postcard.Stamp newStamp) {
        postmark = mark;
        stamp = newStamp;
        refresh();
    }

    void setPhoto(@Nullable Bitmap bitmap) {
        photo = bitmap;
        invalidate();
    }

    /** 沒有照片時顯示的字 / Shown while there is no photo */
    void setPhotoHint(String hint) {
        photoHint = hint;
        photo = null;
        refresh();
    }

    /** 清單裡的小圖，不印地點和提示字 / A thumbnail in a list, without the place label and hints */
    void setCompact() {
        compact = true;
        invalidate();
    }

    void showBack(boolean on) {
        back = on;
        refresh();
    }

    boolean isBack() {
        return back;
    }

    /** 郵戳蓋下去的動畫；手機關掉動畫時會直接蓋好 / Stamps the postmark; instant when animations are off */
    void stampDown() {
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setStartDelay(300);
        a.setDuration(550);
        a.setInterpolator(new DecelerateInterpolator(2));
        a.addUpdateListener(v -> {
            postmarkShown = (float) v.getAnimatedValue();
            invalidate();
        });
        postmarkShown = 0;
        a.start();
    }

    private void refresh() {
        describe();
        invalidate();
    }

    // 畫出來的字螢幕閱讀器讀不到，所以整張寫進說明 / Drawn text is invisible to screen readers, so describe the card
    private void describe() {
        String place = postmark == null ? "" : postmark.place;
        if (back) {
            setContentDescription("明信片背面。給 " + to + "：" + (message.isEmpty() ? "還沒寫字" : message) + "。來自 " + from
                    + (postmark == null ? "" : "。郵戳：" + PostcardTexts.postmark(postmark))
                    + (stamp == null ? "" : "。" + stamp.rarityLabel + "郵票"));
        } else {
            setContentDescription("明信片正面，" + (scene != null ? place + "的示範照片"
                    : photo != null ? place + "的照片" : photoHint));
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? Ui.dp(getContext(), W) : MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, Math.round(width * H / W));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(getWidth() / W, getWidth() / W);
        fill(R.color.surface);
        canvas.drawRoundRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, 12, 12, paint);
        stroke(R.color.border, 1);
        canvas.drawRoundRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, 12, 12, paint);
        if (back) {
            drawBack(canvas);
        } else {
            drawFront(canvas);
        }
        canvas.restore();
    }

    // ===== 正面 / Front =====

    private void drawFront(Canvas canvas) {
        RectF frame = new RectF(8, 8, W - 8, H - 8);
        canvas.save();
        clip.reset();
        clip.addRoundRect(frame, 6, 6, Path.Direction.CW);
        canvas.clipPath(clip);
        if (scene != null) {
            canvas.translate(8, 8);
            PostcardScenes.draw(canvas, scene, paint);
            canvas.translate(-8, -8);
        } else if (photo != null) {
            // 置中裁切，填滿整個正面 / Center-crop to fill the front
            float s = Math.max(frame.width() / photo.getWidth(), frame.height() / photo.getHeight());
            float w = photo.getWidth() * s;
            float h = photo.getHeight() * s;
            paint.reset();
            paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(photo, null, new RectF(W / 2 - w / 2, H / 2 - h / 2, W / 2 + w / 2, H / 2 + h / 2), paint);
        } else {
            fill(R.color.sand);
            canvas.drawRect(frame, paint);
            font(14, false, R.color.text_secondary);
            centered(canvas, compact ? "" : photoHint, W / 2, H / 2 + 5, 300);
        }
        canvas.restore();
        if (compact) {
            return;
        }

        if (postmark != null && (photo != null || scene != null)) {
            font(13, true, R.color.text_on_dark);
            String label = TextUtils.ellipsize(postmark.place, text, 200, TextUtils.TruncateAt.END).toString();
            float w = text.measureText(label);
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(0xCC000000 | (Ui.color(getContext(), R.color.forest_dark) & 0xFFFFFF));
            canvas.drawRoundRect(18, H - 43, 18 + w + 18, H - 17, 8, 8, paint);
            canvas.drawText(label, 27, H - 25.5f, text);
        }
        if (scene != null) {
            font(11, false, R.color.text_primary);
            String label = "示範照片";
            float w = text.measureText(label);
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(0xE0000000 | (Ui.color(getContext(), R.color.surface) & 0xFFFFFF));
            canvas.drawRoundRect(W - 18 - w - 16, 17, W - 18, 37, 8, 8, paint);
            canvas.drawText(label, W - 26 - w, 31, text);
        }
    }

    // ===== 背面 / Back =====

    private void drawBack(Canvas canvas) {
        fill(R.color.border);
        canvas.drawRect(201, 14, 202, H - 12, paint);
        drawMessage(canvas);
        drawStamp(canvas);
        drawPostmark(canvas);
        drawName(canvas, "給 ", to, H - 37);
        fill(R.color.border);
        canvas.drawRect(214, H - 32, W - 14, H - 31, paint);
        drawName(canvas, "來自 ", from, H - 16);
    }

    private void drawMessage(Canvas canvas) {
        String shown = message.isEmpty() ? "還沒寫字" : message;
        canvas.save();
        canvas.clipRect(14, 12, 198, H - 10);
        canvas.translate(14, 14);
        // 100 個字以內用 14 就放得下；換行很多時才縮小 / 14 fits 100 characters; only many line breaks shrink it
        StaticLayout layout = null;
        for (float size = 14; size >= 8; size--) {
            font(size, false, message.isEmpty() ? R.color.text_secondary : R.color.text_primary);
            if (handwriting) {
                text.setTypeface(handwritingFont);
            }
            layout = StaticLayout.Builder.obtain(shown, 0, shown.length(), text, 177)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(size * 0.3f, 1f).setIncludePad(false).build();
            if (layout.getHeight() <= H - 26) {
                break;
            }
        }
        layout.draw(canvas);
        canvas.restore();
    }

    private void drawStamp(Canvas canvas) {
        int ink = stamp == null ? R.color.text_secondary : rarityColor(stamp.rarity);
        float left = W - 74;
        fill(R.color.background);
        canvas.drawRect(left, 12, left + 62, 86, paint);
        stroke(ink, 2);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setPathEffect(new DashPathEffect(new float[]{0.1f, 4}, 0));
        canvas.drawRect(left + 1, 13, left + 61, 85, paint);
        paint.setPathEffect(null);
        fill(stamp == null ? R.color.sand : rarityBackground(stamp.rarity));
        canvas.drawRect(left + 6, 18, left + 56, 62, paint);
        if (stamp != null && stamp.sport != null) {
            drawStampArt(canvas, stamp.sport, left + 6, 18);
        }
        font(11, true, ink);
        centered(canvas, stamp == null ? "郵票" : stamp.rarityLabel, left + 31, 77, 50);
    }

    // 登山和水上用原型的圖，路跑和自行車用共用圖示 / Hike and water use the prototype's art, run and bike the shared icons
    private void drawStampArt(Canvas canvas, String sport, float x, float y) {
        String art = "HIKE".equals(sport) ? "M0 44 14 16l9 12 9-18 18 34z"
                : "WATER".equals(sport) ? "M0 24q6-7 12 0t13 0 13 0 12 0v20H0z" : null;
        if (art != null) {
            canvas.save();
            canvas.translate(x, y);
            fill(Sports.color(sport));
            canvas.drawPath(PathParser.createPathFromPathData(art), paint);
            canvas.restore();
            return;
        }
        Drawable icon = ContextCompat.getDrawable(getContext(), "BIKE".equals(sport) ? R.drawable.ic_bike : R.drawable.ic_run);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(Ui.color(getContext(), Sports.color(sport)));
            icon.setBounds(Math.round(x + 9), Math.round(y + 6), Math.round(x + 41), Math.round(y + 38));
            icon.draw(canvas);
        }
    }

    private void drawPostmark(Canvas canvas) {
        if (postmark == null || postmarkShown <= 0) {
            return;
        }
        canvas.save();
        canvas.translate(262, 118);
        canvas.rotate(-9);
        float grow = 2.4f - 1.4f * postmarkShown;
        canvas.scale(grow, grow);
        int layer = canvas.saveLayerAlpha(-52, -52, 52, 52, Math.round(255 * postmarkShown));
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(0xD1000000 | (Ui.color(getContext(), R.color.surface) & 0xFFFFFF));
        canvas.drawCircle(0, 0, 49, paint);
        stroke(R.color.forest_dark, 2);
        canvas.drawCircle(0, 0, 49, paint);
        stroke(R.color.forest_dark, 1);
        canvas.drawCircle(0, 0, 44.5f, paint);

        String elevation = postmark.elevationM == null ? "" : postmark.elevationM + "m";
        String weather = PostcardTexts.weather(postmark);
        String season = seasonPath(postmark.design);
        float height = (season == null ? 0 : 14) + 15 * (2 + (elevation.isEmpty() ? 0 : 1) + (weather.isEmpty() ? 0 : 1));
        float y = -height / 2;
        if (season != null) {
            canvas.save();
            canvas.translate(-7, y);
            canvas.scale(14 / 24f, 14 / 24f);
            stroke(R.color.forest_dark, 2);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(PathParser.createPathFromPathData(season), paint);
            canvas.restore();
            y += 14;
        }
        font(12, true, R.color.forest_dark);
        centered(canvas, postmark.place, 0, y + 12, 80);
        y += 15;
        font(11, false, R.color.forest_dark);
        for (String line : new String[]{elevation, PostcardTexts.date(postmark.date), weather}) {
            if (!line.isEmpty()) {
                centered(canvas, line, 0, y + 11.5f, 78);
                y += 15;
            }
        }
        canvas.restoreToCount(layer);
        canvas.restore();
    }

    @Nullable
    private static String seasonPath(@Nullable String design) {
        if (design == null) {
            return null;
        }
        switch (design) {
            case "SNOW": return "M12 2v20M3.5 7l17 10M20.5 7l-17 10";
            case "SUMMER": return "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6 19 19M19 5l-1.4 1.4M6.4 17.6 5 19";
            case "SPRING": return "M12 21v-9M12 12c0-4-3-6-7-6 0 4 3 6 7 6M12 15c0-3 3-5 7-5 0 4-3 5-7 5";
            case "AUTUMN": return "M4 20C4 10 10 5 20 4c0 10-5 15-14 14M4 20 14 10";
            case "WINTER": return "M3 8h10a3 3 0 1 0-3-3M3 12h15a3 3 0 1 1-3 3M3 16h7";
            default: return null;
        }
    }

    private void drawName(Canvas canvas, String label, String name, float baseline) {
        font(12, false, R.color.text_secondary);
        canvas.drawText(label, 214, baseline, text);
        float used = text.measureText(label);
        text.setColor(Ui.color(getContext(), R.color.text_primary));
        canvas.drawText(TextUtils.ellipsize(name, text, W - 14 - 214 - used, TextUtils.TruncateAt.END).toString(), 214 + used, baseline, text);
    }

    // ===== 畫筆 / Paints =====

    private void fill(int colorRes) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.color(getContext(), colorRes));
    }

    private void stroke(int colorRes, float width) {
        fill(colorRes);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
    }

    private void font(float size, boolean bold, int colorRes) {
        text.setTextSize(size);
        text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setColor(Ui.color(getContext(), colorRes));
    }

    // 置中寫一行，太長就縮小 / One centered line, made smaller when too long
    private void centered(Canvas canvas, String s, float x, float baseline, float maxWidth) {
        float w = text.measureText(s);
        if (w > maxWidth) {
            text.setTextSize(Math.max(7, text.getTextSize() * maxWidth / w));
            s = TextUtils.ellipsize(s, text, maxWidth, TextUtils.TruncateAt.END).toString();
            w = text.measureText(s);
        }
        canvas.drawText(s, x - w / 2, baseline, text);
    }

    private static int rarityColor(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "RARE": return R.color.rarity_rare;
            case "EPIC": return R.color.rarity_epic;
            case "LEGENDARY": return R.color.rarity_legendary;
            default: return R.color.rarity_common;
        }
    }

    private static int rarityBackground(String rarity) {
        switch (rarity == null ? "" : rarity) {
            case "RARE": return R.color.rarity_rare_bg;
            case "EPIC": return R.color.rarity_epic_bg;
            case "LEGENDARY": return R.color.rarity_legendary_bg;
            default: return R.color.rarity_common_bg;
        }
    }
}

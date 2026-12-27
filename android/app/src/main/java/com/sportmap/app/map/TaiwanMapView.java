package com.sportmap.app.map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.sportmap.app.R;
import com.sportmap.app.common.model.Place;
import com.sportmap.app.common.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 手繪台灣地圖（與 UI 原型相同）：用經緯度畫出台灣輪廓、中央山脈虛線與地點 pin。
 * 不需要網路，也不能縮放；點 pin 會通知 OnPinClickListener。
 *
 * Hand-drawn Taiwan map matching the UI prototype: outline, central-range dashed line and place pins,
 * all positioned by latitude and longitude. No network and no zoom; tapping a pin notifies the listener.
 */
public class TaiwanMapView extends View {

    /** 點到 pin 時呼叫 / Called when a pin is tapped */
    public interface OnPinClickListener {
        void onPinClick(Place place);
    }

    // 地圖涵蓋的經緯度範圍 / Longitude and latitude range covered by the map
    private static final double MIN_LON = 119.95;
    private static final double MAX_LON = 122.05;
    private static final double MIN_LAT = 21.85;
    private static final double MAX_LAT = 25.35;

    // 台灣本島輪廓（經度, 緯度），與原型相同 / Taiwan main-island outline (lon, lat), same as the prototype
    private static final double[][] OUTLINE = {
            {121.54, 25.30}, {121.75, 25.15}, {121.93, 25.05}, {122.00, 25.01}, {121.86, 24.86}, {121.83, 24.63},
            {121.86, 24.58}, {121.75, 24.35}, {121.62, 24.02}, {121.55, 23.70}, {121.45, 23.35}, {121.37, 23.10},
            {121.20, 22.85}, {121.03, 22.60}, {120.90, 22.33}, {120.86, 22.05}, {120.84, 21.90}, {120.72, 21.93},
            {120.70, 22.15}, {120.60, 22.37}, {120.45, 22.50}, {120.27, 22.62}, {120.17, 22.90}, {120.10, 23.05},
            {120.12, 23.40}, {120.15, 23.70}, {120.30, 24.05}, {120.48, 24.25}, {120.70, 24.60}, {120.92, 24.85},
            {121.05, 25.03}, {121.25, 25.10}, {121.40, 25.18}};

    // 中央山脈示意線 / Central mountain range guide line
    private static final double[][] RIDGE = {
            {121.60, 24.85}, {121.30, 24.40}, {121.20, 24.05}, {121.00, 23.50}, {120.90, 22.95}, {120.80, 22.40}};

    private final Paint landPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coastPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ridgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outlinePath = new Path();
    private final Path ridgePath = new Path();

    private final List<Place> places = new ArrayList<>();
    private final List<Boolean> litFlags = new ArrayList<>();
    // 徽章地圖：無關的地點只畫小點，不能點 / Badge map: unrelated places are small dots that cannot be tapped
    private final List<Place> dots = new ArrayList<>();
    private boolean badgeMode;
    private Place selected;
    private OnPinClickListener listener;
    // 選中 pin 的放大倍率，會用動畫從 1 變到 1.3 / Scale of the selected pin, animated from 1 to 1.3
    private float selectedScale = 1.3f;
    private android.animation.ValueAnimator scaleAnimator;

    // 經緯度換算成畫面座標用的比例與位移 / Scale and offsets for lon/lat → screen
    private float scale;
    private float offsetX;
    private float offsetY;

    // 超過這個數量就縮小 pin / Shrink pins above this many places
    private static final int CROWDED = 16;
    private final int basePinWidth;
    private final int basePinHeight;
    private float pinWidth;
    private float pinHeight;
    // 畫 pin 的順序（places 的索引）/ Order to draw pins in (indexes into places)
    private final List<Integer> drawOrder = new ArrayList<>();
    private final Drawable litPin;
    private final Drawable unvisitedPin;
    private final Drawable countedPin;
    private final Drawable candidatePin;
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TaiwanMapView(Context context) {
        this(context, null);
    }

    public TaiwanMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        landPaint.setStyle(Paint.Style.FILL);
        landPaint.setColor(Ui.color(context, R.color.sage));
        coastPaint.setStyle(Paint.Style.STROKE);
        coastPaint.setStrokeWidth(Ui.dp(context, 1.5f));
        coastPaint.setStrokeJoin(Paint.Join.ROUND);
        coastPaint.setColor(Ui.color(context, R.color.moss));
        ridgePaint.setStyle(Paint.Style.STROKE);
        ridgePaint.setStrokeWidth(Ui.dp(context, 2));
        ridgePaint.setStrokeCap(Paint.Cap.ROUND);
        ridgePaint.setColor(0xFFB7C9AE);
        ridgePaint.setPathEffect(new DashPathEffect(new float[]{Ui.dp(context, 3), Ui.dp(context, 5)}, 0));

        basePinWidth = Ui.dp(context, 32);
        basePinHeight = Ui.dp(context, 36);
        pinWidth = basePinWidth;
        pinHeight = basePinHeight;
        litPin = tintedPin(context, R.color.forest);
        unvisitedPin = tintedPin(context, R.color.pin_unvisited);
        countedPin = ContextCompat.getDrawable(context, R.drawable.ic_pin_check);
        candidatePin = ContextCompat.getDrawable(context, R.drawable.ic_pin_add);
        dotPaint.setColor(Ui.color(context, R.color.moss));
    }

    private static Drawable tintedPin(Context context, int colorRes) {
        Drawable d = DrawableCompat.wrap(ContextCompat.getDrawable(context, R.drawable.ic_pin).mutate());
        DrawableCompat.setTint(d, Ui.color(context, colorRes));
        return d;
    }

    public void setOnPinClickListener(OnPinClickListener listener) {
        this.listener = listener;
    }

    /**
     * 設定要顯示的地點；lit 與 places 一一對應（true = 已點亮）。
     * Sets the places to show; lit[i] says whether places[i] is lit.
     */
    public void setPlaces(List<Place> newPlaces, List<Boolean> lit) {
        badgeMode = false;
        dots.clear();
        show(newPlaces, lit);
    }

    /**
     * 徽章地圖：有關的地點畫打勾（已算進）或加號（還可以去）的 pin，無關的只畫小點。
     * Badge map: related places get a check pin (counts) or a plus pin (still to visit); unrelated ones are small dots.
     */
    public void setBadgePlaces(List<Place> related, List<Boolean> counted, List<Place> unrelated) {
        badgeMode = true;
        dots.clear();
        dots.addAll(unrelated);
        show(related, counted);
        int done = 0;
        for (boolean c : counted) {
            done += c ? 1 : 0;
        }
        setContentDescription("徽章地圖，" + related.size() + " 個地點有關，已算進 " + done + " 個");
    }

    private void show(List<Place> newPlaces, List<Boolean> lit) {
        places.clear();
        places.addAll(newPlaces);
        litFlags.clear();
        litFlags.addAll(lit);
        if (selected != null && !places.contains(selected)) {
            selected = null;
        }
        // 地點多時 pin 縮小到 70%，才不會疊成一團 / Shrink pins to 70% when there are many places so they do not pile up
        float size = places.size() > CROWDED ? 0.7f : 1f;
        pinWidth = basePinWidth * size;
        pinHeight = basePinHeight * size;
        // 由北往南畫，南邊（畫面下方）的 pin 蓋在北邊的上面 / Draw north to south so lower pins overlap the ones above
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < places.size(); i++) {
            order.add(i);
        }
        order.sort((a, b) -> Double.compare(places.get(b).latitude, places.get(a).latitude));
        drawOrder.clear();
        drawOrder.addAll(order);
        setContentDescription("台灣地圖，共 " + places.size() + " 個地點");
        invalidate();
    }

    public void setSelected(@Nullable Place place) {
        if (place == selected) {
            return;
        }
        selected = place;
        animateSelection();
    }

    // 選中的 pin 彈一下放大 / Pop the selected pin up with a short animation
    private void animateSelection() {
        if (scaleAnimator != null) {
            scaleAnimator.cancel();
        }
        scaleAnimator = android.animation.ValueAnimator.ofFloat(1f, 1.4f, 1.3f);
        scaleAnimator.setDuration(220);
        scaleAnimator.addUpdateListener(a -> {
            selectedScale = (float) a.getAnimatedValue();
            invalidate();
        });
        scaleAnimator.start();
    }

    // 畫面大小改變時重算比例，讓整個台灣置中放進畫面 / Refit Taiwan into the view when its size changes
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float padX = Ui.dp(getContext(), 16);
        float padTop = basePinHeight + Ui.dp(getContext(), 4);    // 北邊留 pin 的高度 / room for pins at the north end
        float availW = w - padX * 2;
        float availH = h - padTop - getPaddingBottom() - Ui.dp(getContext(), 8);
        double lonSpan = MAX_LON - MIN_LON;
        double latSpan = MAX_LAT - MIN_LAT;
        scale = (float) Math.min(availW / lonSpan, availH / latSpan);
        offsetX = (float) ((w - lonSpan * scale) / 2);
        offsetY = padTop + (float) ((availH - latSpan * scale) / 2);
        buildPath(outlinePath, OUTLINE, true);
        buildPath(ridgePath, RIDGE, false);
    }

    private float x(double lon) {
        return offsetX + (float) ((lon - MIN_LON) * scale);
    }

    private float y(double lat) {
        return offsetY + (float) ((MAX_LAT - lat) * scale);
    }

    private void buildPath(Path path, double[][] points, boolean close) {
        path.reset();
        for (int i = 0; i < points.length; i++) {
            if (i == 0) {
                path.moveTo(x(points[i][0]), y(points[i][1]));
            } else {
                path.lineTo(x(points[i][0]), y(points[i][1]));
            }
        }
        if (close) {
            path.close();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawPath(outlinePath, landPaint);
        canvas.drawPath(outlinePath, coastPaint);
        canvas.drawPath(ridgePath, ridgePaint);

        for (Place p : dots) {
            canvas.drawCircle(x(p.longitude), y(p.latitude), Ui.dp(getContext(), 3), dotPaint);
        }
        // 先畫沒選中的，再畫選中的（放大 1.3 倍，在最上層）/ Unselected pins first, then the selected one enlarged on top
        for (int i : drawOrder) {
            if (places.get(i) != selected) {
                drawPin(canvas, places.get(i), litFlags.get(i), 1f);
            }
        }
        if (selected != null) {
            int i = places.indexOf(selected);
            if (i >= 0) {   // 清單外的地點不畫 / Skip a place that is not on the map
                drawPin(canvas, selected, litFlags.get(i), selectedScale);
            }
        }
    }

    // pin 的尖端對準地點位置 / The pin tip sits on the place's position
    private void drawPin(Canvas canvas, Place p, boolean lit, float factor) {
        int w = Math.round(pinWidth * factor);
        int h = Math.round(pinHeight * factor);
        int cx = Math.round(x(p.longitude));
        int bottom = Math.round(y(p.latitude));
        Drawable d = badgeMode ? (lit ? countedPin : candidatePin) : (lit ? litPin : unvisitedPin);
        d.setBounds(cx - w / 2, bottom - h, cx + w / 2, bottom);
        d.draw(canvas);
    }

    // 點擊：找離手指最近、在 28dp 內的 pin / Tap: nearest pin within 28dp of the finger
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            Place hit = findPin(event.getX(), event.getY());
            if (hit != null) {
                performClick();
                setSelected(hit);
                if (listener != null) {
                    listener.onPinClick(hit);
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Nullable
    Place findPin(float touchX, float touchY) {
        float limit = Ui.dp(getContext(), 28);
        Place best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Place p : places) {
            // pin 圖案的中心在尖端上方約 2/3 高度 / The pin head is about 2/3 of its height above the tip
            float dx = touchX - x(p.longitude);
            float dy = touchY - (y(p.latitude) - pinHeight * 0.6f);
            float distance = (float) Math.hypot(dx, dy);
            if (distance < limit && distance < bestDistance) {
                best = p;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** 測試用：模擬點某個地點 / For tests: simulate tapping a place */
    public void tapPlace(Place place) {
        setSelected(place);
        if (listener != null) {
            listener.onPinClick(place);
        }
    }
}

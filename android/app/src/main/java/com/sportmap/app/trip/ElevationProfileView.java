package com.sportmap.app.trip;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.sportmap.app.R;
import com.sportmap.app.common.ui.Ui;

import java.util.Locale;

/**
 * 爬升剖面圖（登山綠），自己用 Canvas 畫。手指左右拖動會移動標記並通知 OnMoveListener；
 * 下方標出每隔一段時間走到哪裡，最陡的一段用深綠粗線（只有真的沿途海拔才標）。
 *
 * Elevation profile chart (hiking green), drawn on Canvas. Dragging moves the marker and notifies OnMoveListener;
 * the axis shows where one is every hour or so, and the steepest section is a thick dark line (real data only).
 */
public class ElevationProfileView extends View {

    /** 標記移動時呼叫，position 0–1 / Called when the marker moves; position is 0–1 */
    public interface OnMoveListener {
        void onMove(double position);
    }

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint steepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float padX;
    private final float padTop;
    private final float labelHeight;

    @Nullable
    private ElevationProfile profile;
    private int startMinutes = -1;   // 出發時間（一天的第幾分鐘），-1 = 還沒填好 / Start minute of the day, -1 if not set
    private double position = 0.5;
    private OnMoveListener listener;
    private float downX;
    private float downY;

    public ElevationProfileView(Context context) {
        this(context, null);
    }

    public ElevationProfileView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        stroke(linePaint, 2, R.color.sport_hike);
        stroke(steepPaint, 5, R.color.forest_dark);
        fillPaint.setColor(Ui.color(context, R.color.sport_hike));
        fillPaint.setAlpha(41);   // 16%
        stroke(gridPaint, 1, R.color.border);
        gridPaint.setPathEffect(new DashPathEffect(new float[]{Ui.dp(context, 3), Ui.dp(context, 4)}, 0));
        stroke(axisPaint, 1, R.color.switch_off);
        markerPaint.setColor(Ui.color(context, R.color.forest_dark));
        stroke(ringPaint, 2, R.color.surface);
        labelPaint.setColor(Ui.color(context, R.color.text_secondary));
        labelPaint.setTextSize(11 * context.getResources().getDisplayMetrics().scaledDensity);
        padX = Ui.dp(context, 8);
        padTop = Ui.dp(context, 20);
        labelHeight = labelPaint.getTextSize() + Ui.dp(context, 10);
    }

    private void stroke(Paint paint, int widthDp, int colorRes) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), widthDp));
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(Ui.color(getContext(), colorRes));
    }

    public void setOnMoveListener(OnMoveListener listener) {
        this.listener = listener;
    }

    /** 設定要畫的剖面與出發時間（分鐘，-1 = 還沒填好）/ Sets the profile and the start time in minutes, -1 if not set */
    public void setProfile(ElevationProfile profile, int startMinutes) {
        this.profile = profile;
        this.startMinutes = startMinutes;
        setContentDescription("爬升剖面圖，從 " + meters(profile, profile.heightAt(0)) + " 到 "
                + meters(profile, profile.heightAt(1)) + "，單程 " + km(profile.upKm));
        invalidate();
    }

    /** 把標記移到 f（0–1），不通知 listener / Moves the marker to f (0–1) without notifying the listener */
    public void setPosition(double f) {
        position = Math.max(0, Math.min(1, f));
        invalidate();
    }

    /** 3217 → 「3,217 m」；不知道海拔時是「+122 m」/ "3,217 m", or "+122 m" when only the height gain is known */
    static String meters(ElevationProfile p, double h) {
        return (p.absolute ? "" : "+") + String.format(Locale.US, "%,d m", Math.round(h));
    }

    static String km(double km) {
        return String.format(Locale.US, "%.1f km", km);
    }

    /** 走了幾分鐘後的時刻；出發時間還沒填好時顯示「+60 分」/ Clock time after some minutes, or "+60 分" without a start time */
    static String clock(int startMinutes, double minutes) {
        long m = Math.round(minutes);
        return startMinutes < 0 ? "+" + m + " 分" : TripPlanActivity.hhmm((int) (startMinutes + m));
    }

    /** 時間刻度間隔：60 分起，最多約 5 格 / Time tick step: from 60 min, at most about 5 ticks */
    static int tickMinutes(double total) {
        int step = 60;
        while (total / step > 5) {
            step *= 2;
        }
        return step;
    }

    private float x(double f) {
        return (float) (padX + f * (getWidth() - padX * 2));
    }

    private float bottom() {
        return getHeight() - labelHeight;
    }

    private float y(double height) {
        double low = profile.lowest();
        double span = Math.max(1, profile.highest() - low);
        float floor = bottom() - Ui.dp(getContext(), 6);
        return (float) (floor - (height - low) / span * (floor - padTop));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (profile == null || getWidth() == 0) {
            return;
        }
        float bottom = bottom();
        canvas.drawLine(0, padTop, getWidth(), padTop, gridPaint);
        canvas.drawLine(0, (padTop + bottom) / 2, getWidth(), (padTop + bottom) / 2, gridPaint);

        Path line = new Path();
        for (int i = 0; i < profile.pointCount(); i++) {
            double f = profile.pointAt(i);
            if (i == 0) {
                line.moveTo(x(f), y(profile.heightAt(f)));
            } else {
                line.lineTo(x(f), y(profile.heightAt(f)));
            }
        }
        Path area = new Path(line);
        area.lineTo(x(1), bottom);
        area.lineTo(x(0), bottom);
        area.close();
        canvas.drawPath(area, fillPaint);
        canvas.drawPath(line, linePaint);
        int steep = profile.steepestEnd();
        if (steep > 0) {
            double a = profile.pointAt(steep - 1);
            double b = profile.pointAt(steep);
            canvas.drawLine(x(a), y(profile.heightAt(a)), x(b), y(profile.heightAt(b)), steepPaint);
        }
        canvas.drawLine(0, bottom, getWidth(), bottom, axisPaint);

        // 最高與登山口海拔 / Highest point and trailhead elevation
        canvas.drawText(meters(profile, profile.highest()), 0, padTop - Ui.dp(getContext(), 5), labelPaint);
        canvas.drawText(meters(profile, profile.heightAt(0)), 0, y(profile.heightAt(0)) - Ui.dp(getContext(), 14), labelPaint);
        drawTimes(canvas, bottom);

        float mx = x(position);
        float my = y(profile.heightAt(position));
        canvas.drawLine(mx, my, mx, bottom, axisPaint);
        canvas.drawCircle(mx, my, Ui.dp(getContext(), 6), markerPaint);
        canvas.drawCircle(mx, my, Ui.dp(getContext(), 6), ringPaint);
    }

    // 時間刻度：先放最右邊的「登頂」，其他的會疊到就不寫 / Time ticks: the summit label first; others are skipped if they would overlap
    private void drawTimes(Canvas canvas, float bottom) {
        double total = profile.minutesAt(1);
        float baseline = getHeight() - Ui.dp(getContext(), 3);
        float gap = Ui.dp(getContext(), 6);
        String top = clock(startMinutes, total) + " 登頂";
        float topLeft = getWidth() - labelPaint.measureText(top);
        canvas.drawText(top, topLeft, baseline, labelPaint);
        tick(canvas, x(1), bottom);
        int step = tickMinutes(total);
        float used = -gap;
        for (int t = 0; t < total; t += step) {
            float at = x(profile.positionAfter(t));
            String label = clock(startMinutes, t);
            float w = labelPaint.measureText(label);
            float left = Math.max(0, at - w / 2);
            if (left < used + gap || left + w + gap > topLeft) {
                continue;
            }
            tick(canvas, at, bottom);
            canvas.drawText(label, left, baseline, labelPaint);
            used = left + w;
        }
    }

    private void tick(Canvas canvas, float at, float bottom) {
        canvas.drawLine(at, bottom, at, bottom + Ui.dp(getContext(), 4), axisPaint);
    }

    // 左右拖動移動標記；上下滑還是讓頁面捲動 / Horizontal drags move the marker; vertical swipes still scroll the page
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (profile == null) {
            return false;
        }
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                moveTo(event.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(event.getX() - downX) > Math.abs(event.getY() - downY) && getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                moveTo(event.getX());
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void moveTo(float touchX) {
        setPosition((touchX - padX) / Math.max(1, getWidth() - padX * 2));
        if (listener != null) {
            listener.onMove(position);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}

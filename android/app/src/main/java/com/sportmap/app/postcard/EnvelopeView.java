package com.sportmap.app.postcard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.sportmap.app.R;
import com.sportmap.app.common.ui.Ui;

/**
 * 運送中的信封：只寫從哪裡寄出、什麼時候送達，看不到內容。
 * An envelope in transit: only where it was sent from and when it arrives, never its content.
 */
final class EnvelopeView extends FrameLayout {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path flap = new Path();

    EnvelopeView(Context c, Postcard p) {
        super(c);
        GradientDrawable bg = Ui.rounded(Ui.color(c, R.color.sand), Ui.dp(c, 12));
        bg.setStroke(Ui.dp(c, 1), Ui.color(c, R.color.switch_off));
        setBackground(bg);
        setClipToOutline(true);
        setMinimumHeight(Ui.dp(c, 164));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 1.5f));
        line.setColor(Ui.color(c, R.color.switch_off));

        TextView state = label(c, "運送中", 14, true);
        state.setTextColor(Ui.color(c, R.color.forest_dark));
        GradientDrawable frame = Ui.rounded(Ui.color(c, R.color.sand), Ui.dp(c, 6));
        frame.setStroke(Ui.dp(c, 2), Ui.color(c, R.color.forest_dark));
        state.setBackground(frame);
        state.setPadding(Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4));
        state.setRotation(6);
        LayoutParams slp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        slp.setMargins(0, Ui.dp(c, 16), Ui.dp(c, 16), 0);
        addView(state, slp);

        String to = "給未來的自己";
        String route = "寄自" + p.fromPlace + "・" + PostcardTexts.date(p.sentAt) + "\n" + PostcardTexts.arrival(p.fromPlace, p.deliverAt);
        android.text.SpannableString s = new android.text.SpannableString(to + "\n" + route);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, to.length(), 0);
        s.setSpan(new android.text.style.RelativeSizeSpan(16 / 13f), 0, to.length(), 0);
        TextView words = label(c, "", 13, false);
        words.setText(s);
        words.setLineSpacing(Ui.dp(c, 3), 1f);
        LayoutParams wlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        wlp.setMargins(Ui.dp(c, 16), Ui.dp(c, 78), Ui.dp(c, 16), Ui.dp(c, 14));
        addView(words, wlp);
    }

    private static TextView label(Context c, String s, int sp, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(c, R.color.text_primary));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    // 信封口的兩條斜線 / The two lines of the envelope's flap
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        flap.reset();
        float corner = Ui.dp(getContext(), 3.5f);   // 從圓角裡面開始畫 / Start inside the rounded corner
        flap.moveTo(corner, corner);
        flap.lineTo(getWidth() / 2f, Ui.dp(getContext(), 84));
        flap.lineTo(getWidth() - corner, corner);
        canvas.drawPath(flap, line);
    }
}

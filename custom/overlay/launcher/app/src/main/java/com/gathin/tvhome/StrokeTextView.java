package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.widget.TextView;

/** TextView with a thin black outline so labels stay readable over bright video. */
public class StrokeTextView extends TextView {
    private final float strokePx;
    private final int strokeColor = Color.BLACK;

    public StrokeTextView(Context context) {
        this(context, null);
    }

    public StrokeTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        strokePx = 1f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int fill = getCurrentTextColor();
        Paint paint = getPaint();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokePx);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setTextColor(strokeColor);
        super.onDraw(canvas);
        paint.setStyle(Paint.Style.FILL);
        setTextColor(fill);
        super.onDraw(canvas);
    }
}
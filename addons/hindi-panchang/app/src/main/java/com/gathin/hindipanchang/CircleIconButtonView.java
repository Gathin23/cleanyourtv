package com.gathin.hindipanchang;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Minimalist Circular Icon-Only Button with warm temple-grade color grading:
 * - TYPE_CLOSE (0): Circular button with vector '✕'
 * - TYPE_REFRESH (1): Circular button with vector '↻'
 * - TYPE_CHEVRON_LEFT (2): Circular month navigation '<' chevron
 * - TYPE_CHEVRON_RIGHT (3): Circular month navigation '>' chevron
 * - TYPE_SETTINGS (4): Circular gear icon button
 */
final class CircleIconButtonView extends View {

    static final int TYPE_CLOSE = 0;
    static final int TYPE_REFRESH = 1;
    static final int TYPE_CHEVRON_LEFT = 2;
    static final int TYPE_CHEVRON_RIGHT = 3;
    static final int TYPE_SETTINGS = 4;

    private final int type;
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();
    private final Path arrowPath = new Path();

    CircleIconButtonView(Context context, int type, OnClickListener onClick) {
        super(context);
        this.type = type;
        float d = context.getResources().getDisplayMetrics().density;

        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        if (onClick != null) setOnClickListener(onClick);

        glowPaint.setStyle(Paint.Style.FILL);
        fillPaint.setStyle(Paint.Style.FILL);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(1.4f * d);

        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeWidth(2.1f * d);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);

        arrowPaint.setStyle(Paint.Style.FILL);
        setLanguageMode(LocationStore.getLang(context));
    }

    void setLanguageMode(int langMode) {
        setContentDescription(labelForType(type, langMode));
    }

    private static String labelForType(int type, int langMode) {
        boolean hi = langMode == LocationStore.LANG_HINDI;
        boolean en = langMode == LocationStore.LANG_ENGLISH;
        switch (type) {
            case TYPE_CLOSE:
                return hi ? "बंद करें" : (en ? "Close" : "बंद करें · Close");
            case TYPE_REFRESH:
                return hi ? "अगला सुविचार" : (en ? "Next Thought" : "अगला सुविचार · Next Thought");
            case TYPE_CHEVRON_LEFT:
                return hi ? "पिछला माह" : (en ? "Previous Month" : "पिछला माह · Previous Month");
            case TYPE_CHEVRON_RIGHT:
                return hi ? "अगला माह" : (en ? "Next Month" : "अगला माह · Next Month");
            case TYPE_SETTINGS:
                return hi ? "सेटिंग्स" : (en ? "Settings" : "सेटिंग्स · Settings");
            default:
                return "";
        }
    }

    static boolean isReducedMotion(Context c) {
        if (LocationStore.isReducedMotion(c)) return true;
        try {
            return android.provider.Settings.Global.getFloat(
                    c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        float target = gainFocus ? 1.04f : 1.0f;
        animate().cancel();
        if (isReducedMotion(getContext())) {
            setScaleX(target);
            setScaleY(target);
        } else {
            animate().scaleX(target)
                    .scaleY(target)
                    .setDuration(130)
                    .start();
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - 3.5f * d;
        boolean focused = isFocused();

        if (type == TYPE_CLOSE) {
            if (focused) {
                glowPaint.setColor(0x28B85A52);
                canvas.drawCircle(cx, cy, r + 2.5f * d, glowPaint);
                fillPaint.setColor(0xCC3B1A18);
                ringPaint.setColor(0xFFD47A72);
                iconPaint.setColor(0xFFF2D5D2);
            } else {
                fillPaint.setColor(0x551A1110);
                ringPaint.setColor(0x669E5852);
                iconPaint.setColor(0xFFC48680);
            }
            canvas.drawCircle(cx, cy, r, fillPaint);
            canvas.drawCircle(cx, cy, r, ringPaint);

            float s = r * 0.34f;
            canvas.drawLine(cx - s, cy - s, cx + s, cy + s, iconPaint);
            canvas.drawLine(cx + s, cy - s, cx - s, cy + s, iconPaint);

        } else if (type == TYPE_REFRESH) {
            if (focused) {
                glowPaint.setColor(0x288FA868);
                canvas.drawCircle(cx, cy, r + 2.5f * d, glowPaint);
                fillPaint.setColor(0xCC1E2E20);
                ringPaint.setColor(0xFFC8B268);
                iconPaint.setColor(0xFFE8D8A0);
                arrowPaint.setColor(0xFFE8D8A0);
            } else {
                fillPaint.setColor(0x55141A14);
                ringPaint.setColor(0x666E8E68);
                iconPaint.setColor(0xFFB8C49A);
                arrowPaint.setColor(0xFFB8C49A);
            }
            canvas.drawCircle(cx, cy, r, fillPaint);
            canvas.drawCircle(cx, cy, r, ringPaint);

            float ar = r * 0.42f;
            arcRect.set(cx - ar, cy - ar, cx + ar, cy + ar);
            canvas.drawArc(arcRect, 35f, 285f, false, iconPaint);

            double endRad = Math.toRadians(-40.0);
            float ax = cx + (float) Math.cos(endRad) * ar;
            float ay = cy + (float) Math.sin(endRad) * ar;
            float s = 3.2f * d;
            arrowPath.reset();
            arrowPath.moveTo(ax + s * 0.9f, ay + s * 0.2f);
            arrowPath.lineTo(ax - s * 0.8f, ay + s * 0.9f);
            arrowPath.lineTo(ax - s * 0.3f, ay - s * 0.9f);
            arrowPath.close();
            canvas.drawPath(arrowPath, arrowPaint);

        } else if (type == TYPE_SETTINGS) {
            if (focused) {
                glowPaint.setColor(0x28C89E52);
                canvas.drawCircle(cx, cy, r + 2.5f * d, glowPaint);
                fillPaint.setColor(0xCC2A1E12);
                ringPaint.setColor(0xFFFBBF24);
                iconPaint.setColor(0xFFFFFBEB);
            } else {
                fillPaint.setColor(0x9918120E);
                ringPaint.setColor(0x99C8A870);
                iconPaint.setColor(0xFFF5E6C8);
            }
            ringPaint.setStrokeWidth((focused ? 2.4f : 1.4f) * d);
            canvas.drawCircle(cx, cy, r, fillPaint);
            canvas.drawCircle(cx, cy, r, ringPaint);
            ringPaint.setStrokeWidth(1.4f * d);

            float toothOuter = r * 0.56f;
            float toothInner = r * 0.39f;
            int teeth = 6;
            double tilt = Math.toRadians(22.0);
            arrowPath.reset();
            for (int t = 0; t < teeth; t++) {
                double base = tilt + t * (2.0 * Math.PI / teeth);
                double a1 = base - 0.19;
                double a2 = base + 0.19;
                double a3 = base + (Math.PI / teeth) - 0.18;
                double a4 = base + (Math.PI / teeth) + 0.18;
                float x1 = cx + (float) Math.cos(a1) * toothOuter;
                float y1 = cy + (float) Math.sin(a1) * toothOuter;
                float x2 = cx + (float) Math.cos(a2) * toothOuter;
                float y2 = cy + (float) Math.sin(a2) * toothOuter;
                float x3 = cx + (float) Math.cos(a3) * toothInner;
                float y3 = cy + (float) Math.sin(a3) * toothInner;
                float x4 = cx + (float) Math.cos(a4) * toothInner;
                float y4 = cy + (float) Math.sin(a4) * toothInner;
                if (t == 0) arrowPath.moveTo(x1, y1);
                else arrowPath.lineTo(x1, y1);
                arrowPath.lineTo(x2, y2);
                arrowPath.lineTo(x3, y3);
                arrowPath.lineTo(x4, y4);
            }
            arrowPath.close();
            arrowPaint.setColor(focused ? 0xFFFFFBEB : 0xFFF5E6C8);
            canvas.drawPath(arrowPath, arrowPaint);
            canvas.drawCircle(cx, cy, r * 0.20f, fillPaint);
            iconPaint.setStrokeWidth(1.3f * d);
            canvas.drawCircle(cx, cy, r * 0.20f, iconPaint);
            iconPaint.setStrokeWidth(2.1f * d);

        } else {
            // TYPE_CHEVRON_LEFT or TYPE_CHEVRON_RIGHT
            if (focused) {
                glowPaint.setColor(0x28C89E52);
                canvas.drawCircle(cx, cy, r + 2.5f * d, glowPaint);
                fillPaint.setColor(0xCC2A1E12);
                ringPaint.setColor(0xFFFBBF24);
                iconPaint.setColor(0xFFFFFBEB);
            } else {
                fillPaint.setColor(0x9918120E);
                ringPaint.setColor(0x99C8A870);
                iconPaint.setColor(0xFFF5E6C8);
            }
            ringPaint.setStrokeWidth((focused ? 2.4f : 1.4f) * d);
            canvas.drawCircle(cx, cy, r, fillPaint);
            canvas.drawCircle(cx, cy, r, ringPaint);
            ringPaint.setStrokeWidth(1.4f * d);

            float cw = r * 0.24f;
            float ch = r * 0.38f;
            arrowPath.reset();
            if (type == TYPE_CHEVRON_LEFT) {
                arrowPath.moveTo(cx + cw * 0.6f, cy - ch);
                arrowPath.lineTo(cx - cw * 0.8f, cy);
                arrowPath.lineTo(cx + cw * 0.6f, cy + ch);
            } else {
                arrowPath.moveTo(cx - cw * 0.6f, cy - ch);
                arrowPath.lineTo(cx + cw * 0.8f, cy);
                arrowPath.lineTo(cx - cw * 0.6f, cy + ch);
            }
            canvas.drawPath(arrowPath, iconPaint);
        }
    }
}

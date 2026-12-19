package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A string of five fairy lights for the network pill while the Christmas or New Year skin is on: the bulbs light
 * from left to right with the signal (two at level 1, all five at level 4), all go dark offline, and each fades
 * in or out as the level changes. Lit bulbs twinkle gently while started; Ethernet burns steady. Drawn in a
 * 24 x 24 unit box scaled into the bounds, with dark outlines so it reads on the frosted and on the white
 * (focused) pill. Frames run at about 15 fps only while something moves; nothing is allocated per frame. The
 * first {@link #setFlame} call applies its level without an animation.
 */
public final class FairyLightsDrawable extends Drawable implements FestiveLamp {

    private static final float BOX = 24f;
    private static final long FRAME_MS = 66, FADE_MS = 260;
    private static final int BULBS = 5;
    /** Bulbs lit at each level; index 0 is offline. */
    private static final int[] LIT = {0, 2, 3, 4, 5};
    /** Red, gold, green, blue, red; the New Year string is gold and silver. */
    private static final int[] CHRISTMAS = {0xFFFF4040, 0xFFFFC53D, 0xFF3DDC6A, 0xFF4DA3FF, 0xFFFF4040};
    private static final int[] NEW_YEAR = {0xFFFFC53D, 0xFFE8EEF7, 0xFFFFC53D, 0xFFE8EEF7, 0xFFFFC53D};
    private static final int OUTLINE = 0xFF1C1F24;

    private final float density;
    private final int[] colors;
    private final float[] bx = new float[BULBS], by = new float[BULBS], tilt = new float[BULBS];
    private final float[] from = new float[BULBS], to = new float[BULBS];
    private final float[] freq = new float[BULBS], phase = new float[BULBS];
    private final Shader[] glows = new Shader[BULBS];
    private final Path wire = new Path(), bulb = new Path();
    private final Paint wirePaint, socketPaint, bulbPaint, edgePaint, shinePaint, glowPaint;
    private final Paint[] paints;

    private int level = 4;
    private boolean primed, running, steady, reduced;
    private long fadeStart;
    private int alpha = 255;
    private final long epoch = SystemClock.uptimeMillis();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidateSelf();
            long now = SystemClock.uptimeMillis();
            if (wantsFrames(now)) scheduleSelf(this, now + FRAME_MS);
        }
    };

    /** {@code newYear} picks the gold and silver string instead of the coloured one. */
    public FairyLightsDrawable(float density, boolean newYear) {
        this.density = density;
        colors = newYear ? NEW_YEAR : CHRISTMAS;
        // the wire sags from (1.5, 4) to (22.5, 4), lowest in the middle; each bulb hangs from it, tilted with it
        wire.moveTo(1.5f, 4f);
        wire.quadTo(12f, 15f, 22.5f, 4f);
        for (int i = 0; i < BULBS; i++) {
            float t = (i + 0.5f) / BULBS;
            float x = 1.5f + 21f * t;
            float y = (1 - t) * (1 - t) * 4f + 2 * (1 - t) * t * 15f + t * t * 4f;
            float slope = 2 * (1 - t) * (15f - 4f) + 2 * t * (4f - 15f);   // dy/dt over dx/dt = 21
            bx[i] = x;
            by[i] = y;
            tilt[i] = (float) Math.toDegrees(Math.atan2(slope, 21f)) * 0.6f;
            glows[i] = new RadialGradient(0f, 0f, 1f, new int[]{colors[i] & 0xCCFFFFFF, colors[i] & 0x00FFFFFF},
                    null, Shader.TileMode.CLAMP);
            freq[i] = 0.55f + 0.13f * i;
            phase[i] = i * 1.7f;
        }
        // one bulb, hanging down from its socket at the origin: rounded at the bottom, narrowing to the neck
        bulb.moveTo(-0.9f, 1.1f);
        bulb.cubicTo(-2.1f, 2.4f, -2.1f, 5.6f, 0f, 6.2f);
        bulb.cubicTo(2.1f, 5.6f, 2.1f, 2.4f, 0.9f, 1.1f);
        bulb.close();

        wirePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        wirePaint.setStyle(Paint.Style.STROKE);
        wirePaint.setStrokeWidth(0.8f);
        wirePaint.setStrokeCap(Paint.Cap.ROUND);
        wirePaint.setColor(0xFF2E4A34);
        socketPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        socketPaint.setColor(0xFF3A3F46);
        bulbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(0.55f);
        edgePaint.setStrokeJoin(Paint.Join.ROUND);
        edgePaint.setColor(OUTLINE);
        shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shinePaint.setColor(0xCCFFFFFF);
        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paints = new Paint[]{wirePaint, socketPaint, bulbPaint, edgePaint, shinePaint, glowPaint};
    }

    // ---- FestiveLamp ----

    /** 0 puts every bulb out; 1 to 4 is the signal strength, lighting two to five bulbs from the left. */
    @Override
    public void setFlame(int newLevel) {
        int lvl = Math.max(0, Math.min(4, newLevel));
        if (primed && lvl == level) return;
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < BULBS; i++) from[i] = brightness(i, now);
        level = lvl;
        for (int i = 0; i < BULBS; i++) to[i] = i < LIT[lvl] ? 1f : 0f;
        if (!primed || !animates()) {
            System.arraycopy(to, 0, from, 0, BULBS);
            fadeStart = 0;
        } else {
            fadeStart = now;
        }
        primed = true;
        kick();
    }

    /** A steady string (Ethernet) does not twinkle. */
    @Override
    public void setSteady(boolean steady) {
        if (this.steady == steady) return;
        this.steady = steady;
        kick();
    }

    /** With reduced motion the bulbs do not twinkle and level changes are instant. */
    @Override
    public void setReducedMotion(boolean reducedMotion) {
        if (reduced == reducedMotion) return;
        reduced = reducedMotion;
        if (reduced) snap();
        kick();
    }

    @Override
    public void start() {
        if (running) return;
        running = true;
        kick();
    }

    @Override
    public void stop() {
        if (!running) return;
        running = false;
        snap();
        kick();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (changed) {
            if (!visible) snap();
            kick();
        }
        return changed;
    }

    // ---- state ----

    private boolean animates() {
        return running && !reduced && isVisible();
    }

    private boolean fading(long now) {
        return fadeStart != 0 && now - fadeStart < FADE_MS;
    }

    private boolean twinkles() {
        return animates() && !steady && level > 0;
    }

    private boolean wantsFrames(long now) {
        return animates() && (twinkles() || fading(now));
    }

    private void kick() {
        unscheduleSelf(tick);
        long now = SystemClock.uptimeMillis();
        if (wantsFrames(now)) scheduleSelf(tick, now + FRAME_MS);
        invalidateSelf();
    }

    private void snap() {
        System.arraycopy(to, 0, from, 0, BULBS);
        fadeStart = 0;
    }

    /** How lit bulb {@code i} is now, 0 to 1, before twinkling. */
    private float brightness(int i, long now) {
        if (!primed) return to[i];
        if (!fading(now)) return to[i];
        float p = (now - fadeStart) / (float) FADE_MS;
        p = p * p * (3 - 2 * p);
        return from[i] + (to[i] - from[i]) * p;
    }

    // ---- drawing ----

    @Override
    public void draw(@NonNull Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float secs = (now - epoch) / 1000f;
        int save = c.save();
        c.translate(b.left, b.top);
        c.scale(b.width() / BOX, b.height() / BOX);

        wirePaint.setAlpha(alpha);
        c.drawPath(wire, wirePaint);
        for (int i = 0; i < BULBS; i++) {
            float lit = brightness(i, now);
            if (lit > 0f && twinkles()) {
                lit *= 0.78f + 0.22f * (float) Math.sin(2 * Math.PI * freq[i] * secs + phase[i]);
            }
            drawBulb(c, i, lit);
        }
        c.restoreToCount(save);
    }

    private void drawBulb(Canvas c, int i, float lit) {
        int color = colors[i];
        c.save();
        c.translate(bx[i], by[i]);
        c.rotate(tilt[i]);
        if (lit > 0.02f) {
            // the glow around a lit bulb, in its own colour
            glowPaint.setShader(glows[i]);
            glowPaint.setAlpha((int) (alpha * 0.55f * lit));
            c.save();
            c.translate(0f, 4f);
            c.scale(3.8f, 3.8f);
            c.drawCircle(0f, 0f, 1f, glowPaint);
            c.restore();
        }
        socketPaint.setAlpha(alpha);
        c.drawRect(-0.95f, -0.2f, 0.95f, 1.3f, socketPaint);
        bulbPaint.setColor(mix(shade(color, 0.32f), color, lit));
        bulbPaint.setAlpha(alpha);
        c.drawPath(bulb, bulbPaint);
        edgePaint.setAlpha(alpha);
        c.drawPath(bulb, edgePaint);
        if (lit > 0.02f) {
            shinePaint.setAlpha((int) (alpha * 0.8f * lit));
            c.drawCircle(-0.55f, 3.2f, 0.55f, shinePaint);
        }
        c.restore();
    }

    private static int shade(int c, float f) {
        int r = (int) (((c >> 16) & 0xFF) * f), g = (int) (((c >> 8) & 0xFF) * f), b = (int) ((c & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 0xFF) + ((((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t));
        int g = (int) (((a >> 8) & 0xFF) + ((((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t));
        int bl = (int) ((a & 0xFF) + (((b & 0xFF) - (a & 0xFF)) * t));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round(BOX * density);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(BOX * density);
    }

    @Override
    public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        for (Paint p : paints) p.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

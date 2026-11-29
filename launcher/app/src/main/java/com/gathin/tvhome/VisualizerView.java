package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.view.View;

/**
 * Spectrum bars for whatever the TV is playing. Captures only while music is active and the view is started,
 * and stops redrawing once the bars have faded out, so an idle Home costs one isMusicActive() call a second.
 */
final class VisualizerView extends View implements MusicVisual {
    private static final long POLL_MS = 1000;

    private final AudioCapture capture = new AudioCapture();
    private final AudioManager audio;
    private final boolean fullscreen;
    private final int color;
    private final int color2;
    private final float[] shown = new float[AudioCapture.BANDS];
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean started;
    private boolean capturing;
    private float level;
    private float bass;
    private java.util.function.Consumer<Boolean> playingListener;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            boolean music = audio.isMusicActive();
            if (music && !capturing) {
                capturing = capture.start(getContext());
                if (capturing) playing(true);
            }
            else if (!music && capturing) stopCapture();
            if (capturing) postInvalidateOnAnimation();
            postDelayed(this, POLL_MS);
        }
    };

    VisualizerView(Context ctx, boolean fullscreen, int color, int color2) {
        super(ctx);
        this.fullscreen = fullscreen;
        this.color = color;
        this.color2 = color2;
        audio = ctx.getSystemService(AudioManager.class);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override public View view() {
        return this;
    }

    @Override public void setOnPlayingChanged(java.util.function.Consumer<Boolean> listener) {
        playingListener = listener;
    }

    private void playing(boolean playing) {
        if (playingListener != null) playingListener.accept(playing);
    }

    @Override public void start() {
        if (started) return;
        started = true;
        post(poll);
    }

    @Override public void stop() {
        started = false;
        removeCallbacks(poll);
        stopCapture();
        level = 0;
        java.util.Arrays.fill(shown, 0f);
        invalidate();
    }

    private void stopCapture() {
        if (capturing) playing(false);
        capture.stop();
        capturing = false;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        float top = fullscreen ? 0 : h * 0.35f;
        float mid = fullscreen ? h / 2f : h;
        bar.setShader(new LinearGradient(0, top, 0, mid, color, color2, Shader.TileMode.MIRROR));
        glow.setShader(new RadialGradient(w / 2f, fullscreen ? h / 2f : h, Math.max(w, h) * 0.5f,
                (color2 & 0x00FFFFFF) | 0x90000000, color2 & 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        level += ((capturing ? 1f : 0f) - level) * 0.08f;
        float targetBass = capturing ? capture.bass() : 0f;
        bass += (targetBass - bass) * (targetBass > bass ? 0.5f : 0.1f);
        for (int i = 0; i < shown.length; i++) {
            float t = capturing ? capture.bands[i] : 0f;
            shown[i] += (t - shown[i]) * (t > shown[i] ? 0.55f : 0.12f);
        }
        int w = getWidth();
        int h = getHeight();
        glow.setAlpha((int) (255 * level * Math.min(1f, bass * 1.4f)));
        canvas.drawPaint(glow);

        float slot = w / (float) shown.length;
        float gap = slot * 0.28f;
        float radius = (slot - gap) / 2f;
        float maxH = fullscreen ? h * 0.42f : h * 0.6f;
        bar.setAlpha((int) (255 * level * (fullscreen ? 1f : 0.75f)));
        for (int i = 0; i < shown.length; i++) {
            float bh = Math.max(radius * 2, shown[i] * shown[i] * maxH * level);
            float x = i * slot + gap / 2f;
            if (fullscreen) rect.set(x, h / 2f - bh, x + slot - gap, h / 2f + bh);
            else rect.set(x, h - bh, x + slot - gap, h);
            canvas.drawRoundRect(rect, radius, radius, bar);
        }
        if (capturing || level > 0.01f) postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}

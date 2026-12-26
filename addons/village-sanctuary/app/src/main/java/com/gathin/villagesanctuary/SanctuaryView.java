package com.gathin.villagesanctuary;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.Calendar;

/**
 * Hardware-friendly SurfaceView rendering the 320x180 Village Sanctuary pixel buffer
 * scaled with nearest-neighbor filtering at a capped 30 fps.
 */
final class SanctuaryView extends SurfaceView implements SurfaceHolder.Callback, WeatherStore.Listener {

    private static final String TAG = "VillageSanctuary";
    private static final long FRAME_INTERVAL_NS = 1_000_000_000L / SanctuaryConfig.TARGET_FPS;
    private static final long HINT_DURATION_MS = 6500L;

    private final Object modelLock = new Object();
    private final SanctuaryModel model = new SanctuaryModel();
    private final PixelArtScene scene = new PixelArtScene();
    private final SanctuaryTime.LightingState lighting = new SanctuaryTime.LightingState();
    private final Calendar calendar = Calendar.getInstance();

    private final int[] pixelBuffer = new int[PixelArtScene.W * PixelArtScene.H];
    private final Bitmap frameBitmap = Bitmap.createBitmap(
            PixelArtScene.W, PixelArtScene.H, Bitmap.Config.ARGB_8888);

    private final Paint blitPaint = new Paint();
    private final Rect srcRect = new Rect(0, 0, PixelArtScene.W, PixelArtScene.H);
    private final Rect dstRect = new Rect();
    private int lastCanvasW = -1;
    private int lastCanvasH = -1;

    // Pre-allocated subtle onboarding hint overlay (fades out after first ~6.5s).
    private final Paint hintBgPaint = new Paint();
    private final Paint hintBorderPaint = new Paint();
    private final Paint hintTextPaint = new Paint();
    private final RectF hintRect = new RectF();
    private static final String HINT_LABEL = "OK Gust   \u2022   \u25C0 \u25B6 Preview   \u2022   \u25B2 \u25BC HUD";

    private final WeatherStore weatherStore;
    private volatile WeatherReport latestWeather;
    private final boolean showHintOnStart;

    private HandlerThread renderThread;
    private Handler renderHandler;
    private Choreographer renderChoreographer;

    private boolean started;
    private boolean surfaceReady;
    private boolean loopScheduled;
    private long lastFrameNs;
    private long startUptimeMs;

    // Telemetry counters logged periodically (~every 5s) outside tight inner loops.
    private int statFrames;
    private long statWorkNsSum;
    private long statWorkNsMax;
    private long statWindowStartNs;

    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            loopScheduled = false;
            if (!started || !surfaceReady || renderHandler == null) {
                return;
            }
            if (lastFrameNs != 0L && (frameTimeNanos - lastFrameNs) < (FRAME_INTERVAL_NS - 2_000_000L)) {
                scheduleNextFrame();
                return;
            }
            long prevNs = (lastFrameNs == 0L) ? frameTimeNanos : lastFrameNs;
            lastFrameNs = frameTimeNanos;
            float dt = (frameTimeNanos - prevNs) / 1_000_000_000f;
            if (dt <= 0f || dt > 0.25f) {
                dt = 1f / SanctuaryConfig.TARGET_FPS;
            }

            long t0 = System.nanoTime();
            renderFrame(dt);
            long workNs = System.nanoTime() - t0;

            statFrames++;
            statWorkNsSum += workNs;
            if (workNs > statWorkNsMax) statWorkNsMax = workNs;
            if (statWindowStartNs == 0L) statWindowStartNs = t0;
            if (statFrames >= 150) {
                long spanNs = Math.max(1L, t0 - statWindowStartNs);
                float fps = statFrames * 1_000_000_000f / spanNs;
                float avgMs = (statWorkNsSum / (float) statFrames) / 1_000_000f;
                float maxMs = statWorkNsMax / 1_000_000f;
                Log.i(TAG, String.format("frames=%d fps=%.1f avgWorkMs=%.2f maxWorkMs=%.2f",
                        statFrames, fps, avgMs, maxMs));
                statFrames = 0;
                statWorkNsSum = 0L;
                statWorkNsMax = 0L;
                statWindowStartNs = t0;
            }

            scheduleNextFrame();
        }
    };

    SanctuaryView(Context context, boolean showHint) {
        super(context);
        this.showHintOnStart = showHint;
        getHolder().addCallback(this);
        setFocusable(false);

        blitPaint.setFilterBitmap(false);
        blitPaint.setDither(false);
        blitPaint.setAntiAlias(false);

        hintBgPaint.setColor(0xA60B0F17);
        hintBgPaint.setStyle(Paint.Style.FILL);
        hintBorderPaint.setColor(0x44FFFFFF);
        hintBorderPaint.setStyle(Paint.Style.STROKE);
        hintBorderPaint.setStrokeWidth(1.5f);
        hintTextPaint.setColor(0xFFEBE7DC);
        hintTextPaint.setAntiAlias(true);
        hintTextPaint.setTypeface(Typeface.SANS_SERIF);
        hintTextPaint.setTextSize(18f);

        this.weatherStore = new WeatherStore(context, this);
        this.latestWeather = weatherStore.current();
    }

    void triggerGust() {
        synchronized (modelLock) {
            model.triggerWindGust();
        }
    }

    void cyclePreview(int delta) {
        long now = SystemClock.uptimeMillis();
        synchronized (modelLock) {
            model.cyclePreview(delta, now);
        }
    }

    void setPreviewPreset(int preset) {
        long now = SystemClock.uptimeMillis();
        synchronized (modelLock) {
            model.setPreviewPreset(preset, now);
        }
    }

    void toggleHud() {
        synchronized (modelLock) {
            model.toggleHud();
        }
    }

    void setHudVisible(boolean visible) {
        synchronized (modelLock) {
            model.hudVisible = visible;
        }
    }

    boolean exitPreviewIfActive() {
        synchronized (modelLock) {
            if (!model.isPreviewActive()) {
                return false;
            }
            model.exitPreview();
            return true;
        }
    }

    void start() {
        if (started) return;
        started = true;
        startUptimeMs = SystemClock.uptimeMillis();
        lastFrameNs = 0L;
        statFrames = 0;
        statWorkNsSum = 0L;
        statWorkNsMax = 0L;
        statWindowStartNs = 0L;

        ensureRenderThread();
        weatherStore.start();
        postSchedule();
    }

    void stop() {
        started = false;
        weatherStore.stop();
        if (renderHandler != null) {
            renderHandler.post(() -> {
                if (renderChoreographer != null) {
                    renderChoreographer.removeFrameCallback(frameCallback);
                }
                loopScheduled = false;
            });
        }
    }

    void destroy() {
        stop();
        weatherStore.destroy();
        if (renderThread != null) {
            renderThread.quitSafely();
            try {
                renderThread.join(400);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            renderThread = null;
            renderHandler = null;
            renderChoreographer = null;
        }
        if (!frameBitmap.isRecycled()) {
            frameBitmap.recycle();
        }
    }

    private void ensureRenderThread() {
        if (renderThread != null) return;
        renderThread = new HandlerThread("VillageRender");
        renderThread.start();
        renderHandler = new Handler(renderThread.getLooper());
        renderHandler.post(() -> renderChoreographer = Choreographer.getInstance());
    }

    private void postSchedule() {
        if (renderHandler != null) {
            renderHandler.post(() -> {
                if (started && surfaceReady && !loopScheduled) {
                    scheduleNextFrame();
                }
            });
        }
    }

    private void scheduleNextFrame() {
        if (!started || !surfaceReady || loopScheduled || renderChoreographer == null) return;
        loopScheduled = true;
        renderChoreographer.postFrameCallback(frameCallback);
    }

    private void renderFrame(float dt) {
        SurfaceHolder holder = getHolder();
        Surface surface = holder.getSurface();
        if (surface == null || !surface.isValid()) return;

        long wallNowMs = System.currentTimeMillis();
        long upNowMs = SystemClock.uptimeMillis();
        calendar.setTimeInMillis(wallNowMs);
        int hour24 = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        int second = calendar.get(Calendar.SECOND);
        float realMinuteOfDay = hour24 * 60f + minute + second / 60f;
        WeatherReport report = latestWeather;

        synchronized (modelLock) {
            model.step(dt, report, upNowMs);
            float effMinute = model.effectiveMinuteOfDay(
                    realMinuteOfDay, report.sunriseMinute, report.sunsetMinute);
            WeatherKind effWeather = model.effectiveWeather(report);
            int remSec = model.previewRemainingSec(upNowMs);
            SanctuaryTime.evaluate(effMinute, report.sunriseMinute, report.sunsetMinute,
                    effWeather, model.lightningFlash, lighting);
            scene.render(model, lighting, report, hour24, minute, remSec, pixelBuffer);
        }

        frameBitmap.setPixels(pixelBuffer, 0, PixelArtScene.W, 0, 0, PixelArtScene.W, PixelArtScene.H);

        Canvas canvas = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                canvas = holder.lockHardwareCanvas();
            } else {
                canvas = holder.lockCanvas();
            }
        } catch (Throwable ignored) {
            canvas = null;
        }
        if (canvas == null && surface.isValid()) {
            try {
                canvas = holder.lockCanvas();
            } catch (Throwable ignored) {
                canvas = null;
            }
        }
        if (canvas == null) return;

        try {
            int cw = canvas.getWidth();
            int ch = canvas.getHeight();
            if (cw != lastCanvasW || ch != lastCanvasH) {
                updateDstRect(cw, ch);
                lastCanvasW = cw;
                lastCanvasH = ch;
            }
            canvas.drawBitmap(frameBitmap, srcRect, dstRect, blitPaint);

            if (showHintOnStart) {
                long elapsedMs = upNowMs - startUptimeMs;
                if (elapsedMs < HINT_DURATION_MS) {
                    drawStartupHint(canvas, cw, ch, elapsedMs);
                }
            }
        } finally {
            try {
                holder.unlockCanvasAndPost(canvas);
            } catch (Throwable ignored) {
            }
        }
    }

    private void updateDstRect(int cw, int ch) {
        if (cw <= 0 || ch <= 0) {
            dstRect.set(0, 0, PixelArtScene.W, PixelArtScene.H);
            return;
        }
        float targetRatio = PixelArtScene.W / (float) PixelArtScene.H;
        float canvasRatio = cw / (float) ch;
        if (Math.abs(canvasRatio - targetRatio) < 0.02f) {
            dstRect.set(0, 0, cw, ch);
        } else if (canvasRatio > targetRatio) {
            int scaledH = Math.round(cw / targetRatio);
            int dy = (ch - scaledH) / 2;
            dstRect.set(0, dy, cw, dy + scaledH);
        } else {
            int scaledW = Math.round(ch * targetRatio);
            int dx = (cw - scaledW) / 2;
            dstRect.set(dx, 0, dx + scaledW, ch);
        }
    }

    private void drawStartupHint(Canvas c, int cw, int ch, long elapsedMs) {
        float alpha = 1f;
        if (elapsedMs > HINT_DURATION_MS - 1200L) {
            alpha = Math.max(0f, (HINT_DURATION_MS - elapsedMs) / 1200f);
        }
        int aBg = Math.round(166 * alpha);
        int aBorder = Math.round(68 * alpha);
        int aText = Math.round(235 * alpha);
        if (aText <= 4) return;

        hintBgPaint.setAlpha(aBg);
        hintBorderPaint.setAlpha(aBorder);
        hintTextPaint.setAlpha(aText);
        float scale = cw / 1280f;
        hintTextPaint.setTextSize(17f * scale);

        float textW = hintTextPaint.measureText(HINT_LABEL);
        float padH = 22f * scale;
        float boxH = 38f * scale;
        float boxW = textW + padH * 2f;
        float right = cw - 28f * scale;
        float bottom = ch - 24f * scale;
        hintRect.set(right - boxW, bottom - boxH, right, bottom);

        float rad = 14f * scale;
        c.drawRoundRect(hintRect, rad, rad, hintBgPaint);
        c.drawRoundRect(hintRect, rad, rad, hintBorderPaint);
        float baseY = bottom - (boxH - hintTextPaint.getTextSize()) * 0.5f - 2f * scale;
        c.drawText(HINT_LABEL, right - boxW + padH, baseY, hintTextPaint);
    }

    @Override
    public void onWeather(WeatherReport report) {
        if (report != null) {
            this.latestWeather = report;
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        postSchedule();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        lastCanvasW = -1;
        lastCanvasH = -1;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        if (renderHandler != null) {
            renderHandler.post(() -> {
                if (renderChoreographer != null) {
                    renderChoreographer.removeFrameCallback(frameCallback);
                }
                loopScheduled = false;
            });
        }
    }
}

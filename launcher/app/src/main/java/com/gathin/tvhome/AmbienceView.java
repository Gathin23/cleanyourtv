package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.media.AudioManager;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.SystemClock;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Hosts {@link AmbienceRenderer} on its own GL thread. Fullscreen (the screensaver) draws into a SurfaceView,
 * whose frames go straight to the compositor without redrawing the window. Home needs the trails between the
 * wallpaper and the tiles, which only a TextureView can do, and every TextureView frame redraws the window, so
 * Home runs at 30 fps. The surface exists only while music plays, and is a fraction of the screen (a third on
 * low-RAM TVs, half otherwise, unless visualizer_resolution sets it) that the compositor scales up. When frames keep arriving late the thread drops to
 * 30 fps, then to the renderer's lite mode.
 */
final class AmbienceView extends FrameLayout implements MusicVisual {
    private static final String TAG = "AmbienceView";
    private static final long POLL_MS = 1000;
    /** Long enough for the renderer to fade the trails out before the surface goes. */
    private static final long HIDE_AFTER_MS = 1500;
    private static final long LOW_RAM_BYTES = 3L << 30;
    private static final long PATIENCE_MS = 10_000;
    private static final long MOST_PATIENCE_MS = 300_000;
    private static final int MEASURE_FRAMES = 45;
    private static final float VSYNC_MS = 16.7f;

    private final AudioCapture capture;
    private final AudioManager audio;
    private final AmbienceRenderer renderer;
    private final boolean fullscreen;
    private final float scale;
    private View surfaceView;
    private volatile boolean started;
    private volatile boolean capturing;
    private GlThread thread;
    private java.util.function.Consumer<Boolean> playingListener;

    private final Runnable hide = () -> {
        if (surfaceView != null && !capturing) {
            removeView(surfaceView);
            surfaceView = null;
        }
    };

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            boolean music = audio.isMusicActive();
            if (music && !capturing) {
                capturing = capture.start(getContext());
                if (capturing) {
                    show();
                    playing(true);
                }
            } else if (!music && capturing) {
                stopCapture();
            }
            postDelayed(this, POLL_MS);
        }
    };

    AmbienceView(Context ctx, boolean fullscreen, VisualizerOptions options) {
        super(ctx);
        this.fullscreen = fullscreen;
        capture = new AudioCapture(options.get(VisualizerOptions.REACTION) == VisualizerOptions.TIGHT);
        audio = ctx.getSystemService(AudioManager.class);
        renderer = new AmbienceRenderer(options, fullscreen ? 1f : 0.8f, fullscreen);
        int resolution = options.get(VisualizerOptions.RESOLUTION);
        ActivityManager am = ctx.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(memory);
        scale = resolution > 0 ? Math.max(25, resolution) / 100f
                : am.isLowRamDevice() || memory.totalMem < LOW_RAM_BYTES ? 1f / 3 : 0.5f;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override public View view() {
        return this;
    }

    @Override public void options(VisualizerOptions options) {
        renderer.options(options);
    }

    @Override public void preview(int effect) {
        renderer.preview(effect);
    }

    @Override public void skip() {
        renderer.skip();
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
    }

    private void stopCapture() {
        if (capturing) playing(false);
        capturing = false;
        capture.stop();
        removeCallbacks(hide);
        postDelayed(hide, HIDE_AFTER_MS);
    }

    private void show() {
        removeCallbacks(hide);
        if (surfaceView != null) return;
        surfaceView = fullscreen ? newSurfaceView() : newTextureView();
        addView(surfaceView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private int scaled(int pixels) {
        return Math.max(1, Math.round(pixels * scale));
    }

    private View newSurfaceView() {
        SurfaceView view = new SurfaceView(getContext());
        view.getHolder().setFormat(PixelFormat.OPAQUE);
        int screenW = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int screenH = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        view.getHolder().setFixedSize(scaled(screenW), scaled(screenH));
        view.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) {}

            /** The buffers have the fixed size only from here; a renderer started earlier draws into a corner. */
            @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                startThread(holder.getSurface(), width, height, 16);
            }

            @Override public void surfaceDestroyed(SurfaceHolder holder) {
                stopThread();
            }
        });
        return view;
    }

    private View newTextureView() {
        TextureView view = new TextureView(getContext());
        view.setOpaque(false);
        view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                int w = scaled(width);
                int h = scaled(height);
                surface.setDefaultBufferSize(w, h);
                startThread(surface, w, h, 33);
            }

            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {}

            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                stopThread();
                return true;
            }

            @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
        });
        return view;
    }

    private void startThread(Object window, int w, int h, long frameMs) {
        stopThread();
        thread = new GlThread(window, w, h, frameMs);
        thread.start();
    }

    private void stopThread() {
        GlThread t = thread;
        thread = null;
        if (t == null) return;
        t.running = false;
        try {
            t.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        removeCallbacks(hide);
        super.onDetachedFromWindow();
    }

    private final class GlThread extends Thread {
        private final Object window;
        private final int width;
        private final int height;
        private final long baseFrameMs;
        volatile boolean running = true;

        GlThread(Object window, int width, int height, long frameMs) {
            super("AmbienceGL");
            this.window = window;
            this.width = width;
            this.height = height;
            this.baseFrameMs = frameMs;
        }

        @Override
        public void run() {
            EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] version = new int[2];
            EGL14.eglInitialize(display, version, 0, version, 1);
            int[] attributes = {
                    EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1];
            int[] count = new int[1];
            EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0);
            EGLContext context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                    new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
            EGLSurface surface = EGL14.eglCreateWindowSurface(display, configs[0], window,
                    new int[] {EGL14.EGL_NONE}, 0);
            try {
                EGL14.eglMakeCurrent(display, surface, surface, context);
                renderer.init(width, height);
                loop(display, surface);
                renderer.release();
            } catch (RuntimeException e) {
                Log.w(TAG, "visualizer stopped", e);
            } finally {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                EGL14.eglDestroySurface(display, surface);
                EGL14.eglDestroyContext(display, context);
            }
        }

        private void loop(EGLDisplay display, EGLSurface surface) {
            long frameMs = baseFrameMs;
            long windowStart = SystemClock.uptimeMillis();
            int frames = 0;
            long next = windowStart;
            long slowedAt = 0;
            int slowedFor = 0;
            long tryAfter = PATIENCE_MS;
            int settling = 4;
            int late = 0;
            Resolution resolution = new Resolution();
            while (running) {
                resolution.limit(renderer.smallest());
                renderer.scale(resolution.scale());
                boolean probe = resolution.wantsProbe();
                if (probe) GLES20.glFinish();
                long start = System.nanoTime();
                if (!renderer.frame(capture, capturing && started)) {
                    EGL14.eglSwapBuffers(display, surface);
                    SystemClock.sleep(100);
                    continue;
                }
                if (probe) {
                    long made = System.nanoTime();
                    GLES20.glFinish();
                    float before = resolution.scale();
                    resolution.probed((System.nanoTime() - start) / 1e6f, (made - start) / 1e6f, Math.max(frameMs, VSYNC_MS));
                    if (resolution.scale() != before) Log.i(TAG, "there is room, drawing at " + resolution.scale());
                }
                EGL14.eglSwapBuffers(display, surface);
                long now = SystemClock.uptimeMillis();
                if (++frames == MEASURE_FRAMES) {
                    float took = (now - windowStart) / (float) frames;
                    // Getting going takes longer than what comes after it.
                    settling--;
                    float due = Math.max(frameMs, VSYNC_MS);
                    boolean eased = false;
                    if (settling <= 0) {
                        // Fewer pixels first: slowing down would stay for what comes after.
                        if (!renderer.ownSize()) {
                            eased = resolution.frames(took, due, took * frames / 1000f, renderer.changes());
                            if (eased) Log.i(TAG, "frames took " + took + " ms, drawing at " + resolution.scale());
                        }
                        if (!eased && took > due + 1.3f && renderer.easeScene()) {
                            eased = true;
                            Log.i(TAG, "the scene took " + took + " ms a frame, so it gets fewer pixels");
                        }
                        late = !eased && took > due * 1.28f ? late + 1 : 0;
                    }
                    if (late == 2) {
                        late = 0;
                        if (frameMs < 33) frameMs = 33;
                        else renderer.setLite(true);
                        slowedAt = now;
                        slowedFor = renderer.changes();
                        // Each time it turns out too much, longer until the next try.
                        tryAfter = Math.min(MOST_PATIENCE_MS, tryAfter * 2);
                        Log.i(TAG, width + "x" + height + " took " + took + " ms a frame, slowing down");
                    }
                    // What was too much may be over by now, but not while the same is still on: trying makes it stutter.
                    if (frameMs > baseFrameMs && !eased && now - slowedAt > tryAfter && renderer.changes() != slowedFor) {
                        frameMs = baseFrameMs;
                        renderer.setLite(false);
                        slowedAt = now;
                        Log.i(TAG, "trying full speed again");
                    }
                    frames = 0;
                    windowStart = now;
                }
                next = Math.max(next + frameMs, now);
                long rest = next - now;
                if (rest > 0) SystemClock.sleep(rest);
            }
        }
    }
}

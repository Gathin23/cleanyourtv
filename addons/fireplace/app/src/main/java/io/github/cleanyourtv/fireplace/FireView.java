package io.github.cleanyourtv.fireplace;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Choreographer;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.util.Arrays;

/**
 * The fireplace on a render thread: steps the fire, renders the 640x360 pixel frame and scales it to the screen
 * without filtering. Frames are paced by vsync (Choreographer on the render thread's looper) at 30 a second. The
 * hearth, fire and renderer are built and touched by the render thread alone. Same structure as Koi Pond's PondView.
 */
public class FireView extends SurfaceView implements SurfaceHolder.Callback, Choreographer.FrameCallback {

    private static final String TAG = "Fireplace";
    private static final int W = Hearth.W, H = Hearth.H;
    private static final long FRAME_NS = 1_000_000_000L / 30;
    /** A vsync this much before a full frame interval still draws, so vsync jitter never skips a frame. */
    private static final long FRAME_SLACK_NS = 4_000_000L;
    private static final long MAX_STEP_NS = 100_000_000L;
    private static final int STATS_FRAMES = 300;
    /** Null hardware canvases in a row, with the surface valid, before the software canvas is tried. */
    private static final int HARDWARE_NULL_LIMIT = 3;

    private final long seed;
    private final int[] frame = new int[W * H];
    private final Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Paint pixelPaint = new Paint();
    private final Rect src = new Rect(0, 0, W, H);
    private final Rect dst = new Rect();

    private final long[] frameNs = new long[STATS_FRAMES];
    private final long[] sortedNs = new long[STATS_FRAMES];
    private int statsCount;

    // Render-thread state, built on the first frame off the UI thread and kept for the view's life.
    private Fire fire;
    private FireRenderer renderer;
    private Choreographer choreographer;
    private long lastFrameNs;
    private boolean useHardwareCanvas = true;
    private int hardwareNulls;

    // UI-thread lifecycle.
    private boolean started, surfaceReady;
    private HandlerThread thread;
    private volatile boolean alive;

    public FireView(Context context) {
        super(context);
        seed = System.nanoTime();
        getHolder().addCallback(this);
        setKeepScreenOn(true);
        pixelPaint.setFilterBitmap(false);
        pixelPaint.setAntiAlias(false);
        pixelPaint.setDither(false);
    }

    /** Starts drawing once the surface exists too. */
    public void start() {
        started = true;
        startThread();
    }

    /** Stops drawing and waits for the render thread to finish. */
    public void stop() {
        started = false;
        stopThread();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        startThread();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        // The render thread reads the canvas size every frame.
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        stopThread();
    }

    private void startThread() {
        if (!started || !surfaceReady || thread != null) return;
        alive = true;
        HandlerThread t = new HandlerThread("Fireplace");
        t.start();
        thread = t;
        new Handler(t.getLooper()).post(this::begin);
    }

    private void stopThread() {
        HandlerThread t = thread;
        if (t == null) return;
        alive = false;
        // A frame in progress finishes first; no frame callback runs after the looper quits.
        t.quit();
        boolean interrupted = false;
        while (true) {
            try {
                t.join();
                break;
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        thread = null;
        if (interrupted) Thread.currentThread().interrupt();
    }

    // ---- Render thread ----

    private void begin() {
        if (fire == null) {
            long t0 = System.nanoTime();
            renderer = new FireRenderer(hearth());
            fire = new Fire(seed);
            Log.i(TAG, "ready in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
        }
        lastFrameNs = 0;
        choreographer = Choreographer.getInstance();
        choreographer.postFrameCallback(this);
    }

    /**
     * The baked hearth from the app's cache folder, or baked now and saved there. The file is named after the
     * install time, so an update bakes afresh; older files are deleted.
     */
    private Hearth hearth() {
        File dir = getContext().getCacheDir();
        long installed;
        try {
            installed = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0).lastUpdateTime;
        } catch (PackageManager.NameNotFoundException e) {
            installed = 0;
        }
        File file = new File(dir, "hearth-" + installed + ".bin");
        try (FileChannel ch = new RandomAccessFile(file, "r").getChannel()) {
            return Hearth.read(ch);
        } catch (IOException e) {
            Log.i(TAG, "baking the hearth: " + e.getMessage());
        }
        Hearth h = new Hearth();
        File[] old = dir.listFiles((d, name) -> name.startsWith("hearth-"));
        if (old != null) for (File f : old) if (!f.delete()) Log.w(TAG, "could not delete " + f);
        File tmp = new File(dir, "hearth.tmp");
        try (FileChannel ch = new RandomAccessFile(tmp, "rw").getChannel()) {
            ch.truncate(0);
            h.write(ch);
        } catch (IOException e) {
            Log.w(TAG, "could not save the hearth", e);
            return h;
        }
        if (!tmp.renameTo(file)) Log.w(TAG, "could not save the hearth as " + file);
        return h;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!alive) return;
        choreographer.postFrameCallback(this);
        if (lastFrameNs != 0 && frameTimeNanos - lastFrameNs < FRAME_NS - FRAME_SLACK_NS) return;
        // Time steps come from vsync timestamps, so render-time jitter does not reach the motion.
        long deltaNs = lastFrameNs == 0 ? 0L : Math.max(0L, Math.min(MAX_STEP_NS, frameTimeNanos - lastFrameNs));
        lastFrameNs = frameTimeNanos;

        long start = System.nanoTime();
        fire.step(deltaNs / 1e9f);
        renderer.render(fire, frame);
        bitmap.setPixels(frame, 0, W, 0, 0, W, H);
        Canvas canvas = lockCanvas(getHolder());
        if (canvas != null) {
            try {
                drawFrame(canvas);
            } finally {
                getHolder().unlockCanvasAndPost(canvas);
            }
        }
        recordStats(System.nanoTime() - start);
    }

    /**
     * The hardware canvas, or the software one where it does not work. SurfaceView's lockHardwareCanvas catches a
     * failure itself and returns null, so a run of nulls while the surface is valid is the sign to switch; a single
     * null, or one the software canvas shares, is only the surface not being ready yet.
     */
    private Canvas lockCanvas(SurfaceHolder holder) {
        if (useHardwareCanvas) {
            Canvas c = null;
            try {
                c = holder.lockHardwareCanvas();
            } catch (RuntimeException e) {
                Log.w(TAG, "lockHardwareCanvas failed, using lockCanvas", e);
                useHardwareCanvas = false;
            }
            if (c != null) {
                hardwareNulls = 0;
                return c;
            }
            if (useHardwareCanvas) {
                if (!holder.getSurface().isValid() || ++hardwareNulls < HARDWARE_NULL_LIMIT) return null;
                hardwareNulls = 0;
                Canvas software = holder.lockCanvas();
                if (software != null) {
                    Log.w(TAG, "lockHardwareCanvas keeps returning null, using lockCanvas");
                    useHardwareCanvas = false;
                }
                return software;
            }
        }
        return holder.lockCanvas();
    }

    private void drawFrame(Canvas canvas) {
        int cw = canvas.getWidth(), ch = canvas.getHeight();
        // Largest 16:9 rectangle that fits, centred; on a 16:9 TV it is the whole surface.
        int w = cw, h = cw * H / W;
        if (h > ch) {
            h = ch;
            w = ch * W / H;
        }
        int left = (cw - w) / 2, top = (ch - h) / 2;
        dst.set(left, top, left + w, top + h);
        if (w != cw || h != ch) canvas.drawColor(Color.BLACK);
        canvas.drawBitmap(bitmap, src, dst, pixelPaint);
    }

    private void recordStats(long workNs) {
        frameNs[statsCount++] = workNs;
        if (statsCount < STATS_FRAMES) return;
        statsCount = 0;
        long sum = 0;
        for (long v : frameNs) sum += v;
        System.arraycopy(frameNs, 0, sortedNs, 0, STATS_FRAMES);
        Arrays.sort(sortedNs);
        long p99 = sortedNs[(int) Math.ceil(STATS_FRAMES * 0.99) - 1];
        Log.i(TAG, "frame avg " + (sum / STATS_FRAMES) / 1000 / 1000f + " ms, p99 " + p99 / 1000 / 1000f
                + " ms over " + STATS_FRAMES + " frames, " + (useHardwareCanvas ? "hardware" : "software") + " canvas");
    }
}

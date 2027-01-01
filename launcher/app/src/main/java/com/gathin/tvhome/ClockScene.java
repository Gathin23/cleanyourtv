package com.gathin.tvhome;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The clock screensaver's scene (layout dream_clock): the thin clock and date over a slow ambient glow or a
 * photo. Shared by ClockDream (the system screensaver) and ClockActivity (Home left idle).
 *
 * <p>The on-TV Settings menu (LauncherSettingsActivity) writes choices into the {@link Config#SETTINGS_NAME}
 * preferences; this scene reads them here so the clock and the photo slideshow can be tuned without a theme push.
 *
 * <p>Photo display: <b>Fit</b> shows the whole photo with black bars (static). <b>Fill</b> covers the screen
 * (face-aware crop, static). <b>Ken Burns</b> also covers the screen but adds a slow pan/zoom. The zoom is driven
 * by one shared, continuously-running "breath" animator that BOTH photo layers read, so during a crossfade the
 * outgoing and incoming photos are always at the same zoom moving the same way — the dissolve is seamless and the
 * motion never restarts or halts at a photo change. Each photo keeps its own face-anchored framing and a gentle
 * per-photo pan. All of it is applied as an image matrix, so nothing is ever letterboxed.
 */
final class ClockScene {

    private static final long MOVE_MS = 60_000L;
    private static final int GLOW_STEPS = 16;
    private static final long GLOW_STEP_MS = 500L;
    private static final int[] PALETTE = {0xFF2B5CFF, 0xFF00A39A, 0xFF8A3FFC, 0xFFE0661B, 0xFFD6336C};
    /** One half-breath (cover -> zoomed); it reverses, so a full in-and-out cycle is twice this. */
    private static final long BREATH_MS = 22_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final View content;
    private final ClockRefresh clockRefresh;
    private final ImageView ambient;
    /** A second photo layer above {@link #ambient}, below the clock, used for cross-fade and slide transitions. */
    private final ImageView incoming;
    /** A black overlay above the photos (below the clock) that dims them per the brightness setting. */
    private final View dim;
    private final GradientDrawable glow;
    private final TextClock timeClock;
    private final TextClock dateClock;
    private int colorIndex;
    private int glowColor;
    private boolean wallpaperShown;
    private boolean glowOff;
    private boolean trueColor;
    private File wallpaperFile;
    private float photoDimFrac;
    private Resources wallpaperRes;
    private int wallpaperGeneration;
    private List<File> rotation;
    private long rotationMs;
    private String order;
    private Map<String, Set<String>> moods;
    private String latitude, longitude;

    // ---- On-TV settings (read in useHomeWallpaper) ----
    private boolean clockEnabled = true;
    private String clockPosition = "alternate";
    private long posMs = 10_000L;
    private float clockScale = 1f;
    /** photo_display_mode: "fit" (whole photo, bars), "fill" (cover, face-aware, static) or "kenburns" (cover + motion). */
    private String displayMode = "fit";
    /** photo_transition: "none", "crossfade", "fadeblack" or "slide". */
    private String transition = "crossfade";
    private boolean remoteSkip = false;

    /** The last few photos shown, so a left-press can step back even in shuffle order. */
    private final Deque<File> history = new ArrayDeque<>();
    private TextView hint;
    private boolean transitioning;

    /** The one shared zoom "breath" (0 = cover, 1 = zoomed), read by both photo layers so their zoom matches. */
    private ValueAnimator kbPhase;
    private float kbDepth = 0.40f;
    private float kbMotionScale = 1f;
    /** A freshly-decoded photo's size, face centre (normalised) and pan direction; assigned to a layer in present(). */
    private int currentImgW, currentImgH;
    private float currentFaceX = 0.5f, currentFaceY = 0.5f;
    private float currentPanX, currentPanY;
    /** Per-layer framing the breath reads each frame: base layer (a*) and incoming layer (i*). */
    private int aImgW, aImgH;
    private float aFx = 0.5f, aFy = 0.5f, aPanX, aPanY;
    private int iImgW, iImgH;
    private float iFx = 0.5f, iFy = 0.5f, iPanX, iPanY;
    /** Reused each frame so the 60fps breath allocates no Matrix objects (less GC on a weak TV). */
    private final Matrix frameMatrix = new Matrix();

    /** A photo already decoded AND face-analysed, so showing it at a transition costs nothing heavy. */
    private static final class Ready {
        final File file;
        final Bitmap bmp;
        final float fx, fy;
        final int w, h;
        Ready(File file, Bitmap bmp, float fx, float fy, int w, int h) {
            this.file = file; this.bmp = bmp; this.fx = fx; this.fy = fy; this.w = w; this.h = h;
        }
    }
    /** The next photo, prepared in the quiet middle of the interval so no decode happens at the swap. */
    private Ready prefetched;
    private boolean prefetching;

    private boolean clockRight;

    private final Runnable positionTick = new Runnable() {
        @Override
        public void run() {
            moveClockToNextCorner();
            handler.postDelayed(this, posMs);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            shiftGlow();
            handler.postDelayed(this, MOVE_MS);
        }
    };

    /** Advances the photo on its own timer (the glow tick stays at a minute), so the interval can be seconds. */
    private final Runnable photoTick = new Runnable() {
        @Override
        public void run() {
            advancePhoto();
            handler.postDelayed(this, Math.max(2000L, rotationMs));
        }
    };

    private final Runnable hideHint = new Runnable() {
        @Override
        public void run() {
            if (hint != null) hint.animate().alpha(0f).setDuration(800).start();
        }
    };

    /** Decodes + face-detects the next photo ahead of time, away from the transition, so the swap is cheap. */
    private final Runnable prefetchTick = new Runnable() {
        @Override
        public void run() {
            if (rotation == null || rotation.size() < 2 || prefetching || prefetched != null
                    || wallpaperFile == null) return;
            File next = WallpaperRotation.pick(playable(), wallpaperFile.getName(), order, random);
            if (next == null || next.equals(wallpaperFile)) return;
            loadOrPrefetch(next, null, true);
        }
    };

    /** Queue the next photo's decode for the quiet middle of the interval (after this crossfade finishes). */
    private void schedulePrefetch() {
        handler.removeCallbacks(prefetchTick);
        handler.postDelayed(prefetchTick, 1500L);
    }

    /** root is the inflated dream_clock layout. */
    ClockScene(View root) {
        content = root.findViewById(R.id.dreamContent);
        clockRefresh = new ClockRefresh(content);
        ambient = root.findViewById(R.id.dreamAmbient);
        timeClock = root.findViewById(R.id.dreamTime);
        dateClock = root.findViewById(R.id.dreamDate);
        glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        ambient.setBackground(glow);
        ambient.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                glow.setGradientRadius((r - l) * 0.55f));
        colorIndex = random.nextInt(PALETTE.length);
        setGlow(PALETTE[colorIndex]);
        ViewGroup parent = (ViewGroup) ambient.getParent();
        Context ctx = parent.getContext();
        incoming = new ImageView(ctx);
        incoming.setVisibility(View.GONE);
        incoming.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        parent.addView(incoming, parent.indexOfChild(ambient) + 1,
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        dim = new View(ctx);
        dim.setBackgroundColor(0xFF000000);
        dim.setAlpha(0f);
        dim.setVisibility(View.GONE);
        dim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        parent.addView(dim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        dim.setZ(10f);
        content.setZ(20f);
    }

    void start() {
        content.setVisibility(clockEnabled ? View.VISIBLE : View.GONE);
        if (clockEnabled) {
            content.setAlpha(0f);
            content.post(() -> {
                placeClock();
                content.animate().alpha(1f).setDuration(1200).start();
            });
            clockRefresh.start();
        }
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, MOVE_MS);
        if (clockEnabled && "alternate".equals(clockPosition)) {
            handler.removeCallbacks(positionTick);
            handler.postDelayed(positionTick, posMs);
        }
        if (rotationMs > 0 && rotation != null && rotation.size() >= 2) {
            handler.removeCallbacks(photoTick);
            handler.postDelayed(photoTick, rotationMs);
        }
        if (wallpaperFile != null && !wallpaperShown) loadOrPrefetch(wallpaperFile, "none", false);
        else if (wallpaperShown) {
            ensureKbPhase();
            schedulePrefetch();
        }
        showHint();
    }

    void stop() {
        handler.removeCallbacksAndMessages(null);
        clockRefresh.stop();
        content.animate().cancel();
        ambient.animate().cancel();
        incoming.animate().cancel();
        stopKbPhase();
        wallpaperGeneration++;
        prefetching = false;
        prefetched = null;   // drop the cache; never recycle — a view may still be drawing the bitmap
    }

    /** Read the on-TV settings, apply the clock's format/seconds/date, and prepare the photo slideshow. */
    void useHomeWallpaper(Context ctx) {
        Config cfg;
        try {
            cfg = Config.load(ctx);
        } catch (RuntimeException e) {
            return;
        }
        SharedPreferences s = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        clockEnabled = s.getBoolean("clock_enabled", true);
        clockPosition = s.getString("clock_position", "alternate");
        posMs = Math.max(3, Math.min(120, s.getInt("clock_swap_seconds", 10))) * 1000L;
        clockScale = clockSizeScale(s.getString("clock_size", "medium"));
        displayMode = s.getString("photo_display_mode", "fit");
        // Built-in art has no subject to pan around, so Ken Burns is pointless (and wanders into the edges):
        // fall back to a static centred fill for the synthetic source.
        if (cfg.screensaverSynthetic && "kenburns".equals(displayMode)) displayMode = "fill";
        transition = s.getString("photo_transition", "crossfade");
        remoteSkip = s.getBoolean("remote_skip", false);
        kbDepth = kbDepthValue(s.getString("kb_depth", "medium"));
        kbMotionScale = motionScaleValue(s.getString("kb_speed", "medium"));
        if (!"left".equals(clockPosition) && !"right".equals(clockPosition) && !"alternate".equals(clockPosition))
            clockPosition = "alternate";
        if ("right".equals(clockPosition)) clockRight = true;
        else if ("left".equals(clockPosition)) clockRight = false;
        applyClockText(cfg.clockFormat, s.getBoolean("clock_seconds", false),
                s.getInt("clock_date_mode", 4));

        glowOff = !cfg.clockGlow;
        if (glowOff) ambient.setBackground(null);
        if (!cfg.clockWallpaper) return;
        if (cfg.screensaverWallpapers.isEmpty()) {
            wallpaperFile = null;
        } else {
            rotation = new ArrayList<>(cfg.screensaverWallpapers);
            String shown = ctx.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE)
                    .getString("image", "");
            File current = WallpaperRotation.find(rotation, shown);
            wallpaperFile = current != null ? current : rotation.get(0);
            int intervalSec = s.getInt("photo_interval_seconds", cfg.wallpaperRotationMinutes * 60);
            rotationMs = intervalSec > 0 ? intervalSec * 1000L : 0L;
            order = cfg.wallpaperOrder;
            moods = cfg.screensaverMoods;
            latitude = moods.isEmpty() ? "" : ctx.getString(R.string.latitude);
            longitude = moods.isEmpty() ? "" : ctx.getString(R.string.longitude);
        }
        trueColor = cfg.wallpaperTrueColor;
        photoDimFrac = Math.max(0, Math.min(90, cfg.clockWallpaperDim)) / 100f;
        dim.setAlpha(photoDimFrac);
        wallpaperRes = ctx.getResources();
    }

    private static float clockSizeScale(String size) {
        if ("small".equals(size)) return 0.82f;
        if ("large".equals(size)) return 1.22f;
        return 1f;
    }

    /** The time clock's seconds and the date line's content, keeping the 12/24-hour choice ClockFormat set. */
    private void applyClockText(String clockFormat, boolean seconds, int dateMode) {
        if (timeClock != null) {
            String p12 = seconds ? "h:mm:ss" : "h:mm";
            String p24 = seconds ? "HH:mm:ss" : "HH:mm";
            if ("12".equals(clockFormat)) p24 = p12;
            else if ("24".equals(clockFormat)) p12 = p24;
            timeClock.setFormat12Hour(p12);
            timeClock.setFormat24Hour(p24);
        }
        if (dateClock != null) {
            String pattern = datePattern(dateMode);
            if (pattern == null) {
                dateClock.setVisibility(View.GONE);
            } else {
                dateClock.setVisibility(View.VISIBLE);
                dateClock.setFormat12Hour(pattern);
                dateClock.setFormat24Hour(pattern);
            }
        }
    }

    /** null hides the date line. */
    private static String datePattern(int mode) {
        switch (mode) {
            case 0: return null;
            case 1: return "EEE d";
            case 2: return "d MMM";
            case 3: return "EEE, d MMM";
            default: return "EEE, d MMM yyyy";
        }
    }

    /**
     * Decode + face-detect a photo on a background thread. With prefetchOnly it is cached as {@link #prefetched}
     * for a later swap; otherwise it is shown now with the given transition. The heavy work (decode + face
     * detection) is the cause of the brief stall near a swap, so prefetching moves it off the transition moment.
     */
    private void loadOrPrefetch(File file, String how, boolean prefetchOnly) {
        boolean deep = trueColor;
        Resources res = wallpaperRes;
        DisplayMetrics dm = res.getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        int generation = prefetchOnly ? wallpaperGeneration : ++wallpaperGeneration;
        if (prefetchOnly) prefetching = true;
        new Thread(() -> {
            Bitmap bmp = decode(file, w, h, deep);
            float[] face = bmp != null ? FaceCrop.center(bmp) : null;   // off the main thread
            handler.post(() -> {
                if (generation != wallpaperGeneration || bmp == null) {
                    if (prefetchOnly) prefetching = false;
                    return;   // superseded/failed decode: drop it, let GC reclaim
                }
                Ready r = new Ready(file, bmp, face != null ? face[0] : 0.5f,
                        face != null ? face[1] : 0.5f, bmp.getWidth(), bmp.getHeight());
                if (prefetchOnly) {
                    prefetched = r;
                    prefetching = false;
                } else {
                    showReady(r, how);
                }
            });
        }, "clock-wallpaper").start();
    }

    /** Put an already-decoded photo on screen (cheap: no decode or face work here), then queue the next one. */
    private void showReady(Ready r, String how) {
        currentImgW = r.w;
        currentImgH = r.h;
        currentFaceX = r.fx;
        currentFaceY = r.fy;
        currentPanX = random.nextFloat() * 2f - 1f;
        currentPanY = (random.nextFloat() * 2f - 1f) * 0.6f;
        present(new BitmapDrawable(wallpaperRes, r.bmp), how);
        schedulePrefetch();
    }

    /** Put the decoded photo on screen with the chosen transition; the shared breath drives any Ken Burns motion. */
    private void present(Drawable drawable, String how) {
        boolean first = !wallpaperShown;
        wallpaperShown = true;
        dim.setVisibility(View.VISIBLE);
        boolean matrixMode = "kenburns".equals(displayMode) || "fill".equals(displayMode);
        ImageView.ScaleType scale = matrixMode ? ImageView.ScaleType.MATRIX : ImageView.ScaleType.FIT_CENTER;
        if (first || "none".equals(how) || transitioning) {
            ambient.animate().cancel();
            incoming.setVisibility(View.GONE);
            ambient.setAlpha(1f);
            ambient.setTranslationX(0f);
            ambient.setScaleType(scale);
            ambient.setImageDrawable(drawable);
            ambient.setBackground(null);
            assignLayer(false);
            frameLayer(ambient, aImgW, aImgH, aFx, aFy, aPanX, aPanY);
            return;
        }
        incoming.setScaleType(scale);
        incoming.setImageDrawable(drawable);
        assignLayer(true);
        if (matrixMode) applyFrame(incoming, phaseNow(), iImgW, iImgH, iFx, iFy, iPanX, iPanY);
        switch (how) {
            case "crossfade":
                incoming.setTranslationX(0f);
                incoming.setAlpha(0f);
                incoming.setVisibility(View.VISIBLE);
                ensureKbPhase();
                transitioning = true;
                incoming.animate().alpha(1f).setDuration(900).withLayer()
                        .withEndAction(() -> commitIncoming(drawable, scale)).start();
                break;
            case "fadeblack":
                transitioning = true;
                ambient.animate().alpha(0f).setDuration(600).setInterpolator(new AccelerateInterpolator())
                        .withLayer().withEndAction(() -> {
                            ambient.setScaleType(scale);
                            ambient.setImageDrawable(drawable);
                            assignLayer(false);
                            frameLayer(ambient, aImgW, aImgH, aFx, aFy, aPanX, aPanY);
                            ambient.animate().alpha(1f).setDuration(600)
                                    .setInterpolator(new DecelerateInterpolator()).withLayer()
                                    .withEndAction(() -> transitioning = false).start();
                        }).start();
                break;
            case "slide":
                int width = ambient.getWidth() > 0 ? ambient.getWidth()
                        : ambient.getResources().getDisplayMetrics().widthPixels;
                incoming.setAlpha(1f);
                incoming.setTranslationX(width);
                incoming.setVisibility(View.VISIBLE);
                ensureKbPhase();
                transitioning = true;
                ambient.animate().translationX(-width).setDuration(700)
                        .setInterpolator(new DecelerateInterpolator()).withLayer().start();
                incoming.animate().translationX(0f).setDuration(700)
                        .setInterpolator(new DecelerateInterpolator()).withLayer()
                        .withEndAction(() -> {
                            ambient.setTranslationX(0f);
                            commitIncoming(drawable, scale);
                        }).start();
                break;
            default:
                assignLayer(false);
                frameLayer(ambient, aImgW, aImgH, aFx, aFy, aPanX, aPanY);
        }
    }

    /** The incoming layer's picture (and its framing) becomes the base layer; the shared breath keeps running. */
    private void commitIncoming(Drawable drawable, ImageView.ScaleType scale) {
        ambient.animate().cancel();
        ambient.setAlpha(1f);
        ambient.setTranslationX(0f);
        ambient.setScaleType(scale);
        ambient.setImageDrawable(drawable);
        aImgW = iImgW;
        aImgH = iImgH;
        aFx = iFx;
        aFy = iFy;
        aPanX = iPanX;
        aPanY = iPanY;
        incoming.setVisibility(View.GONE);
        incoming.setImageDrawable(null);
        incoming.setTranslationX(0f);
        transitioning = false;
        frameLayer(ambient, aImgW, aImgH, aFx, aFy, aPanX, aPanY);
    }

    /** Copy the freshly-decoded photo's framing onto the base (a*) or incoming (i*) layer. */
    private void assignLayer(boolean toIncoming) {
        if (toIncoming) {
            iImgW = currentImgW;
            iImgH = currentImgH;
            iFx = currentFaceX;
            iFy = currentFaceY;
            iPanX = currentPanX;
            iPanY = currentPanY;
        } else {
            aImgW = currentImgW;
            aImgH = currentImgH;
            aFx = currentFaceX;
            aFy = currentFaceY;
            aPanX = currentPanX;
            aPanY = currentPanY;
        }
    }

    /** Set a layer's matrix now: a static cover frame for "fill", or the current breath frame for Ken Burns. */
    private void frameLayer(ImageView v, int iw, int ih, float fx, float fy, float panX, float panY) {
        if ("fit".equals(displayMode)) return;   // FIT_CENTER handles it; no matrix
        if ("kenburns".equals(displayMode)) {
            applyFrame(v, phaseNow(), iw, ih, fx, fy, panX, panY);
            ensureKbPhase();   // the breath re-applies every frame, so it self-corrects once laid out
            return;
        }
        // Static fill: no animator to re-apply, so if the view has no size yet, set the cover matrix once it does
        // — otherwise it stays at the identity matrix (image at native size in the top-left corner).
        if (!applyFrame(v, 0f, iw, ih, fx, fy, panX, panY)) {
            v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View view, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    view.removeOnLayoutChangeListener(this);
                    applyFrame((ImageView) view, 0f, iw, ih, fx, fy, panX, panY);
                }
            });
        }
    }

    private float phaseNow() {
        return kbPhase != null ? (float) kbPhase.getAnimatedValue() : 0f;
    }

    /** The one shared breath: drives the zoom for both layers so a crossfade never shows a scale mismatch. */
    private void ensureKbPhase() {
        if (!"kenburns".equals(displayMode)) return;
        if (kbPhase != null) return;
        kbPhase = ValueAnimator.ofFloat(0f, 1f);
        kbPhase.setDuration(BREATH_MS);
        kbPhase.setRepeatCount(ValueAnimator.INFINITE);
        kbPhase.setRepeatMode(ValueAnimator.REVERSE);
        kbPhase.setInterpolator(new AccelerateDecelerateInterpolator());
        kbPhase.addUpdateListener(an -> {
            float p = (float) an.getAnimatedValue();
            applyFrame(ambient, p, aImgW, aImgH, aFx, aFy, aPanX, aPanY);
            if (incoming.getVisibility() == View.VISIBLE)
                applyFrame(incoming, p, iImgW, iImgH, iFx, iFy, iPanX, iPanY);
        });
        kbPhase.start();
    }

    private void stopKbPhase() {
        if (kbPhase != null) {
            kbPhase.cancel();
            kbPhase = null;
        }
    }

    /**
     * Covers the view (no bars), frames it around the photo's faces, and zooms by the shared breath p (0 = cover,
     * 1 = zoomed in), with a gentle per-photo pan. Because every layer reads the same p, two photos always share
     * the same zoom during a crossfade — the dissolve is seamless.
     */
    private boolean applyFrame(ImageView v, float p, int iw, int ih, float fx, float fy, float panX, float panY) {
        float vw = v.getWidth(), vh = v.getHeight();
        if (vw <= 0 || vh <= 0 || iw <= 0 || ih <= 0) return false;
        float cover = Math.max(vw / iw, vh / ih);
        float scale = cover * (1f + p * kbDepth * 0.5f);
        float sw = iw * scale, sh = ih * scale;
        float panMag = Math.min(vw, vh) * 0.06f * kbMotionScale;
        float tx = vw * 0.5f - fx * sw + panX * panMag * p;
        float ty = vh * 0.44f - fy * sh + panY * panMag * p;
        tx = Math.min(0f, Math.max(vw - sw, tx));   // clamp so the frame stays covered (no bars)
        ty = Math.min(0f, Math.max(vh - sh, ty));
        frameMatrix.setScale(scale, scale);
        frameMatrix.postTranslate(tx, ty);
        v.setImageMatrix(frameMatrix);   // setImageMatrix copies, so one reused Matrix is safe
        return true;
    }

    /** Ken Burns zoom depth: how far past cover it zooms in. */
    private static float kbDepthValue(String depth) {
        if ("subtle".equals(depth)) return 0.22f;
        if ("strong".equals(depth)) return 0.60f;
        return 0.40f;
    }

    /** Motion speed: how far Ken Burns pans, as a multiplier on the drift distance. */
    private static float motionScaleValue(String speed) {
        if ("slow".equals(speed)) return 0.6f;
        if ("fast".equals(speed)) return 1.5f;
        return 1.0f;
    }

    /** The remote's left/right while remote_skip is on: step to the previous or next photo at once. */
    void skip(boolean forward) {
        if (rotation == null || rotation.size() < 2 || transitioning) return;
        File next;
        if (forward) {
            if (wallpaperFile != null) history.push(wallpaperFile);
            while (history.size() > 20) history.removeLast();
            next = WallpaperRotation.pick(playable(), wallpaperFile.getName(), order, random);
        } else {
            next = history.isEmpty() ? null : history.pop();
            if (next == null)
                next = WallpaperRotation.pick(playable(), wallpaperFile.getName(), order, random);
        }
        if (next == null || next.equals(wallpaperFile)) return;
        prefetched = null;   // the cached next was for forward auto-advance; a manual skip may differ
        wallpaperFile = next;
        wallpaperShown = true;   // a skip always transitions from the current picture
        loadOrPrefetch(next, transition, false);
        if (rotationMs > 0 && rotation.size() >= 2) {   // restart the interval from this skip
            handler.removeCallbacks(photoTick);
            handler.postDelayed(photoTick, rotationMs);
        }
    }

    boolean skipEnabled() {
        return remoteSkip && rotation != null && rotation.size() > 1;
    }

    private void advancePhoto() {
        if (rotation == null || rotationMs <= 0 || rotation.size() < 2 || transitioning) return;
        Ready r = prefetched;
        prefetched = null;
        if (r != null && r.file != null && !r.file.equals(wallpaperFile)) {
            history.push(wallpaperFile);   // the next photo is already decoded: just show it, no heavy work now
            while (history.size() > 20) history.removeLast();
            wallpaperFile = r.file;
            showReady(r, transition);
            return;
        }
        // r was a stale/duplicate prefetch; drop it (GC reclaims) and decode fresh
        File next = WallpaperRotation.pick(playable(), wallpaperFile.getName(), order, random);
        if (next.equals(wallpaperFile)) return;
        history.push(wallpaperFile);
        while (history.size() > 20) history.removeLast();
        wallpaperFile = next;
        loadOrPrefetch(next, transition, false);
    }

    private List<File> playable() {
        if (moods.isEmpty()) return rotation;
        LocalDateTime now = LocalDateTime.now();
        int[] sun = WallpaperMood.sun(now.toLocalDate(), latitude, longitude, ZoneId.systemDefault());
        return WallpaperMood.select(rotation, moods,
                WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]));
    }

    /** A bottom corner (left or right, per clockRight), clear of the screen edges, scaled by clock_size. */
    private void placeClock() {
        View parent = (View) content.getParent();
        float margin = 56f * content.getResources().getDisplayMetrics().density;
        float maxX = Math.max(0, parent.getWidth() - content.getWidth());
        float x = clockRight ? Math.max(0, maxX - margin) : Math.min(margin, maxX);
        float y = Math.max(0, parent.getHeight() - content.getHeight() - margin);
        content.setPivotX(clockRight ? content.getWidth() : 0f);
        content.setPivotY(content.getHeight());
        content.setScaleX(clockScale);
        content.setScaleY(clockScale);
        content.setX(x);
        content.setY(y);
        if (parent.getWidth() > 0 && parent.getHeight() > 0) {
            glow.setGradientCenter((x + content.getWidth() / 2f) / parent.getWidth(),
                    (y + content.getHeight() / 2f) / parent.getHeight());
        }
    }

    /** Fade the clock out on one side, reposition while invisible, fade it in on the other corner. */
    private void moveClockToNextCorner() {
        content.animate().alpha(0f).setDuration(900)
                .setInterpolator(new AccelerateInterpolator())
                .withLayer().withEndAction(() -> {
                    clockRight = !clockRight;
                    placeClock();
                    content.animate().alpha(1f).setDuration(1100)
                            .setInterpolator(new DecelerateInterpolator())
                            .withLayer().start();
                }).start();
    }

    /** A small, dim hint shown for ~5 s when the screensaver starts, only when arrows skip photos. */
    private void showHint() {
        if (!remoteSkip || rotation == null || rotation.size() < 2) return;
        ViewGroup parent = (ViewGroup) content.getParent();
        if (hint == null) {
            float dp = parent.getResources().getDisplayMetrics().density;
            hint = new TextView(parent.getContext());
            hint.setText(parent.getContext().getString(R.string.screensaver_remote_hint));
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            hint.setTextColor(0xB3FFFFFF);
            hint.setShadowLayer(6 * dp, 0, dp, 0xCC000000);
            hint.setTypeface(Typeface.DEFAULT);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.topMargin = Math.round(64 * dp);
            parent.addView(hint, lp);
            hint.setZ(30f);
        }
        hint.animate().cancel();
        hint.setAlpha(0f);
        hint.animate().alpha(1f).setDuration(600).start();
        handler.removeCallbacks(hideHint);
        handler.postDelayed(hideHint, 5000);
    }

    /** WallpaperPlayer's decode: sampled and scaled down to cover the screen, never bigger than 4K. */
    private static Bitmap decode(File file, int screenW, int screenH, boolean trueColor) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int degrees = WallpaperOrientation.degrees(file);
            boolean sideways = WallpaperOrientation.sideways(degrees);
            int width = sideways ? options.outHeight : options.outWidth;
            int height = sideways ? options.outWidth : options.outHeight;
            if (width <= 0 || height <= 0) return null;
            int sample = WallpaperSize.sampleSize(width, height, screenW, screenH);
            if (!WallpaperSize.accepted(width / sample, height / sample)) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(width / sample, height / sample, screenW, screenH);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = trueColor ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            options.inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB);
            return WallpaperOrientation.apply(BitmapFactory.decodeFile(file.getPath(), options), degrees);
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }

    private void shiftGlow() {
        if (wallpaperShown || glowOff) return;
        int from = glowColor;
        colorIndex = (colorIndex + 1) % PALETTE.length;
        int to = PALETTE[colorIndex];
        ArgbEvaluator mix = new ArgbEvaluator();
        for (int i = 1; i <= GLOW_STEPS; i++) {
            float f = (float) i / GLOW_STEPS;
            handler.postDelayed(() -> setGlow((int) mix.evaluate(f, from, to)), i * GLOW_STEP_MS);
        }
    }

    private void setGlow(int color) {
        glowColor = color;
        int c = color & 0x00FFFFFF;
        glow.setColors(new int[]{0x40000000 | c, 0x14000000 | c, 0x00000000 | c});
    }
}

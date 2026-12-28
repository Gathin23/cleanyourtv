package com.gathin.photodream;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-screen mode: loops through the pictures sync.sh put in the app's pictures/ folder, in filename order,
 * each zooming and drifting (Ken Burns) or displayed statically, based on animation setting, and crossfading
 * into the next after the configured interval. Two screen-sized pictures at most, held as GPU bitmaps.
 * MP4 clips play once, muted and cropped to fill the screen, on the hardware decoder (one player at a time),
 * then the loop moves on.
 *
 * With the web photos option on, the pictures WebPhotos downloads join the synced ones, each with its credit
 * in the top right corner.
 */
final class Slides {

    static final long FADE_MS = 1500L;
    /** How far a picture zooms in over its time on screen; it drifts at most half the extra width. */
    static final float ZOOM = 1.12f;
    /**
     * The most the sharp path decodes before fitting a picture to the panel: about 160 MB for a moment,
     * which lets a 45-megapixel camera original through whole. A larger one is halved first.
     */
    private static final long SHARP_MAX_PIXELS = 40_000_000L;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    /** The month and year of the picture on screen, or null when the option is off. */
    private final TextView caption;
    private final View empty;
    /** The credit of the web picture on screen; hidden unless the web photos option is on. */
    private final TextView credit;
    private ExecutorService decoder;
    /** The app's folder, which holds pictures/ and, with the web photos option, web/. */
    private final File dir;
    private final boolean webOn;
    /** The smallest picture the web photos option keeps: the panel's size. */
    private final int webMinW;
    private final int webMinH;
    private WebPhotos web;
    private ExecutorService network;
    private ImageView front;
    private ImageView back;
    private final TextureView video;
    private MediaPlayer player;
    private Surface surface;
    /** A clip waiting for the TextureView's surface. */
    private File pendingClip;
    /** Bumped for every clip so callbacks of a released player are ignored. */
    private int clipGeneration;
    /** Replaced as a whole when a web picture lands, so the decoder thread always reads a finished list. */
    private volatile List<File> images;
    private final SharedPreferences preferences;
    private final long interval;
    private final boolean animationEnabled;
    private final int width;
    private final int height;
    /** The sharp option: the pictures at the panel's size, or null: then they are in the two views. */
    private final SharpStage sharp;
    private boolean running;
    /** The shuffle option: a new random order for every round instead of filename order. */
    private final boolean shuffle;
    /** Decoder thread only: what is left of the shuffled round. */
    private final List<File> round = new ArrayList<>();
    /** Called as each picture or clip starts to fade in (Scene shows the time then); null for none. */
    private Runnable onShown;

    private final Runnable advance = this::showNext;

    Slides(Context context, FrameLayout stage, TextView caption, TextView credit, View empty) {
        this.context = context;
        this.caption = caption;
        this.credit = credit;
        this.empty = empty;
        video = new TextureView(context);
        video.setAlpha(0f);
        video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int w, int h) {
                surface = new Surface(texture);
                File clip = pendingClip;
                pendingClip = null;
                if (clip != null && running) playVideo(clip);
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int w, int h) {}
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
                stopVideo();
                if (surface != null) surface.release();
                surface = null;
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) {}
        });
        stage.addView(video, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        back = image(stage);
        front = image(stage);
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        Options options = Options.load(context);
        int[] panel = SharpStage.panel(context);
        boolean larger = panel != null && (panel[0] > metrics.widthPixels || panel[1] > metrics.heightPixels);
        if (options.sharp && larger) {
            sharp = new SharpStage(context, panel[0], panel[1]);
            // Behind the window, under the clip's view and the two picture views, which stay empty then.
            stage.addView(sharp.view, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            sharp = null;
        }
        width = sharp != null ? sharp.width : metrics.widthPixels;
        height = sharp != null ? sharp.height : metrics.heightPixels;
        preferences = context.getSharedPreferences("photo_dream", Context.MODE_PRIVATE);
        File dir = context.getExternalFilesDir(null);
        interval = (long) options.secondsPerPicture * 1000L;
        animationEnabled = options.animation;
        shuffle = options.shuffle;
        images = dir == null ? new ArrayList<>() : Media.list(new File(dir, Media.PICTURES));
        if (caption != null) caption.setAlpha(0f);
        this.dir = dir;
        webOn = options.web && dir != null;
        int[] screen = WebPhotos.panel(context, metrics);
        webMinW = screen[0];
        webMinH = screen[1];
        if (webOn) images = listAll();
        credit.setAlpha(0f);
        if (!webOn) credit.setVisibility(View.GONE);
    }

    private ImageView image(FrameLayout stage) {
        ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setAlpha(0f);
        stage.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return view;
    }

    /** The synced pictures and clips, then what the web photos option has downloaded. */
    private List<File> listAll() {
        List<File> all = new ArrayList<>();
        if (dir == null) return all;
        all.addAll(Media.list(new File(dir, Media.PICTURES)));
        if (webOn) all.addAll(WebPhotos.list(dir));
        return all;
    }

    /** Main thread: a web picture has landed and joins the pictures still to come. */
    private void added(File picture) {
        if (!running) return;
        boolean first = images.isEmpty();
        images = listAll();
        empty.setVisibility(View.GONE);
        if (first) showNext();
    }

    /** Fades the credit out and, for a web picture, back in with that picture's credit. */
    private void showCredit(String by) {
        if (!webOn) return;
        credit.animate().cancel();
        if (by.isEmpty()) {
            credit.animate().alpha(0f).setDuration(FADE_MS / 2).start();
            return;
        }
        credit.animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction(() -> {
            credit.setText(by);
            credit.animate().alpha(1f).setDuration(FADE_MS / 2).start();
        }).start();
    }

    void start() {
        running = true;
        empty.setVisibility(images.isEmpty() ? View.VISIBLE : View.GONE);
        if (webOn && images.isEmpty()) {
            // Nothing downloaded yet: say that pictures are on their way instead of asking for a sync.
            ((TextView) empty.findViewById(R.id.emptyTitle)).setText(R.string.web_fetching_title);
            ((TextView) empty.findViewById(R.id.emptyBody)).setText(R.string.web_fetching_body);
            empty.findViewById(R.id.emptyPath).setVisibility(View.GONE);
        }
        if (webOn && network == null) {
            // A new one for every start: once stopped, a WebPhotos stays stopped.
            WebPhotos fetcher = new WebPhotos(context, dir, webMinW, webMinH);
            web = fetcher;
            network = Executors.newSingleThreadExecutor();
            network.execute(() -> fetcher.refresh(picture -> handler.post(() -> added(picture))));
        }
        if (decoder == null) decoder = Executors.newSingleThreadExecutor();
        if (sharp != null) sharp.start();
        showNext();
    }

    void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (decoder != null) decoder.shutdownNow();
        decoder = null;
        if (web != null) web.stop();
        web = null;
        if (network != null) network.shutdownNow();
        network = null;
        if (front != null) { cancel(front); release(front); }
        if (back != null) { cancel(back); release(back); }
        pendingClip = null;
        stopVideo();
        if (sharp != null) sharp.stop();
    }

    /** Decoder thread: the picture after the last one by name, or the next of a shuffled round. */
    private File nextFile() {
        String last = preferences.getString("image", "");
        File file;
        if (shuffle) {
            if (round.isEmpty()) round.addAll(Media.shuffled(images, last, random));
            file = round.remove(0);
        } else {
            file = Media.next(images, last);
        }
        preferences.edit().putString("image", file.getName()).apply();
        return file;
    }

    /** Decodes the next picture off the main thread, then fades it in over the current one. */
    private void showNext() {
        if (!running || images.isEmpty() || decoder == null) return;
        decoder.execute(() -> {
            Bitmap bitmap = null;
            File clip = null;
            String date = "";
            String by = "";
            // Skip unreadable pictures, but stop after one round so a folder of broken files doesn't spin.
            for (int tries = 0; tries < images.size() && bitmap == null && clip == null; tries++) {
                File file = nextFile();
                if (Media.video(file.getName())) {
                    clip = file;
                } else {
                    bitmap = sharp != null ? decodeSharp(file) : decode(file);
                    if (bitmap != null && caption != null) date = Photos.dateOf(file);
                    if (bitmap != null && webOn) by = WebPhotos.credit(file);
                }
            }
            Bitmap shown = bitmap;
            File playing = clip;
            String shownDate = date;
            String shownBy = by;
            handler.post(() -> {
                if (!running) {
                    if (shown != null) shown.recycle();
                    return;
                }
                if (playing != null) {
                    showCaption("");
                    showCredit("");
                    playVideo(playing);   // moves on when the clip ends
                    return;
                }
                if (shown != null) {
                    if (sharp != null) showSharp(shown);
                    else crossfade(shown);
                    showCaption(shownDate);
                    showCredit(shownBy);
                }
                // A single picture still drifts on: it fades into itself with a new zoom.
                handler.postDelayed(advance, interval);
            });
        });
    }

    private void showCaption(String date) {
        if (caption == null) return;
        caption.animate().cancel();
        if (date.isEmpty()) {
            caption.animate().alpha(0f).setDuration(FADE_MS / 2).start();
            return;
        }
        caption.animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction(() -> {
            caption.setText(date);
            caption.animate().alpha(1f).setDuration(FADE_MS / 2).start();
        }).start();
    }

    /** The sharp path's crossfade: the stage fades the picture in, and a clip showing above it fades out. */
    private void showSharp(Bitmap bitmap) {
        sharp.show(bitmap, interval + 2 * FADE_MS, !animationEnabled);
        if (onShown != null) onShown.run();
        if (player != null) {
            video.animate().alpha(0f).setDuration(FADE_MS).withEndAction(this::stopVideo).start();
        }
    }

    void onShown(Runnable listener) {
        onShown = listener;
    }

    private void crossfade(Bitmap bitmap) {
        ImageView incoming = back;
        ImageView outgoing = front;
        back = outgoing;
        front = incoming;
        cancel(incoming);
        release(incoming);
        incoming.setImageBitmap(bitmap);
        incoming.setTag(bitmap);
        incoming.bringToFront();
        incoming.setAlpha(0f);
        ObjectAnimator fade = ObjectAnimator.ofFloat(incoming, View.ALPHA, 0f, 1f).setDuration(FADE_MS);
        
        if (animationEnabled) {
            // Ken Burns effect: zoom and drift
            boolean zoomIn = random.nextBoolean();
            float from = zoomIn ? 1f : ZOOM;
            float to = zoomIn ? ZOOM : 1f;
            float dx = (random.nextFloat() - 0.5f) * width * (ZOOM - 1f);
            float dy = (random.nextFloat() - 0.5f) * height * (ZOOM - 1f);
            ObjectAnimator drift = ObjectAnimator.ofPropertyValuesHolder(incoming,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, from, to),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, from, to),
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_X, zoomIn ? 0f : dx, zoomIn ? dx : 0f),
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, zoomIn ? 0f : dy, zoomIn ? dy : 0f))
                    .setDuration(interval + 2 * FADE_MS);
            drift.setInterpolator(new LinearInterpolator());
            AnimatorSet set = new AnimatorSet();
            set.playTogether(fade, drift);
            incoming.setTag(R.id.animation, set);
            set.start();
        } else {
            incoming.setTag(R.id.animation, fade);
            fade.start();
        }
        if (onShown != null) onShown.run();
        
        boolean afterClip = player != null;
        handler.postDelayed(() -> {
            cancel(outgoing);
            outgoing.setAlpha(0f);
            release(outgoing);
            if (afterClip) stopVideo();
        }, FADE_MS + 100);
    }

    /** Fades the clip in over whatever shows now and plays it to the end (or loops a lone clip). */
    private void playVideo(File clip) {
        if (surface == null) {
            pendingClip = clip;
            return;
        }
        boolean clipShowing = player != null;
        stopVideo();
        int generation = ++clipGeneration;
        MediaPlayer mp = new MediaPlayer();
        player = mp;
        try {
            mp.setDataSource(clip.getPath());
            mp.setSurface(surface);
            mp.setVolume(0f, 0f);
            mp.setLooping(images.size() == 1);
            mp.setOnVideoSizeChangedListener((p, w, h) -> cover(w, h));
            mp.setOnPreparedListener(p -> {
                if (generation != clipGeneration || !running) return;
                p.start();
                video.bringToFront();
                if (onShown != null) onShown.run();
                if (clipShowing) video.setAlpha(1f);
                else video.animate().alpha(1f).setDuration(FADE_MS).start();
                handler.postDelayed(() -> {
                    if (generation != clipGeneration) return;
                    for (ImageView view : new ImageView[] {front, back}) {
                        cancel(view);
                        view.setAlpha(0f);
                        release(view);
                    }
                    if (sharp != null) sharp.clear();
                }, FADE_MS + 100);
            });
            mp.setOnCompletionListener(p -> {
                if (generation == clipGeneration && running) showNext();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                if (generation == clipGeneration && running) {
                    stopVideo();
                    handler.postDelayed(advance, 1000);
                }
                return true;
            });
            mp.prepareAsync();
        } catch (Exception failure) {
            stopVideo();
            handler.postDelayed(advance, 1000);
        }
    }

    /** Scales the clip to fill the screen, cropping the overflow evenly (like CENTER_CROP). */
    private void cover(int videoWidth, int videoHeight) {
        int w = video.getWidth(), h = video.getHeight();
        if (videoWidth <= 0 || videoHeight <= 0 || w <= 0 || h <= 0) return;
        float scale = Math.max((float) w / videoWidth, (float) h / videoHeight);
        Matrix matrix = new Matrix();
        matrix.setScale(videoWidth * scale / w, videoHeight * scale / h, w / 2f, h / 2f);
        video.setTransform(matrix);
    }

    private void stopVideo() {
        clipGeneration++;
        video.animate().cancel();
        video.setAlpha(0f);
        if (player != null) {
            try { player.stop(); } catch (IllegalStateException ignored) { }
            player.release();
            player = null;
        }
    }

    private static void cancel(ImageView view) {
        Object set = view.getTag(R.id.animation);
        if (set instanceof AnimatorSet) ((AnimatorSet) set).cancel();
        view.setTag(R.id.animation, null);
    }

    /** Frees the view's picture now instead of waiting for the garbage collector. */
    private static void release(ImageView view) {
        Object old = view.getTag();
        view.setImageDrawable(null);
        view.setTag(null);
        if (old instanceof Bitmap) ((Bitmap) old).recycle();
    }

    private Bitmap decode(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int w = options.outWidth, h = options.outHeight;
            if (w <= 0 || h <= 0) return null;
            int sample = Media.sampleSize(w, h, width, height);
            if (!Media.accepted(w / sample, h / sample)) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = Media.coverScale(w / sample, h / sample, width, height);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), options);
            if (decoded == null) return null;
            Bitmap gpu = decoded.copy(Bitmap.Config.HARDWARE, false);
            if (gpu == null) return decoded;
            decoded.recycle();
            return gpu;
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }

    /**
     * The sharp path's decode: only the part of the picture the screen shows, in full colour, at the
     * panel's size. A picture smaller than the panel is decoded whole and enlarged by the stage.
     */
    @SuppressWarnings("deprecation")   // newInstance(String, boolean): its replacement arrived in Android 12
    private Bitmap decodeSharp(File file) {
        BitmapRegionDecoder region = null;
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int w = options.outWidth, h = options.outHeight;
            if (w <= 0 || h <= 0) return null;
            int[] part = Media.cover(w, h, width, height);
            options.inJustDecodeBounds = false;
            options.inSampleSize = Media.regionSample(part[2] - part[0], part[3] - part[1], width, height,
                    SHARP_MAX_PIXELS);
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            region = BitmapRegionDecoder.newInstance(file.getPath(), false);
            Bitmap decoded = region.decodeRegion(new Rect(part[0], part[1], part[2], part[3]), options);
            if (decoded == null) return null;
            if (decoded.getWidth() > width || decoded.getHeight() > height) {
                // More than the panel shows: fitted to it, which is also what the two pictures held cost.
                Bitmap fitted = Bitmap.createScaledBitmap(decoded, width, height, true);
                if (fitted != decoded) decoded.recycle();
                decoded = fitted;
            }
            Bitmap gpu = decoded.copy(Bitmap.Config.HARDWARE, false);
            if (gpu == null) return decoded;
            decoded.recycle();
            return gpu;
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        } finally {
            if (region != null) region.recycle();
        }
    }
}

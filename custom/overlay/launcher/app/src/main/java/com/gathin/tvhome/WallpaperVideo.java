package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Plays a theme's wallpaper.mp4 behind Home while Home is visible (config wallpaper_video, off unless a
 * theme turns it on). The player is muted and loops; the picture {@link WallpaperPlayer} shows stays on
 * screen as Home's first frame and the fallback: the video takes the picture's place only once its own
 * first frame is on screen, and any failure — no decoder for the file, a codec error — hides the video
 * and leaves the picture exactly as it was. The file is read from the theme folder; nothing here needs
 * a permission or the network.
 * <p>
 * When {@code wallpaper_videos} lists multiple files in the theme's {@code config.json}, the file
 * changes every {@code wallpaper_video_rotation_minutes} (default 10), on the wall clock, so the turn
 * survives leaving Home and a process restart.
 */
final class WallpaperVideo {
    /** Low-end decoders free their buffers a moment after release; starting the next clip at once can find none. */
    private static final long DECODER_SETTLE_MS = 800;
    /** No first frame by then counts as a failure (the decoder can stall without an error). */
    private static final long FIRST_FRAME_TIMEOUT_MS = 8000;

    private final FrameLayout root;
    private final WallpaperPlayer picture;
    private final List<File> files;
    private final long rotationMs;
    private final TextureView video;
    /** wallpaper_dim over the moving picture too: one black view, the same strength as the picture's. */
    private final View dim;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable rotateTask = this::rotateToNext;
    private final Runnable loadTask = this::load;
    private final Runnable watchdog = this::onNoFrame;
    private MediaPlayer player;
    private Surface surface;
    private boolean prepared;
    private boolean frameShown;
    private int failures;
    private int index;
    private boolean active;
    private boolean closed;
    private boolean failed;

    WallpaperVideo(Context context, FrameLayout root, Config config, WallpaperPlayer picture) {
        this.root = root;
        this.picture = picture;
        File dir = config.wallpaperVideo != null ? config.wallpaperVideo.getParentFile() : null;
        files = loadPlaylist(dir, config.wallpaperVideo);
        rotationMs = loadRotationMinutes(dir) * 60_000L;
        index = slot();
        video = new TextureView(context);
        video.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(video, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (config.wallpaperDim > 0) {
            dim = new View(context);
            dim.setBackgroundColor(Color.BLACK);
            dim.setAlpha(config.wallpaperDim / 100f);
            root.addView(dim, 1, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            dim = null;
        }
        video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) {
                releaseSurface();
                surface = new Surface(texture);
                if (player != null) {
                    player.setSurface(surface);
                    if (active && prepared) player.start();
                } else {
                    load();
                }
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) {}

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
                if (player != null) player.setSurface(null);
                releaseSurface();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture texture) {
                if (player == null || frameShown) return;
                frameShown = true;
                failures = 0;
                handler.removeCallbacks(watchdog);
                picture.setHidden(true);
            }
        });
    }

    /** True only while a clip is actually drawing; otherwise the picture behind keeps rotating and loading. */
    boolean showing() {
        return player != null && frameShown && !failed;
    }

    /** A small copy of the frame now on screen, for the dock's blur. Null until the first frame. */
    Bitmap frame(int width, int height) {
        if (!showing() || width < 1 || height < 1 || !video.isAvailable()) return null;
        return video.getBitmap(width, height);
    }

    void start() {
        active = true;
        if (failed || closed || files.isEmpty()) return;
        video.setVisibility(View.VISIBLE);
        if (dim != null) dim.setVisibility(View.VISIBLE);
        int due = slot();
        if (player != null && due != index) {
            switchTo(due);
            return;
        }
        index = due;
        if (player == null) {
            if (surface != null) load();
            return;
        }
        if (prepared) player.start();
        scheduleRotation();
    }

    void stop() {
        active = false;
        handler.removeCallbacks(rotateTask);
        handler.removeCallbacks(loadTask);
        handler.removeCallbacks(watchdog);
        if (player != null && prepared) player.pause();
    }

    void releaseForMemoryPressure() {
        release();
    }

    void close() {
        closed = true;
        handler.removeCallbacksAndMessages(null);
        release();
        releaseSurface();
    }

    /** The clip the wall clock says is due. */
    private int slot() {
        return clipSlot(files.size(), rotationMs, System.currentTimeMillis());
    }

    /** Which clip is due at {@code nowMs}. One clip, or a non-positive interval, stays on the first. */
    static int clipSlot(int count, long rotationMs, long nowMs) {
        if (count < 2 || rotationMs <= 0) return 0;
        long now = nowMs < 0 ? 0 : nowMs;
        return (int) ((now / rotationMs) % count);
    }

    private void rotateToNext() {
        if (!active || closed || failed || files.size() < 2) return;
        int due = slot();
        switchTo(due != index ? due : (index + 1) % files.size());
    }

    private void switchTo(int next) {
        index = next;
        releasePlayerOnly();
        showPicture();
        handler.removeCallbacks(loadTask);
        handler.postDelayed(loadTask, DECODER_SETTLE_MS);
    }

    private void scheduleRotation() {
        handler.removeCallbacks(rotateTask);
        if (files.size() > 1 && rotationMs > 0 && active) {
            long wait = rotationMs - (System.currentTimeMillis() % rotationMs);
            handler.postDelayed(rotateTask, Math.max(1000L, wait));
        }
    }

    private void load() {
        handler.removeCallbacks(loadTask);
        if (closed || failed || surface == null || files.isEmpty()) return;
        releasePlayerOnly();
        File file = files.get(index);
        MediaPlayer created = new MediaPlayer();
        player = created;
        try {
            created.setDataSource(file.getPath());
            created.setSurface(surface);
            created.setLooping(true);
            created.setVolume(0f, 0f);
            created.setOnErrorListener((mp, what, extra) -> {
                if (mp == player) onNoFrame();
                return true;
            });
            created.setOnPreparedListener(mp -> {
                if (mp != player) return;
                prepared = true;
                if (active) {
                    mp.start();
                    scheduleRotation();
                }
            });
            created.prepareAsync();
            handler.removeCallbacks(watchdog);
            handler.postDelayed(watchdog, FIRST_FRAME_TIMEOUT_MS);
        } catch (IOException | RuntimeException failure) {
            onNoFrame();
        }
    }

    /** Retry the clip once (the decoder may just have been busy), then move on; after every clip has failed, stay on the picture. */
    private void onNoFrame() {
        handler.removeCallbacks(watchdog);
        if (closed || failed) return;
        failures++;
        releasePlayerOnly();
        showPicture();
        if (failures > files.size() * 2) {
            giveUp();
            return;
        }
        if (failures % 2 == 0 && files.size() > 1) index = (index + 1) % files.size();
        handler.removeCallbacks(loadTask);
        handler.postDelayed(loadTask, DECODER_SETTLE_MS * 2);
    }

    private void showPicture() {
        picture.setHidden(false);
        picture.update();
    }

    private void giveUp() {
        failed = true;
        release();
    }

    private void release() {
        handler.removeCallbacks(loadTask);
        handler.removeCallbacks(watchdog);
        releasePlayerOnly();
        showPicture();
        video.setVisibility(View.GONE);
        if (dim != null) dim.setVisibility(View.GONE);
    }

    private void releasePlayerOnly() {
        if (player != null) {
            MediaPlayer old = player;
            player = null;
            old.setOnErrorListener(null);
            old.setOnPreparedListener(null);
            old.release();
        }
        prepared = false;
        frameShown = false;
    }

    private void releaseSurface() {
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }

    private static List<File> loadPlaylist(File dir, File single) {
        List<File> list = new ArrayList<>();
        if (dir != null) {
            try {
                File json = new File(dir, "config.json");
                if (json.isFile()) {
                    String text = readUtf8(json);
                    JSONArray names = new JSONObject(text).optJSONArray("wallpaper_videos");
                    if (names != null) {
                        for (int i = 0; i < names.length(); i++) {
                            File f = new File(dir, names.getString(i));
                            if (f.isFile() && f.length() > 0) list.add(f);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        if (list.isEmpty() && single != null && single.isFile() && single.length() > 0) {
            list.add(single);
        }
        return list;
    }

    private static int loadRotationMinutes(File dir) {
        if (dir == null) return 10;
        try {
            File json = new File(dir, "config.json");
            if (!json.isFile()) return 10;
            String text = readUtf8(json);
            int minutes = new JSONObject(text).optInt("wallpaper_video_rotation_minutes", 10);
            return minutes < 1 ? 10 : Math.min(minutes, 1440);
        } catch (Exception ignored) {
            return 10;
        }
    }

    private static String readUtf8(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int read = 0;
            while (read < data.length) {
                int n = in.read(data, read, data.length - read);
                if (n < 0) break;
                read += n;
            }
            return new String(data, 0, read, StandardCharsets.UTF_8);
        }
    }
}

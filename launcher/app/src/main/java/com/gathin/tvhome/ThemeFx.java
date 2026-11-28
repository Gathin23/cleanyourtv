package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.File;

/**
 * A theme's fx/ folder: focus.* plays when a D-pad press moves focus, select.* when OK is released, home.* when
 * Home comes back to the front. Each takes a sound (.ogg, .wav, .mp3) and focus/select a sprite (.png).
 */
final class ThemeFx {
    private static final String[] SOUND_TYPES = {".ogg", ".wav", ".mp3"};
    /** Left/Right focus moves land after dispatchKeyEvent returns, in ViewRootImpl's focus search. */
    private static final long FOCUS_AFTER_KEY_MS = 300;

    private final Activity activity;
    private final SoundPool pool;
    private final float volume;
    private final int focusSound;
    private final int selectSound;
    private final int homeSound;
    private final Bitmap focusSprite;
    private final Bitmap selectSprite;
    private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener = this::onFocusMoved;
    private long directionKeyAt;

    private ThemeFx(Activity activity, File dir) {
        this.activity = activity;
        volume = Config.fxVolume(activity) / 100f;
        pool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        focusSound = loadSound(dir, "focus");
        selectSound = loadSound(dir, "select");
        homeSound = loadSound(dir, "home");
        focusSprite = BitmapFactory.decodeFile(new File(dir, "focus.png").getPath());
        selectSprite = BitmapFactory.decodeFile(new File(dir, "select.png").getPath());
        activity.getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener(focusListener);
    }

    static ThemeFx load(Activity activity) {
        File base = Config.dir(activity);
        if (base == null) return null;
        File dir = new File(base, ThemeFiles.FX);
        return dir.isDirectory() ? new ThemeFx(activity, dir) : null;
    }

    private int loadSound(File dir, String name) {
        for (String type : SOUND_TYPES) {
            File f = new File(dir, name + type);
            if (f.isFile()) return pool.load(f.getPath(), 1);
        }
        return 0;
    }

    void onKey(KeyEvent event, View focused) {
        int code = event.getKeyCode();
        if (event.getAction() == KeyEvent.ACTION_DOWN && isDirection(code)) {
            directionKeyAt = SystemClock.uptimeMillis();
        } else if (event.getAction() == KeyEvent.ACTION_UP && isOk(code) && focused != null) {
            fire(selectSound, selectSprite, focused, 1f);
        }
    }

    void onHome() {
        play(homeSound);
    }

    private void onFocusMoved(View oldFocus, View newFocus) {
        if (newFocus == null) return;
        // The system click plays on the view focus leaves, and the grid clicks for Up/Down itself.
        if (focusSound != 0) {
            for (Object v = newFocus; v instanceof View; v = ((View) v).getParent()) {
                ((View) v).setSoundEffectsEnabled(false);
            }
        }
        if (SystemClock.uptimeMillis() - directionKeyAt > FOCUS_AFTER_KEY_MS) return;
        directionKeyAt = 0;
        fire(focusSound, focusSprite, newFocus, 0.55f);
    }

    private void fire(int sound, Bitmap sprite, View target, float spriteScale) {
        play(sound);
        if (sprite != null) flash(sprite, target, spriteScale);
    }

    private void play(int sound) {
        if (sound != 0 && volume > 0) pool.play(sound, volume, volume, 1, 0, 1f);
    }

    private void flash(Bitmap sprite, View target, float scale) {
        ViewGroup root = (ViewGroup) activity.getWindow().getDecorView();
        int size = Math.round(Math.min(target.getWidth(), target.getHeight()) * scale);
        if (size <= 0) return;
        int[] at = new int[2];
        target.getLocationInWindow(at);
        ImageView v = new ImageView(activity);
        v.setImageBitmap(sprite);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(v, new FrameLayout.LayoutParams(size, size));
        v.setX(at[0] + (target.getWidth() - size) / 2f);
        v.setY(at[1] + (target.getHeight() - size) / 2f);
        v.animate().alpha(0f).setStartDelay(90).setDuration(160).withEndAction(() -> root.removeView(v)).start();
    }

    void release() {
        ViewTreeObserver tree = activity.getWindow().getDecorView().getViewTreeObserver();
        if (tree.isAlive()) tree.removeOnGlobalFocusChangeListener(focusListener);
        pool.release();
    }

    private static boolean isDirection(int code) {
        return code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN;
    }

    private static boolean isOk(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }
}

package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

/**
 * stock_home_redirect: Home's own background over the screen while the stock launcher is up and this one is on its
 * way. launcherx cannot be kept from starting (it outranks every installed launcher for HOME, and Android starts it at
 * boot before this app's process exists), but it need not be seen. The cover takes no focus and no touches, so keys
 * go where they would without it, and it always goes by itself after a while, whatever happens to Home.
 */
final class HomeCover {
    private final AccessibilityService service;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::timeout;
    private View view;
    private long limit;
    private boolean sawScreenOff;

    HomeCover(AccessibilityService service) {
        this.service = service;
    }

    /**
     * Covers the screen for at most {@code maxMs} with the screen on; a cover that is already up stays, with the new
     * limit. One shown as the screen goes off is still there when it comes back, and has the whole limit from then.
     */
    void show(int color, long maxMs) {
        limit = maxMs;
        sawScreenOff = false;
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, maxMs);
        if (view != null) return;
        ImageView cover = new ImageView(service);
        cover.setBackgroundColor(color | 0xFF000000);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        Bitmap picture = WallpaperPlayer.shown;
        if (picture != null && !picture.isRecycled()) {
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setImageBitmap(picture);
        }
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE);
        params.setTitle("HomeCover");
        try {
            service.getSystemService(WindowManager.class).addView(cover, params);
            view = cover;
        } catch (RuntimeException refused) {
            // Unbound a moment ago, or a firmware without this window type: the redirect works without it.
            handler.removeCallbacks(timeout);
        }
    }

    private void timeout() {
        PowerManager power = service.getSystemService(PowerManager.class);
        boolean screenOn = power == null || power.isInteractive();
        if (staysUp(screenOn, sawScreenOff)) {
            sawScreenOff = !screenOn;
            handler.postDelayed(timeout, limit);
        } else {
            hide();
        }
    }

    /** At the limit: kept while the screen is off, and once more after it came on, as the time ran out unseen. */
    static boolean staysUp(boolean screenOn, boolean sawScreenOff) {
        return !screenOn || sawScreenOff;
    }

    /** Home has {@code delayMs} to put its frame on screen first. */
    void hideAfter(long delayMs) {
        if (view == null) return;
        limit = delayMs;
        sawScreenOff = false;
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, delayMs);
    }

    void hide() {
        handler.removeCallbacks(timeout);
        if (view == null) return;
        View gone = view;
        view = null;
        try {
            service.getSystemService(WindowManager.class).removeViewImmediate(gone);
        } catch (RuntimeException alreadyGone) {
            // Android took the window with the service
        }
    }
}

package com.gathin.tvhome;

import android.view.Choreographer;
import android.view.View;

/**
 * Draws extra frames after every focus move so a one-frame highlight change is not held back
 * by the compositor on MediaTek m5621 sets where debug.sf.latch_unsignaled=1 (#2879).
 *
 * On affected sets the compositor sometimes latches a CLIENT-composition frame one frame late
 * (logcat: "Invalid device requested composition type change: CLIENT -> DEVICE"), so a highlight
 * that changes in a single frame stays on the previous focus target until the next key. Pumping
 * N extra frames ensures a later frame replaces the held-back one before the user sees the stale
 * state. Off by default (focus_frame_pump in config.xml / a theme's config.json).
 */
final class FramePump {
    static final int FRAMES = 8;   // about 130 ms at 60 Hz; enough to outlast the compositor hold

    static void attach(View view) {
        view.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) ->
                pump(newFocus != null ? newFocus : view, FRAMES));
    }

    static void pump(View view, int frames) {
        Choreographer.getInstance().postFrameCallback(t -> {
            if (!view.isAttachedToWindow()) return;
            view.getRootView().invalidate();
            if (frames > 1) pump(view, frames - 1);
        });
    }
}

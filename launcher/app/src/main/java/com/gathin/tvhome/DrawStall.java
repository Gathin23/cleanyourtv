package com.gathin.tvhome;

/**
 * Notices Home that has stopped drawing although the screen is on, so MainActivity can rebuild its window.
 *
 * <p>Android 14 holds display events back from an app in the cached state. A TCL 98QM851G woken from standby
 * straight into another app (a shortcut button on the remote) brought Home back still believing the screen was
 * off: Android skipped every draw ({@code mLastPerformDrawFailedReason=screen_off}), so the clock stood still and
 * the remote seemed dead, although every key arrived. Only a new window reads the display state again.
 *
 * <p>A traversal (its pre-draw) that no draw follows is a skipped frame. One alone happens when a pre-draw listener
 * puts a frame off; two in a row with the screen on is the stall.
 */
final class DrawStall {
    /** Home is rebuilt at most this often, so a stall that a new window does not cure cannot loop. */
    static final long RETRY_MS = 60_000L;

    private boolean drawPending;
    private boolean previousSkipped;
    /** SystemClock.elapsedRealtime() before which Home is not rebuilt again. */
    private long nextRebuildAt;

    /** Home came to the front: frames from before do not count. */
    void reset() {
        drawPending = false;
        previousSkipped = false;
    }

    /**
     * A traversal begins. True when the one before it never drew: call {@link #shouldRebuild} once this one is
     * done, so frames that draw cost nothing more than this.
     */
    boolean onPreDraw() {
        previousSkipped = drawPending;
        drawPending = true;
        return previousSkipped;
    }

    void onDraw() {
        drawPending = false;
    }

    /** After a traversal: it and the one before skipped their draw with the screen on, and Home may be rebuilt now. */
    boolean shouldRebuild(boolean displayOn, long now) {
        if (!displayOn || !drawPending || !previousSkipped || now < nextRebuildAt) return false;
        nextRebuildAt = now + RETRY_MS;
        return true;
    }
}

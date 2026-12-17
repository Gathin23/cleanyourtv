package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DrawStallTest {
    /** A traversal whose draw never came, as when Home's window still thinks the screen is off. */
    private static boolean skippedFrame(DrawStall stall) {
        return stall.onPreDraw();
    }

    /** A traversal that drew. */
    private static void drawnFrame(DrawStall stall) {
        stall.onPreDraw();
        stall.onDraw();
    }

    @Test
    public void twoSkippedDrawsInARowWithTheScreenOnRebuildHome() {
        DrawStall stall = new DrawStall();
        drawnFrame(stall);   // the forced first frame of a resume still draws
        assertFalse(skippedFrame(stall));
        assertTrue("the second skipped frame asks for a check", skippedFrame(stall));
        assertTrue(stall.shouldRebuild(true, 10_000L));
    }

    @Test
    public void framesThatDrawAreNotAStall() {
        DrawStall stall = new DrawStall();
        drawnFrame(stall);
        drawnFrame(stall);
        assertFalse(stall.onPreDraw());
        stall.onDraw();
        assertFalse(stall.shouldRebuild(true, 10_000L));
    }

    @Test
    public void oneFramePutOffIsNotAStall() {
        DrawStall stall = new DrawStall();
        skippedFrame(stall);   // a pre-draw listener cancelled it; the next one draws
        assertTrue(stall.onPreDraw());
        stall.onDraw();
        assertFalse(stall.shouldRebuild(true, 10_000L));
    }

    @Test
    public void aSingleSkippedFrameIsNotAStall() {
        DrawStall stall = new DrawStall();
        drawnFrame(stall);
        skippedFrame(stall);
        assertFalse(stall.shouldRebuild(true, 10_000L));
    }

    @Test
    public void skippedDrawsWithTheScreenOffAreNotAStall() {
        // Standby, or a TV's screen-off mode with Home in front: Android skips the draws on purpose.
        DrawStall stall = new DrawStall();
        skippedFrame(stall);
        skippedFrame(stall);
        assertFalse(stall.shouldRebuild(false, 10_000L));
    }

    @Test
    public void framesFromBeforeAResumeDoNotCount() {
        DrawStall stall = new DrawStall();
        skippedFrame(stall);
        stall.reset();
        assertFalse(skippedFrame(stall));
        assertFalse(stall.shouldRebuild(true, 10_000L));
    }

    @Test
    public void homeIsRebuiltAtMostOnceAMinute() {
        DrawStall stall = new DrawStall();
        skippedFrame(stall);
        skippedFrame(stall);
        assertTrue(stall.shouldRebuild(true, 10_000L));
        skippedFrame(stall);
        assertFalse("a new window that stalls too must not loop", stall.shouldRebuild(true, 40_000L));
        skippedFrame(stall);
        assertTrue(stall.shouldRebuild(true, 10_000L + DrawStall.RETRY_MS));
    }
}

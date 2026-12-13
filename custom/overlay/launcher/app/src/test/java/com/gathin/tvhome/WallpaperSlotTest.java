package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Live wallpaper turns follow the clock, so leaving Home does not restart the clip. */
public class WallpaperSlotTest {
    private static final long TEN_MINUTES = 10 * 60_000L;

    @Test public void oneClipOrNoIntervalStaysOnTheFirst() {
        assertEquals(0, WallpaperVideo.clipSlot(1, TEN_MINUTES, 50 * TEN_MINUTES));
        assertEquals(0, WallpaperVideo.clipSlot(3, 0, 50 * TEN_MINUTES));
        assertEquals(0, WallpaperVideo.clipSlot(0, TEN_MINUTES, 0));
    }

    @Test public void slotFollowsTheWallClockAndWraps() {
        assertEquals(0, WallpaperVideo.clipSlot(3, TEN_MINUTES, 0));
        assertEquals(1, WallpaperVideo.clipSlot(3, TEN_MINUTES, TEN_MINUTES));
        assertEquals(2, WallpaperVideo.clipSlot(3, TEN_MINUTES, 2 * TEN_MINUTES + 5_000));
        assertEquals(0, WallpaperVideo.clipSlot(3, TEN_MINUTES, 3 * TEN_MINUTES));
    }

    @Test public void aNegativeClockDoesNotGoNegative() {
        assertEquals(0, WallpaperVideo.clipSlot(3, TEN_MINUTES, -1));
    }
}

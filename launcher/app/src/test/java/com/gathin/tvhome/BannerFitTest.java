package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.*;

/** AppAdapter.bannerFit: oversized banners are kept at the largest size they are drawn, never below it. */
public class BannerFitTest {
    private static final float DENSITY = 2f;   // xhdpi, 1080p
    private static final float W = 180 * DENSITY * 1.10f * 1.035f, H = 101 * DENSITY * 1.10f * 1.035f;

    @Test public void standardBannersStayAsTheyAre() {
        assertNull(AppAdapter.bannerFit(320, 180, DENSITY));
        assertNull(AppAdapter.bannerFit(480, 270, DENSITY));
    }

    @Test public void aHugeBannerShrinksButStillCoversTheZoomedTile() {
        for (int[] s : new int[][]{{1280, 720}, {1920, 1080}, {3840, 2160}, {1000, 700}, {2000, 600}}) {
            int[] fit = AppAdapter.bannerFit(s[0], s[1], DENSITY);
            assertNotNull(fit);
            assertTrue(fit[0] < s[0] && fit[1] < s[1]);
            assertTrue(fit[0] >= W && fit[1] >= H);
            assertEquals((float) s[0] / s[1], (float) fit[0] / fit[1], 0.02f);
        }
    }

    @Test public void aBannerWithNoSizeIsLeftAlone() {
        assertNull(AppAdapter.bannerFit(-1, -1, DENSITY));
        assertNull(AppAdapter.bannerFit(0, 180, DENSITY));
    }
}

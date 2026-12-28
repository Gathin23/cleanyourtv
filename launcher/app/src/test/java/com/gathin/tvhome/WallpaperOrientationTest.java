package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WallpaperOrientationTest {
    @Test
    public void degreesFollowTheExifOrientationTag() {
        assertEquals(0, WallpaperOrientation.degrees(1));     // normal
        assertEquals(90, WallpaperOrientation.degrees(6));    // rotate 90 clockwise to stand upright
        assertEquals(180, WallpaperOrientation.degrees(3));
        assertEquals(270, WallpaperOrientation.degrees(8));   // phone photos held the other way
        assertEquals(0, WallpaperOrientation.degrees(0));     // undefined
        assertEquals(0, WallpaperOrientation.degrees(2));     // mirrored: left as it is
    }

    @Test
    public void onlyQuarterTurnsSwapWidthAndHeight() {
        assertTrue(WallpaperOrientation.sideways(90));
        assertTrue(WallpaperOrientation.sideways(270));
        assertFalse(WallpaperOrientation.sideways(0));
        assertFalse(WallpaperOrientation.sideways(180));
    }
}

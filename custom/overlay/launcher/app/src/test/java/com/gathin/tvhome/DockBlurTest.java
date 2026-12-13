package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The dock frost is a short box blur. These checks do not need a device or a bitmap. */
public class DockBlurTest {
    @Test public void flatColourIsUnchanged() {
        int[] pixels = fill(4, 3, 0xFF336699);
        DockDecoration.blurPixels(pixels, 4, 3, 2);
        for (int pixel : pixels) assertEquals(0xFF336699, pixel);
    }

    @Test public void radiusZeroLeavesPixelsAlone() {
        int[] pixels = new int[] {0xFF000000, 0xFFFFFFFF, 0xFF00FF00, 0xFFFF0000};
        int[] copy = pixels.clone();
        DockDecoration.blurPixels(pixels, 2, 2, 0);
        for (int i = 0; i < pixels.length; i++) assertEquals(copy[i], pixels[i]);
    }

    @Test public void aBrightPixelSpreadsToItsNeighbour() {
        int[] pixels = new int[] {0xFFFFFFFF, 0xFF000000, 0xFF000000};
        DockDecoration.blurPixels(pixels, 3, 1, 1);
        int neighbour = (pixels[1] >> 16) & 0xFF;
        assertTrue("neighbour should pick up light, was " + neighbour, neighbour > 0);
        assertTrue(neighbour < 255);
    }

    @Test public void shortOrEmptyInputIsLeftAlone() {
        int[] pixels = new int[] {0xFFABCDEF};
        DockDecoration.blurPixels(pixels, 4, 4, 1);
        DockDecoration.blurPixels(null, 1, 1, 1);
        assertEquals(0xFFABCDEF, pixels[0]);
    }

    private static int[] fill(int w, int h, int colour) {
        int[] pixels = new int[w * h];
        for (int i = 0; i < pixels.length; i++) pixels[i] = colour;
        return pixels;
    }
}

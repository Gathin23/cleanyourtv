package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SmoothLineTest {
    private static final float[] POINTS = {0, 0, 10, 10, 20, 0, 30, 10};

    @Test
    public void everyOriginalPointStaysOnTheLine() {
        float[] out = new float[26];
        assertEquals(13, SmoothLine.subdivide(POINTS, 4, 1f, 4, out));
        for (int i = 0; i < 4; i++) {
            assertEquals(POINTS[i * 2], out[i * 8], 1e-4f);
            assertEquals(POINTS[i * 2 + 1], out[i * 8 + 1], 1e-4f);
        }
    }

    @Test
    public void roundZeroKeepsStraightLines() {
        float[] out = new float[26];
        SmoothLine.subdivide(POINTS, 4, 0f, 4, out);
        for (int i = 0; i <= 4; i++) assertEquals(out[i * 2], out[i * 2 + 1], 1e-4f);
    }

    @Test
    public void roundOneBendsAwayFromTheStraightLine() {
        float[] out = new float[26];
        SmoothLine.subdivide(POINTS, 4, 1f, 4, out);
        assertTrue(Math.abs(out[5 * 2 + 1] - 7.5f) > 0.3f);
    }
}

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

    @Test
    public void aSimplerLineIsTheSameLine() {
        int n = 765;
        float[] full = new float[n * 2];
        float[] line = new float[n * 2];
        for (int i = 0; i < n; i++) {
            double a = i * 0.02;
            line[i * 2] = (float) (Math.cos(a) * (200 + 60 * Math.sin(5 * a)));
            line[i * 2 + 1] = (float) (Math.sin(a * 1.3) * 250);
        }
        System.arraycopy(line, 0, full, 0, n * 2);
        int left = SmoothLine.simplify(line, null, n, 0.2f);
        assertTrue("" + left, left < n * 0.6 && left > 30);
        assertEquals(full[0], line[0], 0f);
        assertEquals(full[n * 2 - 1], line[left * 2 - 1], 0f);
        for (int i = 0; i < n; i++) {
            double best = 1e9;
            for (int k = 0; k + 1 < left; k++) {
                double dx = line[k * 2 + 2] - line[k * 2];
                double dy = line[k * 2 + 3] - line[k * 2 + 1];
                double px = full[i * 2] - line[k * 2];
                double py = full[i * 2 + 1] - line[k * 2 + 1];
                double u = Math.max(0, Math.min(1, (px * dx + py * dy) / (dx * dx + dy * dy)));
                best = Math.min(best, Math.hypot(px - dx * u, py - dy * u));
            }
            assertTrue("" + best, best < 0.25);
        }
    }

    @Test
    public void spikesAndTurnsBackAreKept() {
        float[] zigzag = new float[40];
        for (int i = 0; i < 20; i++) {
            zigzag[i * 2] = i % 2 * 100;
            zigzag[i * 2 + 1] = 0;
        }
        assertEquals(20, SmoothLine.simplify(zigzag, null, 20, 0.5f));
    }
}

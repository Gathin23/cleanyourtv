package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class PipeFieldTest {
    private final float[] bands = new float[AudioCapture.BANDS];

    private int out(PipeField f) {
        int n = 0;
        for (PipeField.Pipe p : f.pipes) if (p.count > 0 && p.visible > 0.5f) n++;
        return n;
    }

    private void run(PipeField f, float seconds, float level, float energy) {
        Arrays.fill(bands, level);
        for (int i = 0; i < seconds * 60; i++) f.update(1 / 60f, bands, energy);
    }

    @Test
    public void busyMusicBringsMorePipes() {
        PipeField f = new PipeField(new Random(4));
        run(f, 10, 0.3f, 0.1f);
        assertEquals(1, out(f));
        run(f, 10, 0.9f, 1f);
        assertEquals(PipeField.PIPES, out(f));
        run(f, 10, 0.3f, 0.1f);
        assertEquals(1, out(f));
    }

    @Test
    public void aPipeGoesAtThePaceOfItsOwnBand() {
        PipeField f = new PipeField(new Random(4));
        run(f, 5, 0.9f, 0.9f);
        Arrays.fill(bands, 0.1f);
        Arrays.fill(bands, 0, AudioCapture.BANDS / PipeField.PIPES, 0.9f);
        for (int i = 0; i < 120; i++) f.update(1 / 60f, bands, 0.9f);
        assertTrue(f.speed(0) > 4 * f.speed(5));
    }

    @Test
    public void itRoamsButNeverRunsAwayOrBreaks() {
        boolean leftThePicture = false;
        for (int seed = 0; seed < 40; seed++) {
            PipeField f = new PipeField(new Random(seed));
            for (int round = 0; round < 60; round++) {
                run(f, 1, 0.9f, 1f);
                for (PipeField.Pipe p : f.pipes) {
                    for (int s = 0; s < p.count; s++) {
                        int o = p.offset(s);
                        float[] v = p.samples;
                        assertTrue(Math.abs(v[o]) < PipeField.FAR_X + 4 && Math.abs(v[o + 1]) < PipeField.FAR_Y + 4
                                && Math.abs(v[o + 2]) < PipeField.FAR_Z + 4);
                        leftThePicture |= Math.abs(v[o + 1]) > 5.5f;
                        float square = v[o + 3] * v[o + 6] + v[o + 4] * v[o + 7] + v[o + 5] * v[o + 8];
                        assertEquals(0f, square, 1e-3f);
                        if (s == 0) continue;
                        int q = p.offset(s - 1);
                        double gap = Math.hypot(Math.hypot(v[o] - v[q], v[o + 1] - v[q + 1]), v[o + 2] - v[q + 2]);
                        assertTrue("gap " + gap, gap < PipeField.SPACING * 1.05 && gap > PipeField.SPACING * 0.8);
                    }
                }
            }
        }
        assertTrue(leftThePicture);
    }
}

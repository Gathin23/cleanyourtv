package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class FractalFieldTest {
    @Test
    public void shapeAndViewNeverJump() {
        for (int seed = 0; seed < 20; seed++) {
            FractalField f = new FractalField(new Random(seed));
            float[] bands = new float[AudioCapture.BANDS];
            Arrays.fill(bands, 0.7f);
            f.update(1 / 60f, bands, 0.5f, 0.5f, false, 0f);
            for (int i = 0; i < 60 * 120; i++) {
                float cx = f.cx;
                float cy = f.cy;
                float scale = f.scale;
                float[] was = f.now.clone();
                boolean beat = i % 24 == 0;
                f.update(1 / 60f, bands, 0.9f, beat ? 1f : 0.3f, beat, 1f);
                assertFalse(Float.isNaN(f.cx + f.cy + f.scale + f.hue + f.flow));
                assertTrue("c " + Math.hypot(f.cx - cx, f.cy - cy), Math.hypot(f.cx - cx, f.cy - cy) < 0.03);
                assertTrue(f.scale > 0 && Math.abs(Math.log(f.scale / scale)) < 0.06);
                for (int k = 0; k < FractalField.PARAMS; k++) {
                    // The number of sectors may change only while they do not show.
                    if (k == 4) assertTrue(f.now[4] == was[4] || was[3] < 0.001f);
                    else assertTrue(Math.abs(f.now[k] - was[k]) < 0.05f);
                }
            }
        }
    }

    @Test
    public void louderMusicMovesItMore() {
        float[] moved = new float[2];
        for (int loud = 0; loud < 2; loud++) {
            FractalField f = new FractalField(new Random(3));
            float[] bands = new float[AudioCapture.BANDS];
            for (int i = 0; i < 600; i++) {
                float cx = f.cx;
                float cy = f.cy;
                f.update(1 / 60f, bands, loud, 0f, loud == 1 && i % 30 == 0, 1f);
                if (i > 0) moved[loud] += (float) Math.hypot(f.cx - cx, f.cy - cy);
            }
        }
        assertTrue(moved[1] > 2 * moved[0]);
    }
}

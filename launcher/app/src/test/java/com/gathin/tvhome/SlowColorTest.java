package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SlowColorTest {
    @Test
    public void startsAtTheFirstColour() {
        for (float[] c : new float[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {1, 0.5f, 0.2f}, {0.2f, 0.9f, 0.7f}, {0.5f, 0.5f, 0.5f}, {0, 0, 0}}) {
            SlowColor s = new SlowColor();
            s.aim(c);
            assertArrayEquals(c, s.rgb, 1e-3f);
        }
    }

    @Test
    public void getsThereWithoutEverGoingGreyOrJumping() {
        SlowColor s = new SlowColor();
        s.aim(new float[] {1, 0.1f, 0});
        s.aim(new float[] {0, 1, 0.9f});
        float[] last = s.rgb.clone();
        for (int f = 0; f < 60 * 60; f++) {
            s.update(0.01f, 0.0005f);
            float max = Math.max(s.rgb[0], Math.max(s.rgb[1], s.rgb[2]));
            float min = Math.min(s.rgb[0], Math.min(s.rgb[1], s.rgb[2]));
            assertTrue(max - min > 0.8f);
            for (int k = 0; k < 3; k++) assertTrue(Math.abs(s.rgb[k] - last[k]) < 0.01f);
            System.arraycopy(s.rgb, 0, last, 0, 3);
        }
        assertArrayEquals(new float[] {0, 1, 0.9f}, s.rgb, 0.01f);
    }
}

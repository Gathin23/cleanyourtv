package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ColorNegativeTest {
    @Test
    public void comesAndGoesWithoutJumping() {
        ColorNegative n = new ColorNegative(true, new Random(3));
        float last = n.amount();
        boolean full = false;
        boolean gone = false;
        for (int f = 0; f < 60 * 120; f++) {
            n.update(1 / 60f);
            assertTrue(Math.abs(n.amount() - last) < 0.005f);
            last = n.amount();
            full |= last == 1f;
            gone |= full && last == 0f;
        }
        assertTrue(full && gone);
    }

    @Test
    public void offStaysOff() {
        ColorNegative n = new ColorNegative(false, new Random(3));
        for (int f = 0; f < 60 * 120; f++) n.update(1 / 60f);
        assertEquals(0f, n.amount(), 0f);
    }

    @Test
    public void theOppositeIsAsBrightAndBlackStaysBlack() {
        ColorNegative n = new ColorNegative(true, new Random(3));
        while (n.amount() < 1f) n.update(1 / 60f);
        float[] c = {1f, 0.25f, 0f, 0f, 0f, 0f};
        n.apply(c, 0);
        n.apply(c, 3);
        assertEquals(0f, c[0], 1e-4f);
        assertEquals(0.75f, c[1], 1e-4f);
        assertEquals(1f, c[2], 1e-4f);
        assertEquals(0f, c[3] + c[4] + c[5], 1e-4f);
    }
}

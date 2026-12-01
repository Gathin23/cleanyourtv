package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ResolutionTest {
    private static final float FRAME = 16.67f;

    /** Runs it for so long with a frame that costs so much, and returns how often it changed. */
    private static int run(Resolution r, float fixed, float pixels, float seconds, int changes) {
        int times = 0;
        for (float t = 0; t < seconds; t += 0.75f) {
            float before = r.scale();
            float gpu = fixed + pixels * r.scale() * r.scale();
            if (r.wantsProbe()) r.probed(gpu + 2f, 4f, FRAME);
            r.frames(Math.max(FRAME, gpu), FRAME, 0.75f, changes);
            if (r.scale() != before) times++;
        }
        return times;
    }

    @Test
    public void lightStaysFull() {
        Resolution r = new Resolution();
        r.limit(0.5f);
        assertEquals(0, run(r, 3f, 9f, 600f, 0));
        assertEquals(1f, r.scale(), 0f);
    }

    @Test
    public void heavyGoesDownUntilItFitsAndStaysThere() {
        for (float pixels = 14f; pixels < 40f; pixels += 1f) {
            Resolution r = new Resolution();
            r.limit(0.5f);
            int times = run(r, 4f, pixels, 6f, 0);
            assertTrue(4f + pixels * r.scale() * r.scale() <= FRAME + 1.3f);
            assertTrue("" + times, times <= 3);
            int later = run(r, 4f, pixels, 600f, 0);
            assertTrue(pixels + " " + later, later <= 4);
        }
    }

    @Test
    public void goesBackUpWhenItIsLighter() {
        Resolution r = new Resolution();
        r.limit(0.5f);
        run(r, 4f, 30f, 20f, 0);
        assertTrue(r.scale() < 0.7f);
        run(r, 4f, 6f, 30f, 1);
        assertEquals(1f, r.scale(), 0f);
    }

    @Test
    public void neverBelowTheLimit() {
        Resolution r = new Resolution();
        run(r, 4f, 80f, 60f, 0);
        assertEquals(1f, r.scale(), 0f);
        r.limit(0.7f);
        run(r, 4f, 80f, 60f, 0);
        assertEquals(0.7f, r.scale(), 0f);
        r.limit(0.5f);
        run(r, 4f, 80f, 60f, 0);
        assertEquals(0.5f, r.scale(), 0f);
        r.limit(1f);
        assertEquals(1f, r.scale(), 0f);
    }

    @Test
    public void whatSizeDoesNotHelpEndsSmallestAndSaysSo() {
        Resolution r = new Resolution();
        r.limit(0.5f);
        run(r, 25f, 1f, 30f, 0);
        assertTrue(!r.frames(26f, FRAME, 0.75f, 0));
    }
}

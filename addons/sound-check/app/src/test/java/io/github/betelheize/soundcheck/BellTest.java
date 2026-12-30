package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BellTest {

    private static final int RATE = 48000;

    @Test
    public void itStartsFastAndWithoutAClick() {
        for (float[] bell : new float[][] {Bell.drop(RATE), Bell.dark(RATE)}) {
            assertEquals("from silence", 0, bell[0], 0);
            // No step in the first quarter of a millisecond: a click would be one.
            for (int i = 1; i < RATE / 4000; i++) assertTrue(Math.abs(bell[i] - bell[i - 1]) < .02f);
            int half = 0;
            while (Math.abs(bell[half]) < Bell.PEAK / 2) half++;
            assertTrue("half as loud as it gets within 3 ms, not " + half, half < 3 * RATE / 1000);
        }
    }

    @Test
    public void itIsLoudestAtTheStartAndEndsInSilence() {
        for (float[] bell : new float[][] {Bell.drop(RATE), Bell.dark(RATE)}) {
            float peak = 0, first = 0;
            for (int i = 0; i < bell.length; i++) {
                peak = Math.max(peak, Math.abs(bell[i]));
                if (i < 3 * RATE / 1000) first = peak;
            }
            assertEquals(Bell.PEAK, peak, 1e-6);
            assertTrue("nearly all of it within 3 ms, not " + first, first > .85f * peak);
            assertEquals(0, bell[bell.length - 1], 1e-6);
            assertTrue("over before the next drop", bell.length < 2.4 * RATE);
        }
    }
}

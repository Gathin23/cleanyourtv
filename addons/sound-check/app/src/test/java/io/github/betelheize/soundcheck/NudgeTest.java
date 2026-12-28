package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NudgeTest {

    @Test
    public void aPressIsTenMilliseconds() {
        assertEquals(10, Nudge.move(0, 1, 0));
        assertEquals(-10, Nudge.move(0, -1, 0));
    }

    @Test
    public void holdingGoesFasterButNeverSlower() {
        for (int repeat = 1; repeat < 60; repeat++) assertTrue(Nudge.step(repeat) >= Nudge.step(repeat - 1));
        assertEquals(10, Nudge.step(7));
        assertEquals(20, Nudge.step(8));
        assertEquals(40, Nudge.step(20));
    }

    @Test
    public void aHeldKeyStopsAtTheEndAndComesBackInTens() {
        int shift = -320;
        for (int repeat = 0; repeat < 60; repeat++) shift = Nudge.move(shift, 1, repeat);
        assertEquals(400, shift);
        assertEquals(390, Nudge.move(shift, -1, 0));
        assertEquals(-400, Nudge.move(-390, -1, 30));
    }
}

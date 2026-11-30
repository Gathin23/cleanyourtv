package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MusicFeelTest {
    private float after(float bpm, float strength, float energy) {
        MusicFeel f = new MusicFeel();
        float since = 0;
        for (int i = 0; i < 60 * 40; i++) {
            since += 1 / 60f;
            boolean beat = bpm > 0 && since >= 60 / bpm;
            if (beat) since -= 60 / bpm;
            f.update(beat, strength, energy, 1 / 60f);
        }
        return f.feel();
    }

    @Test
    public void hardcoreIsHardAndABalladCalm() {
        assertTrue("" + after(175, 0.9f, 0.65f), after(175, 0.9f, 0.65f) > 0.8f);
        assertTrue("" + after(60, 0.4f, 0.25f), after(60, 0.4f, 0.25f) < 0.35f);
        float pop = after(115, 0.7f, 0.5f);
        assertTrue("" + pop, pop > 0.35f && pop < 0.8f);
        assertTrue(after(0, 0, 0) < 0.1f);
    }

    @Test
    public void theMiddleChangesNothing() {
        assertEquals(1f, MusicFeel.factor(0.5f, 0.4f, 1.7f), 1e-5f);
        assertEquals(0.4f, MusicFeel.factor(0f, 0.4f, 1.7f), 1e-5f);
        assertEquals(1.7f, MusicFeel.factor(1f, 0.4f, 1.7f), 1e-5f);
    }
}

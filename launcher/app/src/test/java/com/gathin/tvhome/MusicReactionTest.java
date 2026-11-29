package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MusicReactionTest {
    private final float[] bands = new float[AudioCapture.BANDS];

    /** Ten seconds of 120 bpm on the log scale the capture gives, at fps; returns the beats in the last eight. */
    private int beats(MusicReaction r, float quiet, float loud, int fps) {
        int beats = 0;
        for (int f = 0; f < fps * 10; f++) {
            boolean kick = f % (fps / 2) < fps / 10;
            for (int i = 0; i < bands.length; i++) bands[i] = kick && i < 4 ? loud : quiet;
            r.update(bands, true, 1f / fps);
            if (f >= fps * 2 && r.beat) beats++;
        }
        return beats;
    }

    @Test
    public void loudCompressedMusicStillHasBeats() {
        assertEquals(16, beats(new MusicReaction(), 0.82f, 0.95f, 60), 1);
    }

    @Test
    public void homeAndScreensaverRatesFindTheSameBeats() {
        assertEquals(16, beats(new MusicReaction(), 0.5f, 0.8f, 30), 1);
        assertEquals(16, beats(new MusicReaction(), 0.5f, 0.8f, 60), 1);
    }

    @Test
    public void aSteadyToneAndSilenceHaveNone() {
        assertEquals(0, beats(new MusicReaction(), 0.8f, 0.805f, 60));
        assertEquals(0, beats(new MusicReaction(), 0f, 0f, 60));
    }

    @Test
    public void aQuietPassageLowersTheEnergy() {
        MusicReaction r = new MusicReaction();
        beats(r, 0.8f, 0.95f, 60);
        float before = r.energy;
        for (int f = 0; f < 120; f++) {
            java.util.Arrays.fill(bands, 0.3f);
            r.update(bands, true, 1f / 60);
        }
        assertTrue(before + " " + r.energy, r.energy < before * 0.5f);
    }
}

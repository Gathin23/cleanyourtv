package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class BeatDetectorTest {
    private interface Sound {
        float at(float t);
    }

    private int beats(float seconds, int looks, Sound low, Sound high) {
        BeatDetector d = new BeatDetector();
        int n = 0;
        for (int i = 0; i < seconds * looks; i++) {
            float t = i / (float) looks;
            if (d.update(low.at(t), high.at(t), 1f / looks) && t > 2) n++;
        }
        return n;
    }

    @Test
    public void hardcoreKicksThatHardlyLetGo() {
        // 168 bpm: bass all the way through but for a gap of 40 ms before each kick, as recorded from the TV.
        float beat = 60f / 168;
        for (int looks : new int[] {60, 90}) {
            int n = beats(22, looks, t -> t % beat > beat - 0.04f ? 0.05f : 0.16f, t -> 0.06f);
            assertEquals(20 / beat, n, 2);
        }
    }

    @Test
    public void technoWithAQuietBetweenTheKicks() {
        float beat = 60f / 130;
        int n = beats(22, 90, t -> 0.02f + 0.3f * (float) Math.exp(-(t % beat) / 0.08f), t -> 0.03f);
        assertEquals(20 / beat, n, 2);
    }

    @Test
    public void nothingInASteadyToneAWaveringPadOrSilence() {
        assertEquals(0, beats(20, 90, t -> 0.2f, t -> 0.1f));
        assertEquals(0, beats(20, 90, t -> 0.15f + 0.05f * (float) Math.sin(t * 3), t -> 0.08f));
        assertEquals(0, beats(20, 90, t -> 0f, t -> 0f));
        Random r = new Random(1);
        assertTrue(beats(20, 90, t -> 0.2f + 0.02f * r.nextFloat(), t -> 0.1f + 0.01f * r.nextFloat()) < 3);
    }

    @Test
    public void aBreakdownAfterLoudKicksIsLeftAlone() {
        BeatDetector d = new BeatDetector();
        float beat = 60f / 170;
        int n = 0;
        for (int i = 0; i < 90 * 30; i++) {
            float t = i / 90f;
            boolean loud = t < 15;
            float low = loud ? (t % beat > beat - 0.05f ? 0.03f : 0.25f) : 0.004f + 0.004f * (float) Math.abs(Math.sin(t * 9));
            if (d.update(low, loud ? 0.1f : 0.02f + 0.005f * (float) Math.sin(t * 13), 1 / 90f) && !loud) n++;
        }
        assertTrue("" + n, n < 3);
    }

    @Test
    public void aHarderKickHitsHarder() {
        float[] last = new float[2];
        BeatDetector d = new BeatDetector();
        for (int i = 0; i < 90 * 20; i++) {
            float t = i / 90f;
            boolean soft = (int) (t / 0.4f) % 4 == 3;
            boolean hit = t % 0.4f < 0.15f;
            d.update(hit ? (soft ? 0.09f : 0.25f) : 0.02f, 0.03f, 1 / 90f);
            if (t > 10 && t % 0.4f > 0.1f && t % 0.4f < 0.12f) last[soft ? 1 : 0] = d.strength;
        }
        assertTrue(last[0] + " " + last[1], last[0] > 1.5f * last[1]);
    }

    @Test
    public void quietMusicHasItsBeatsToo() {
        float beat = 0.5f;
        assertEquals(40, beats(22, 90, t -> 0.004f + 0.03f * (float) Math.exp(-(t % beat) / 0.1f), t -> 0.01f), 2);
    }
}

package com.gathin.tvhome;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class LavaTest {
    private static final float ASPECT = 16 / 9f;

    private static Scene.Music music(int f, float loud) {
        Scene.Music m = new Scene.Music();
        m.bands = new float[AudioCapture.BANDS];
        for (int i = 0; i < m.bands.length; i++) m.bands[i] = loud * (float) (0.5 + 0.5 * Math.sin(f * 0.05 + i));
        m.energy = loud;
        m.bass = loud * (f % 30 < 8 ? 1f : 0.3f);
        m.beat = loud > 0.2f && f % 30 == 0;
        m.strength = 0.8f;
        return m;
    }

    @Test
    public void staysInThePictureWhateverTheStyle() {
        for (int style = 0; style < Lava.STYLES; style++) {
            Lava l = new Lava(new Random(style));
            for (int f = 0; f < 60 * 90; f++) {
                if (f % 600 == 0) l.show(style);
                l.update(music(f, f % 1800 < 900 ? 1f : 0.05f), f % 400 == 0 ? 3f : f % 50 == 0 ? 0f : 1 / 60f, ASPECT);
                for (float v : l.data) assertTrue(v > -1f && v < 3f);
                for (float v : l.shape) assertTrue(v >= -1f && v < 2f);
                for (float v : l.bubbles) assertTrue(v > -1f && v < 3f);
                for (int i = 0; i < Lava.BLOBS; i++) assertTrue(l.shape[i * 4 + 3] > 0.5f);
                assertTrue(Math.abs(Math.hypot(l.upX, l.upY) - 1) < 1e-3);
            }
        }
    }

    @Test
    public void waxRisesAndComesBack() {
        Lava l = new Lava(new Random(3));
        boolean[] low = new boolean[Lava.BLOBS];
        int[] trips = new int[Lava.BLOBS];
        for (int f = 0; f < 60 * 90; f++) {
            if (f % 300 == 0) l.show(Lava.CLASSIC);
            l.update(music(f, 0.6f), 1 / 60f, ASPECT);
            for (int i = 0; i < Lava.BLOBS; i++) {
                float y = l.data[i * 4 + 1];
                if (low[i] ? y > 0.65f : y < 0.3f) {
                    low[i] = !low[i];
                    trips[i]++;
                }
            }
        }
        int total = 0;
        for (int t : trips) total += t;
        assertTrue("trips " + java.util.Arrays.toString(trips), total > 40);
    }

    @Test
    public void notAllOfItIsInOnePlace() {
        for (int style = 0; style < Lava.STYLES; style++) {
            Lava l = new Lava(new Random(style));
            float spread = 0;
            for (int f = 0; f < 60 * 60; f++) {
                if (f % 300 == 0) l.show(style);
                l.update(music(f, 0.6f), 1 / 60f, ASPECT);
                if (f < 1200) continue;
                float x = 0;
                float y = 0;
                for (int i = 0; i < Lava.BLOBS; i++) {
                    x += l.data[i * 4] / Lava.BLOBS;
                    y += l.data[i * 4 + 1] / Lava.BLOBS;
                }
                for (int i = 0; i < Lava.BLOBS; i++) spread += Math.hypot(l.data[i * 4] - x, l.data[i * 4 + 1] - y) / Lava.BLOBS / 2400;
            }
            assertTrue("style " + style + " " + spread, spread > 0.18f);
        }
    }

    @Test
    public void aQuietWhileAndThenLoudSetsItOff() {
        Lava l = new Lava(new Random(5));
        for (int f = 0; f < 600; f++) l.update(music(f, 0.8f), 1 / 60f, ASPECT);
        for (int f = 0; f < 600; f++) l.update(music(f, 0.05f), 1 / 60f, ASPECT);
        float most = 0;
        for (int f = 0; f < 90; f++) {
            l.update(music(f, 0.9f), 1 / 60f, ASPECT);
            most = Math.max(most, l.erupting);
        }
        assertTrue(most > 0.9f);
    }
}

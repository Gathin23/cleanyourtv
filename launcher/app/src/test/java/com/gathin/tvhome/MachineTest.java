package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class MachineTest {
    private static Scene.Music music(int f) {
        Scene.Music m = new Scene.Music();
        m.bands = new float[AudioCapture.BANDS];
        for (int i = 0; i < m.bands.length; i++) m.bands[i] = (float) (0.5 + 0.5 * Math.sin(f * 0.05 + i));
        m.energy = 0.6f;
        m.bass = f % 30 < 8 ? 1f : 0.3f;
        m.beat = f % 30 == 0;
        m.strength = 0.8f;
        return m;
    }

    @Test
    public void everyHallComesAndEveryPartIsSomewhere() {
        Machine machine = new Machine(new Random(2));
        boolean[] seen = new boolean[Machine.KINDS];
        int[] parts = new int[1];
        for (int f = 0; f < 60 * 900; f++) {
            machine.update(music(f), f % 500 == 0 ? 2f : 1 / 60f);
            if (f % 20 != 0) continue;
            seen[machine.kind(1)] = true;
            parts[0] = 0;
            machine.draw((mesh, model, base, glow, accent) -> {
                parts[0]++;
                assertTrue(mesh >= 0 && mesh < MachineMesh.COUNT);
                for (float v : model) assertTrue(Math.abs(v) < 100f);
                assertEquals(1f, model[15], 0f);
                assertEquals(0f, Math.abs(model[3]) + Math.abs(model[7]) + Math.abs(model[11]), 0f);
                assertTrue(base >= 0f && base <= 1f && glow >= 0f && glow <= 1f);
            });
            assertTrue("" + parts[0], parts[0] > 40 && parts[0] < 800);
        }
        for (boolean s : seen) assertTrue(s);
    }

    @Test
    public void facesLookAlongTheirNormals() {
        MachineMesh mesh = new MachineMesh();
        float[] d = mesh.data();
        assertEquals(d.length / 6, mesh.first[MachineMesh.COUNT]);
        // All but the ball, which is round.
        for (int i = 0; i < mesh.first[MachineMesh.BALL] * 6; i += 18) {
            float[] a = {d[i + 6] - d[i], d[i + 7] - d[i + 1], d[i + 8] - d[i + 2]};
            float[] b = {d[i + 12] - d[i], d[i + 13] - d[i + 1], d[i + 14] - d[i + 2]};
            for (int c = 0; c < 18; c += 6) {
                double n = Math.sqrt(d[i + c + 3] * d[i + c + 3] + d[i + c + 4] * d[i + c + 4] + d[i + c + 5] * d[i + c + 5]);
                assertEquals(1.0, n, 1e-3);
                assertEquals(0.0, a[0] * d[i + c + 3] + a[1] * d[i + c + 4] + a[2] * d[i + c + 5], 2e-3);
                assertEquals(0.0, b[0] * d[i + c + 3] + b[1] * d[i + c + 4] + b[2] * d[i + c + 5], 2e-3);
            }
        }
    }

    @Test
    public void thePatternHasEveryThresholdOnce() {
        boolean[] seen = new boolean[64];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int v = (MachineScene.dot(x, y) - 2) / 4;
                assertTrue(!seen[v]);
                seen[v] = true;
            }
        }
    }

    @Test
    public void everySpellComesAndGoesSlowlyAndAtMostAFewAtATime() {
        for (boolean hurry : new boolean[] {false, true}) {
            Spells s = new Spells(new Random(4));
            boolean[] full = new boolean[Spells.COUNT];
            float[] last = new float[Spells.COUNT];
            int none = 0;
            for (int f = 0; f < 60 * 1800; f++) {
                s.update(1 / 60f, hurry);
                float sum = 0;
                for (int k = 0; k < Spells.COUNT; k++) {
                    assertTrue(Math.abs(s.much[k] - last[k]) < 0.03f);
                    last[k] = s.much[k];
                    full[k] |= s.much[k] == 1f;
                    sum += s.much[k];
                }
                assertTrue("" + sum, sum < 4.01f);
                if (sum == 0f) none++;
            }
            for (boolean b : full) assertTrue(b);
            assertTrue("" + none, none < 60 * 450);
        }
    }
}

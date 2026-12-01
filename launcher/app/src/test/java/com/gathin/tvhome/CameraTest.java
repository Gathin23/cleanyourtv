package com.gathin.tvhome;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class CameraTest {
    @Test
    public void goesThroughEveryMoveWithoutJumps() {
        Camera c = new Camera(new Random(3), true);
        Scene.Music m = new Scene.Music();
        boolean[] seen = new boolean[Camera.COUNT];
        float[] last = null;
        int riding = 0;
        int frames = 60 * 1800;
        for (int f = 0; f < frames; f++) {
            m.energy = f % 1200 < 600 ? 1f : 0.1f;
            m.beat = f % 30 == 0;
            m.strength = 1f;
            c.update(m, 1 / 60f);
            seen[c.move()] = true;
            if (c.move() == Camera.RIDE) riding++;
            float[] now = {c.yaw, c.pitch, c.roll, c.distance, c.side, c.focus, c.along};
            if (last != null) for (int k = 0; k < now.length; k++) assertTrue(k + " " + (now[k] - last[k]), Math.abs(now[k] - last[k]) < 0.045f);
            last = now;
            assertTrue(Math.abs(c.pitch) <= 1.36f && Math.abs(c.roll) < 0.6f && c.distance > 0.45f && c.distance < 1.6f);
            assertTrue(c.focus >= 0f && c.focus <= 1f && c.along >= 0f && c.along <= 1f);
        }
        for (boolean s : seen) assertTrue(s);
        // Seldom.
        assertTrue("" + riding, riding < frames / 8);
    }

    @Test
    public void ridesOnlyWhereThereIsSomethingToGoAlong() {
        Camera c = new Camera(new Random(3), false);
        Scene.Music m = new Scene.Music();
        for (int f = 0; f < 60 * 900; f++) {
            c.update(m, 1 / 60f);
            assertTrue(c.move() != Camera.RIDE && c.along == 0f);
        }
    }
}

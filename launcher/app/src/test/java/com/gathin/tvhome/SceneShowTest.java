package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SceneShowTest {
    @Test
    public void scenesComeAndGoSlowlyAndTakeTurns() {
        SceneShow s = new SceneShow(new int[] {0, 2, 2, 2, 2, 2, 2}, new Random(8));
        float strength = s.strength();
        float picture = s.picture();
        float[] longest = new float[SceneShow.COUNT];
        float main = 0;
        boolean gone = false;
        for (int f = 0; f < 60 * 60 * 120; f++) {
            s.update(1 / 60f);
            assertTrue(Math.abs(s.strength() - strength) < 0.004f);
            assertTrue(Math.abs(s.picture() - picture) < 0.004f);
            strength = s.strength();
            picture = s.picture();
            assertTrue(strength + picture > 0.99f);
            main = strength == 1f && picture == 0f ? main + 1 / 60f : 0;
            longest[s.scene()] = Math.max(longest[s.scene()], main);
            gone |= longest[1] > 0 && strength == 0f;
        }
        for (int k = 1; k < SceneShow.COUNT; k++) assertTrue("scene " + k + " " + longest[k], longest[k] > 54f);
        assertTrue(gone);
    }

    @Test
    public void aSceneThatIsOffNeverComes() {
        for (int seed = 0; seed < 20; seed++) {
            SceneShow s = new SceneShow(new int[] {0, 0, 2, 0, 1, 0, 0}, new Random(seed));
            for (int f = 0; f < 60 * 400; f++) {
                s.update(1 / 60f);
                assertTrue(s.scene() == SceneShow.NONE || s.scene() == SceneShow.FRACTALS || s.scene() == SceneShow.WAVES);
            }
        }
    }

    @Test
    public void onlyShowsNothingElse() {
        SceneShow s = new SceneShow(new int[] {0, 2, 4, 2, 0, 0, 0}, new Random(8));
        for (int f = 0; f < 60 * 300; f++) s.update(1 / 60f);
        assertEquals(SceneShow.FRACTALS, s.scene());
        assertEquals(1f, s.strength(), 0f);
        assertEquals(0f, s.picture(), 0f);
    }

    @Test
    public void theSameSceneNeverComesTwiceRunning() {
        SceneShow s = new SceneShow(new int[] {0, 1, 2, 3, 2, 1, 3}, new Random(4));
        int last = 0;
        for (int f = 0; f < 30 * 60 * 90; f++) {
            if (s.update(1 / 30f)) {
                assertTrue(s.scene() != last);
                last = s.scene();
            }
        }
    }

    @Test
    public void severalOnlyScenesShareTheTime() {
        SceneShow s = new SceneShow(new int[] {0, 4, 2, 4, 2, 0, 4}, new Random(4));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int f = 0; f < 30 * 60 * 40; f++) {
            s.update(1 / 30f);
            if (s.showing()) seen.add(s.scene());
        }
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(1, 3, 6)), seen);
    }
}

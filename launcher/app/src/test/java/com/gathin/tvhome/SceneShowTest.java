package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SceneShowTest {
    @Test
    public void scenesComeAndGoSlowlyAndTakeTurns() {
        SceneShow s = new SceneShow(true, true, false, new Random(8));
        float strength = s.strength();
        float picture = s.picture();
        float[] longest = new float[3];
        float main = 0;
        boolean gone = false;
        for (int f = 0; f < 60 * 60 * 30; f++) {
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
        assertTrue(longest[SceneShow.NUMBERS] > 59f && longest[SceneShow.FRACTALS] > 59f);
        assertTrue(gone);
    }

    @Test
    public void aSceneThatIsOffNeverComes() {
        for (int seed = 0; seed < 20; seed++) {
            SceneShow s = new SceneShow(false, true, false, new Random(seed));
            for (int f = 0; f < 60 * 400; f++) {
                s.update(1 / 60f);
                assertTrue(s.scene() != SceneShow.NUMBERS);
            }
        }
    }

    @Test
    public void onlyShowsNothingElse() {
        SceneShow s = new SceneShow(false, true, true, new Random(8));
        for (int f = 0; f < 60 * 300; f++) s.update(1 / 60f);
        assertEquals(SceneShow.FRACTALS, s.scene());
        assertEquals(1f, s.strength(), 0f);
        assertEquals(0f, s.picture(), 0f);
    }
}

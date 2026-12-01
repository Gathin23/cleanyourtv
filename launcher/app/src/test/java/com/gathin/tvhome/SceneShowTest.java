package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SceneShowTest {
    @Test
    public void scenesComeAndGoSlowlyAndTakeTurns() {
        SceneShow s = new SceneShow(new int[] {0, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2}, 1, 0, false, new Random(8));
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
            SceneShow s = new SceneShow(new int[] {0, 0, 2, 0, 1, 0, 0, 0, 0, 0, 0}, 1, 0, false, new Random(seed));
            for (int f = 0; f < 60 * 400; f++) {
                s.update(1 / 60f);
                assertTrue(s.scene() == SceneShow.NONE || s.scene() == SceneShow.FRACTALS || s.scene() == SceneShow.WAVES);
            }
        }
    }

    @Test
    public void onlyShowsNothingElse() {
        SceneShow s = new SceneShow(new int[] {0, 2, 4, 2, 0, 0, 0, 0, 0, 0, 0}, 0, 0, false, new Random(8));
        for (int f = 0; f < 60 * 300; f++) s.update(1 / 60f);
        assertEquals(SceneShow.FRACTALS, s.scene());
        assertEquals(1f, s.strength(), 0f);
        assertEquals(0f, s.picture(), 0f);
    }

    @Test
    public void theSameSceneNeverComesTwiceRunning() {
        SceneShow s = new SceneShow(new int[] {0, 1, 2, 3, 2, 1, 3, 0, 0, 0, 0}, 1, 0, false, new Random(4));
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
        SceneShow s = new SceneShow(new int[] {0, 4, 2, 4, 2, 0, 4, 0, 0, 0, 0}, 1, 0, false, new Random(4));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int f = 0; f < 30 * 60 * 40; f++) {
            s.update(1 / 30f);
            if (s.showing()) seen.add(s.scene());
        }
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(1, 3, 6)), seen);
    }

    @Test
    public void apartTheyAreNeverTogether() {
        for (int fade = 0; fade < 3; fade++) {
            SceneShow s = new SceneShow(new int[] {0, 2, 2, 2, 2, 2, 2, 2, 2, 0, 0}, 0, fade, false, new Random(6));
            float main = 0;
            boolean back = false;
            for (int f = 0; f < 60 * 60 * 30; f++) {
                s.update(1 / 60f);
                assertTrue(s.strength() < 0.02f || s.picture() < 0.02f);
                if (s.strength() > 0.99f) main += 1 / 60f;
                back |= main > 0 && s.picture() > 0.99f && s.strength() == 0f;
            }
            assertTrue(main > 300 && back);
        }
    }

    @Test
    public void aShorterFadeIsShorter() {
        float[] fading = new float[3];
        for (int fade = 0; fade < 3; fade++) {
            SceneShow s = new SceneShow(new int[] {0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0}, 1, fade, false, new Random(6));
            for (int f = 0; f < 60 * 60 * 10; f++) {
                s.update(1 / 60f);
                if (s.strength() > 0.01f && s.strength() < 0.99f) fading[fade] += 1 / 60f;
            }
        }
        assertTrue(fading[0] + " " + fading[1] + " " + fading[2], fading[0] > 2 * fading[1] && fading[1] > 4 * fading[2]);
    }

    /** How often a scene came straight after another, and how often with the shapes between. */
    private int[] follows(boolean mixed, boolean together, int[] often) {
        SceneShow s = new SceneShow(often, together ? 1 : 0, 1, mixed, new Random(12));
        int[] n = new int[2];
        int last = 0;
        for (int f = 0; f < 30 * 60 * 240; f++) {
            if (s.update(1 / 30f)) {
                assertTrue(s.scene() != last);
                // Straight after another, the shapes are not there as it starts.
                if (last != 0) n[s.picture() > 0.5f ? 1 : 0]++;
                last = s.scene();
            }
        }
        return n;
    }

    @Test
    public void mixedHasScenesInARowAndAlternateHasNone() {
        int[] all = {0, 2, 2, 2, 2, 2, 2, 2, 2, 0, 0};
        for (boolean together : new boolean[] {true, false}) {
            assertEquals(0, follows(false, together, all)[0]);
            int[] n = follows(true, together, all);
            assertTrue(n[0] + " " + n[1], n[0] > 20 && n[1] > 20);
        }
    }

    @Test
    public void onlyScenesNeverShowTheShapesBetween() {
        int[] n = follows(false, false, new int[] {0, 4, 0, 4, 0, 0, 4, 2, 0, 0, 0});
        assertTrue(n[0] + " " + n[1], n[0] > 50 && n[1] == 0);
    }

    @Test
    public void theLastThreeDoNotComeBackWhileThereAreOthers() {
        SceneShow s = new SceneShow(new int[] {0, 2, 1, 3, 2, 3, 2, 2, 2, 0, 0}, 0, 1, true, new Random(3));
        int[] last = new int[3];
        int shows = 0;
        for (int f = 0; f < 30 * 60 * 120; f++) {
            if (!s.update(1 / 30f)) continue;
            for (int l : last) assertTrue(s.scene() != l);
            System.arraycopy(last, 0, last, 1, 2);
            last[0] = s.scene();
            shows++;
        }
        assertTrue("" + shows, shows > 40);
    }

    @Test
    public void twoScenesSimplyTakeTurnsAndOneComesAgain() {
        for (int[] often : new int[][] {{0, 2, 0, 3, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0}}) {
            SceneShow s = new SceneShow(often, 1, 1, true, new Random(3));
            int shows = 0;
            for (int f = 0; f < 30 * 60 * 60; f++) if (s.update(1 / 30f)) shows++;
            assertTrue("" + shows, shows > 10);
        }
    }

    @Test
    public void alwaysHasBothAllTheTime() {
        for (int[] often : new int[][] {{0, 2, 2, 2, 2, 2, 2, 2, 2, 0, 0}, {0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0}}) {
            SceneShow s = new SceneShow(often, VisualizerOptions.ALWAYS, 1, false, new Random(5));
            float without = 0;
            java.util.Set<Integer> seen = new java.util.HashSet<>();
            for (int f = 0; f < 60 * 60 * 30; f++) {
                s.update(1 / 60f);
                assertEquals(1f, s.picture(), 0f);
                if (f > 60 * 30 && s.strength() < 0.3f) without += 1 / 60f;
                if (s.showing()) seen.add(s.scene());
            }
            // Only while one goes for the next.
            assertTrue("" + without, without < 60 * 30 * 0.05f);
            assertTrue(seen.size() == (often[1] == 0 ? 1 : 8));
        }
    }

    @Test
    public void shapesJoinTheOnlySceneWhenTheyMayMix() {
        for (int[] often : new int[][] {{0, 2, 2, 2, 0, 2, 0, 2, 4, 0, 0}, {0, 2, 4, 2, 0, 0, 0, 2, 4, 0, 0}}) {
            SceneShow s = new SceneShow(often, 1, 0, false, new Random(5));
            float alone = 0;
            float joined = 0;
            float gone = 0;
            for (int f = 0; f < 60 * 60 * 40; f++) {
                s.update(1 / 60f);
                if (f < 60 * 60) continue;
                assertTrue(often[s.scene()] == VisualizerOptions.ONLY);
                if (s.picture() < 0.1f) alone += 1 / 60f;
                if (s.picture() > 0.9f) joined += 1 / 60f;
                if (s.strength() < 0.05f) gone += 1 / 60f;
            }
            assertTrue(alone + " " + joined + " " + gone, alone > 600 && joined > 200 && alone > joined);
            // One by itself never goes; several make room for each other.
            assertTrue("" + gone, gone < (often[2] == VisualizerOptions.ONLY ? 400 : 1));
        }
    }

    @Test
    public void effectsStayAsLongAsIsSet() {
        float[][] range = {{15f, 30f}, {30f, 55f}, {55f, 90f}, {90f, 150f}};
        for (int stay = 0; stay < range.length; stay++) {
            SceneShow s = new SceneShow(new int[] {0, 2, 2, 2, 0, 0, 0, 0, 0, 0, 0}, 0, 2, false, stay, new Random(5));
            float main = 0;
            int times = 0;
            for (int f = 0; f < 60 * 3600; f++) {
                s.update(1 / 60f);
                if (s.strength() == 1f) {
                    main += 1 / 60f;
                } else if (main > 0f) {
                    assertTrue(main + " " + stay, main > range[stay][0] - 0.5f && main < range[stay][1] + 0.5f);
                    main = 0;
                    times++;
                }
            }
            assertTrue("" + times, times > 5);
        }
    }

    @Test
    public void oneSceneGoesAsTheNextComes() {
        for (int fade = 0; fade < 3; fade++) {
            SceneShow s = new SceneShow(new int[] {0, 4, 4, 0, 0, 0, 0, 0, 0, 0, 0}, 0, fade, false, 0, new Random(5));
            int crossed = 0;
            int last = SceneShow.NONE;
            for (int f = 0; f < 60 * 600; f++) {
                int before = s.scene();
                s.update(1 / 60f);
                if (s.leaving() == SceneShow.NONE) {
                    last = SceneShow.NONE;
                    continue;
                }
                if (last == SceneShow.NONE) {
                    crossed++;
                    assertEquals(before, s.leaving());
                    assertTrue(s.strength() < 0.2f);
                }
                last = s.leaving();
                assertTrue(s.scene() != s.leaving());
                assertEquals(0f, s.picture(), 0f);
                assertEquals(1f, s.strength() + s.leavingStrength(), 1e-4f);
            }
            assertTrue("" + crossed, crossed > 5);
        }
    }
}

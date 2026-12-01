package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VisualizerOptionsTest {
    @Test
    public void everySettingHasANameAndAValidDefault() {
        assertEquals(VisualizerOptions.COUNT, VisualizerOptions.KEYS.length);
        VisualizerOptions o = new VisualizerOptions(i -> -1, i -> -1, 0, 0);
        for (int i = 0; i < VisualizerOptions.COUNT; i++) assertTrue(VisualizerOptions.valid(i, o.get(i)));
        assertFalse(o.is(VisualizerOptions.ENABLED));
        assertEquals(1f, o.scale(VisualizerOptions.SPEED, 0.5f, 2f), 0f);
    }

    @Test
    public void theChoiceOnTheTvWinsOverTheThemeAndNonsenseOverNeither() {
        VisualizerOptions o = new VisualizerOptions(i -> i == VisualizerOptions.PIPES ? 2 : i == VisualizerOptions.SPEED ? 9 : -1,
                i -> i == VisualizerOptions.PIPES ? 4 : i == VisualizerOptions.SHAPES ? 0 : -1, 0, 0);
        assertEquals(VisualizerOptions.ONLY, o.get(VisualizerOptions.PIPES));
        assertEquals(1, o.get(VisualizerOptions.SPEED));
        assertEquals(VisualizerOptions.ALL_SHAPES, o.get(VisualizerOptions.SHAPES));
    }

    @Test
    public void onlyWhatTheRendererIsBuiltWithNeedsANewOne() {
        VisualizerOptions a = new VisualizerOptions(i -> -1, i -> -1, 0, 0);
        assertFalse(a.needsRestart(new VisualizerOptions(i -> -1, i -> i == VisualizerOptions.SPEED ? 2 : -1, 0, 0)));
        assertTrue(a.needsRestart(new VisualizerOptions(i -> -1, i -> i == VisualizerOptions.FRACTALS ? 2 : -1, 0, 0)));
    }

    @Test
    public void shapesKnownOnlyToBeOnOrOffComeUpSometimes() {
        VisualizerOptions o = new VisualizerOptions(i -> -1, i -> i == VisualizerOptions.SHAPES ? 1 << 2 | 1 << 20 : -1, 0, 0);
        for (int k = 0; k < VisualizerOptions.SHAPE_COUNT; k++) {
            assertEquals(k == 2 || k == 20 ? VisualizerOptions.SOMETIMES : VisualizerOptions.OFF, o.shape(k));
        }
    }

    @Test
    public void eachShapeIsKeptOnItsOwn() {
        int[] saved = new int[VisualizerOptions.COUNT];
        java.util.Arrays.fill(saved, -1);
        for (int k = 0; k < VisualizerOptions.SHAPE_COUNT; k++) {
            VisualizerOptions o = new VisualizerOptions(i -> -1, i -> saved[i], 0, 0);
            saved[VisualizerOptions.settingOf(k)] = o.withShape(k, k % 5);
        }
        VisualizerOptions o = new VisualizerOptions(i -> -1, i -> saved[i], 0, 0);
        for (int k = 0; k < VisualizerOptions.SHAPE_COUNT; k++) assertEquals(k % 5, o.shape(k));
        java.util.Arrays.fill(saved, VisualizerOptions.OFTEN_SHAPES, VisualizerOptions.OFTEN_SHAPES + 3, 0);
        VisualizerOptions none = new VisualizerOptions(i -> -1, i -> saved[i], 0, 0);
        for (int k = 0; k < VisualizerOptions.SHAPE_COUNT; k++) assertEquals(VisualizerOptions.SOMETIMES, none.shape(k));
        assertFalse(VisualizerOptions.valid(VisualizerOptions.OFTEN_SHAPES, 5));
        assertFalse(VisualizerOptions.valid(VisualizerOptions.OFTEN_SHAPES, 1 << 21));
    }

    @Test
    public void goingOnGoesThroughEveryChoiceAndBack() {
        for (int setting = 0; setting < VisualizerOptions.COUNT; setting++) {
            int n = VisualizerOptions.choices(setting);
            if (n == 0) continue;
            boolean[] seen = new boolean[n];
            int v = 0;
            for (int k = 0; k < n; k++) {
                assertFalse(seen[v]);
                seen[v] = true;
                int next = VisualizerOptions.next(setting, v, 1);
                assertEquals(v, VisualizerOptions.next(setting, next, -1));
                v = next;
            }
            assertEquals(0, v);
        }
    }
}

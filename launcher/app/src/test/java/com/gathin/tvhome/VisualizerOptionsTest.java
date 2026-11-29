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
}

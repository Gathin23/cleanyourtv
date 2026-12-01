package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ColorSchemesTest {
    @Test
    public void theSettingsGoThroughEveryChoiceOnce() {
        boolean[] seen = new boolean[VisualizerOptions.choices(VisualizerOptions.COLORS)];
        assertEquals(seen.length, ColorSchemes.SHOWN.length);
        for (int c : ColorSchemes.SHOWN) {
            assertTrue(!seen[c]);
            seen[c] = true;
        }
    }

    @Test
    public void everyChoiceIsAPaletteAndAnyIsAllButTheThemes() {
        Random random = new Random(1);
        boolean[] mixed = new boolean[ColorSchemes.PALETTES];
        boolean[] any = new boolean[ColorSchemes.PALETTES];
        for (int i = 0; i < 1000; i++) {
            mixed[ColorSchemes.palette(0, random)] = true;
            any[ColorSchemes.palette(ColorSchemes.ANY, random)] = true;
        }
        for (int p = 0; p < ColorSchemes.PALETTES; p++) {
            assertEquals(p < ColorSchemes.FIRST, mixed[p]);
            assertEquals(p != 1, any[p]);
            assertEquals(p, ColorSchemes.palette(p + 1, random));
        }
    }

    @Test
    public void coloursAreOpaqueBrightAndGoRoundWithoutJumps() {
        for (int p = ColorSchemes.FIRST; p < ColorSchemes.PALETTES; p++) {
            assertEquals(ColorSchemes.at(p, 0f), ColorSchemes.at(p, 4f));
            assertEquals(ColorSchemes.at(p, 3f), ColorSchemes.at(p, -1f));
            int last = ColorSchemes.at(p, -4f);
            for (float x = -4f; x < 8f; x += 0.01f) {
                int c = ColorSchemes.at(p, x);
                assertEquals(0xFF, c >>> 24);
                int most = 0;
                for (int s = 0; s <= 16; s += 8) {
                    assertTrue(Math.abs((c >> s & 0xFF) - (last >> s & 0xFF)) < 8);
                    most = Math.max(most, c >> s & 0xFF);
                }
                assertTrue(most > 110);
                last = c;
            }
        }
    }
}

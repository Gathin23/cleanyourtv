package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class NumberFieldTest {
    private final float[] bands = new float[AudioCapture.BANDS];

    private void run(NumberField f, float seconds, float energy, boolean beats) {
        Arrays.fill(bands, 0.6f);
        for (int i = 0; i < seconds * 60; i++) f.update(1 / 60f, bands, energy, 0.5f, beats && i % 30 == 0, 1f);
    }

    private String row(NumberField f, int r) {
        StringBuilder s = new StringBuilder();
        for (int c = 0; c < NumberField.COLS; c++) s.append(NumberField.GLYPHS.charAt(f.cells[(r * NumberField.COLS + c) * 4]));
        return s.toString();
    }

    @Test
    public void countsInOrder() {
        NumberField f = new NumberField(new Random(2));
        f.show(NumberField.COUNT);
        run(f, 3, 0.3f, false);
        String[] words = row(f, 0).trim().split(" +");
        assertEquals(16, words.length);
        for (int i = 1; i < words.length; i++) {
            assertEquals(Integer.parseInt(words[i - 1]) + 1, Integer.parseInt(words[i]));
        }
    }

    @Test
    public void rulesMarkTheRightNumbers() {
        assertTrue(NumberField.matches(0, 3, 97));
        assertFalse(NumberField.matches(0, 3, 91));
        assertTrue(NumberField.matches(1, 7, 91));
        assertTrue(NumberField.matches(2, 3, 1331));
        assertFalse(NumberField.matches(2, 3, 1332));
        assertTrue(NumberField.matches(3, 4, 1432));
        assertTrue(NumberField.matches(4, 3, 144));
        assertTrue(NumberField.matches(4, 3, 55));
        assertFalse(NumberField.matches(4, 3, 56));
        assertTrue(NumberField.matches(5, 9, 1998));
    }

    @Test
    public void everyModeStaysInTheAtlasForMinutes() {
        for (int seed = 0; seed < 10; seed++) {
            NumberField f = new NumberField(new Random(seed));
            for (int s = 0; s < 120; s++) {
                run(f, 1, s % 10 / 10f, true);
                for (int i = 0; i < NumberField.CELLS; i++) {
                    assertTrue(f.cells[i * 4] >= 0 && f.cells[i * 4] < NumberField.GLYPHS.length());
                }
            }
        }
    }

    @Test
    public void aMarkIsNeverMostOfTheGrid() {
        for (int mode = 0; mode < NumberField.MODES; mode++) {
            for (int seed = 0; seed < 20; seed++) {
                NumberField f = new NumberField(new Random(seed));
                f.show(mode);
                run(f, 4, 0.8f, false);
                int lit = 0;
                for (int i = 0; i < NumberField.CELLS; i++) if ((f.cells[i * 4 + 2] & 0xFF) > 128) lit++;
                assertTrue("mode " + mode + " seed " + seed + " lit " + lit, lit < NumberField.CELLS * 0.55f);
            }
        }
    }

    @Test
    public void theSpiralVisitsEveryPlaceOnceAndNeverJumps() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int k = 0; k < 2400; k++) {
            int x = NumberField.spiralX(k);
            int y = NumberField.spiralY(k);
            assertTrue(seen.add(x + "," + y));
            if (k == 0) continue;
            assertEquals(1, Math.abs(x - NumberField.spiralX(k - 1)) + Math.abs(y - NumberField.spiralY(k - 1)));
        }
    }

    @Test
    public void theSieveLeavesThePrimes() {
        NumberField f = new NumberField(new Random(2));
        f.show(NumberField.SIEVE);
        Arrays.fill(bands, 0.6f);
        int most = 0;
        for (int i = 0; i < 60 * 40 && f.mode() == NumberField.SIEVE; i++) {
            f.update(1 / 60f, bands, 0.8f, 0.5f, false, 1f);
            int digits = 0;
            for (int c = 0; c < NumberField.CELLS; c++) if (f.cells[c * 4 + 2] != 0 && (f.cells[c * 4 + 2] & 0xFF) > 200) digits++;
            most = Math.max(most, digits);
        }
        // The 100 primes up to 544: 4 of one digit, 21 of two, 75 of three.
        assertEquals(4 + 21 * 2 + 75 * 3, most);
    }
}

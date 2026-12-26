package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Config.parseColor: blank background_color values return the fallback without calling
 * Color.parseColor(), which reads charAt(0) and throws StringIndexOutOfBoundsException on "".
 */
public class ConfigColorTest {
    private static final int FALLBACK = 0xFF000000;

    /** Mimics Android's Color.parseColor on empty input and hex strings. */
    private static int androidLikeParse(String s) {
        if (s.charAt(0) == '#') {
            return (int) Long.parseLong(s.substring(1), 16);
        }
        throw new IllegalArgumentException("Unknown color");
    }

    @Test public void emptyStringReturnsFallbackWithoutThrowing() {
        assertEquals(FALLBACK, Config.parseColor("", FALLBACK, ConfigColorTest::androidLikeParse));
    }

    @Test public void whitespaceOnlyStringReturnsFallbackWithoutThrowing() {
        assertEquals(FALLBACK, Config.parseColor("   \t\n ", FALLBACK, ConfigColorTest::androidLikeParse));
    }

    @Test public void nullReturnsFallback() {
        assertEquals(FALLBACK, Config.parseColor(null, FALLBACK, s -> {
            throw new AssertionError("parser must not run on null");
        }));
    }

    @Test public void invalidColourReturnsFallback() {
        assertEquals(FALLBACK, Config.parseColor("chartreuse", FALLBACK, ConfigColorTest::androidLikeParse));
    }

    @Test public void validColourIsTrimmedAndForcedOpaque() {
        assertEquals(0xFF112233, Config.parseColor("  #00112233 ", FALLBACK, ConfigColorTest::androidLikeParse));
        assertEquals(0xFF0A0B0C, Config.parseColor(" #0A0B0C ", FALLBACK, ConfigColorTest::androidLikeParse));
    }
}

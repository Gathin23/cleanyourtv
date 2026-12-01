package com.gathin.tvhome;

/** Ready-made colours that go together, four each, gone through round and round. No GL in here. */
final class ColorSchemes {
    /** The palettes before these: the rainbow, the theme's two and opposites. */
    static final int FIRST = 3;
    private static final int[][] SCHEMES = {
            // Fire, ocean, neon, sunset, forest, ice, candy.
            {0xFF2A00, 0xFF7A00, 0xFFC400, 0xD4003C},
            {0x0047FF, 0x00A2FF, 0x00E5D0, 0x3A2BD6},
            {0xFF00C8, 0x00F0FF, 0x8A00FF, 0xC6FF00},
            {0xFF5E3A, 0xFF2D78, 0x8E2DE2, 0xFFB347},
            {0x0FA83C, 0x9BE01F, 0x00B894, 0xE0A63A},
            {0x5AC8FF, 0xFFFFFF, 0x6A7CFF, 0xB8F0FF},
            {0xFF6FB5, 0x78E4FF, 0xFFE066, 0xB388FF},
    };
    static final int COUNT = SCHEMES.length;
    static final int PALETTES = FIRST + COUNT;

    /** What COLORS may be after the palettes: any of them but the theme's. */
    static final int ANY = PALETTES + 1;
    /** COLORS, in the order they are gone through in the settings; its 0 is one of the first three. */
    static final int[] SHOWN = {0, ANY, 1, 3, 4, 5, 6, 7, 8, 9, 10, 2};

    private ColorSchemes() {}

    static boolean is(int palette) {
        return palette >= FIRST;
    }

    /** The palette for a choice of COLORS. */
    static int palette(int colors, java.util.Random random) {
        if (colors == 0) return random.nextInt(FIRST);
        if (colors != ANY) return colors - 1;
        int k = random.nextInt(PALETTES - 1);
        // All but 1, the theme's.
        return k == 0 ? 0 : k + 1;
    }

    /** The colour at a place, where every whole number is the next of the four. */
    static int at(int palette, float place) {
        int[] s = SCHEMES[palette - FIRST];
        int i = (int) Math.floor(place);
        float t = place - i;
        int a = s[Math.floorMod(i, s.length)];
        int b = s[Math.floorMod(i + 1, s.length)];
        int c = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int x = a >> shift & 0xFF;
            c = c << 8 | Math.round(x + ((b >> shift & 0xFF) - x) * t);
        }
        return c;
    }
}

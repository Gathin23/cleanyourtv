package com.gathin.tvhome;

import java.util.function.ToIntFunction;

/**
 * What the visualizer looks like, as one small number per setting. A theme gives the starting values of some, the
 * Visualizer page on the TV any of them, and what neither sets keeps the default.
 */
final class VisualizerOptions {
    static final int ENABLED = 0;
    static final int STYLE = 1;
    static final int RESOLUTION = 2;
    static final int LINES = 3;
    static final int REACTION = 4;
    static final int PUNCH = 5;
    static final int SPEED = 6;
    static final int PACE = 7;
    static final int COLORS = 8;
    static final int NEGATIVE = 9;
    static final int TRAILS = 10;
    static final int STROKE = 11;
    static final int DISTORT = 12;
    static final int DEPTH = 13;
    static final int SHAPES = 14;
    static final int WIRES = 15;
    static final int SOLIDS = 16;
    static final int PIPES = 17;
    static final int NUMBERS = 18;
    static final int FRACTALS = 19;
    static final int SENSITIVITY = 20;
    static final int FEEL = 21;
    static final int WORMHOLE = 22;
    static final int WAVES = 23;
    static final int GALAXY = 24;
    static final int LASERS = 25;
    static final int RELIEF = 26;
    static final int INK = 27;
    static final int NETWORK = 28;
    static final int TOGETHER = 29;
    static final int FADE = 30;
    static final int ORDER = 31;
    static final int LAVA = 32;
    static final int MACHINE = 33;
    static final int ADAPT = 34;
    static final int COUNT = 35;

    static final int BARS = 0;
    static final int AMBIENCE = 1;
    /** REACTION: the beats of a BeatDetector. */
    static final int TIGHT = 2;
    /** TOGETHER: scenes and shapes one after the other, mixing now and then, or both all the time. */
    static final int APART = 0;
    static final int ALWAYS = 2;
    /** FEEL: by the music itself, or one of the three. */
    static final int AUTOMATIC = 0;
    static final int CALM = 1;
    static final int BALANCED = 2;
    static final int HARD = 3;
    /** How often an effect comes up. */
    static final int OFF = 0;
    static final int RARELY = 1;
    static final int SOMETIMES = 2;
    static final int OFTEN = 3;
    static final int ONLY = 4;
    static final int SHAPE_COUNT = 21;
    static final int ALL_SHAPES = (1 << SHAPE_COUNT) - 1;

    /** Under these names the Visualizer page saves them. */
    static final String[] KEYS = {"enabled", "style", "resolution", "lines", "reaction", "punch", "speed", "pace", "colors",
            "negative", "trails", "stroke", "distort", "depth", "shapes", "wires", "solids", "pipes", "numbers", "fractals",
            "sensitivity", "feel", "wormhole", "waves", "galaxy", "lasers",
            "relief", "ink", "network", "together", "fade", "order", "lava", "machine", "adapt"};
    /** How many values each has; 0 for those that are not a choice from a list. */
    private static final int[] VALUES = {2, 2, 0, 2, 3, 3, 3, 3, 4, 2, 3, 3, 3, 4, 0, 3, 3, 5, 5, 5, 3, 4, 5, 5, 5, 5, 3, 5, 5, 3, 3, 2, 5, 5, 3};
    private static final int[] DEFAULTS = {0, BARS, 0, 0, 0, 1, 1, 1, 0, 0, 1, 1, 1, 1, ALL_SHAPES, 1, 1, OFF, OFF, OFF, 1,
            BALANCED, OFF, OFF, OFF, OFF, 0, OFF, OFF, 1, 0, 0, OFF, OFF, 0};

    private final int[] values = new int[COUNT];
    final int color;
    final int color2;

    /** theme and chosen answer a setting's number, or a negative one where they do not set it. */
    VisualizerOptions(ToIntFunction<Integer> theme, ToIntFunction<Integer> chosen, int color, int color2) {
        for (int i = 0; i < COUNT; i++) {
            int v = chosen.applyAsInt(i);
            if (!valid(i, v)) v = theme.applyAsInt(i);
            values[i] = valid(i, v) ? v : DEFAULTS[i];
        }
        this.color = color;
        this.color2 = color2;
    }

    static boolean valid(int setting, int v) {
        if (setting == RESOLUTION) return v >= 0 && v <= 100;
        // With no shape left there is nothing to draw.
        if (setting == SHAPES) return v > 0 && v <= ALL_SHAPES;
        return v >= 0 && v < VALUES[setting];
    }

    static int choices(int setting) {
        return VALUES[setting];
    }

    int get(int setting) {
        return values[setting];
    }

    boolean is(int setting) {
        return values[setting] != 0;
    }

    /** One of three, for the settings with a low, a normal and a high. */
    float scale(int setting, float low, float high) {
        return values[setting] == 0 ? low : values[setting] == 1 ? 1f : high;
    }

    /** True when going over to the other takes a new visualizer rather than a word to the running one. */
    boolean needsRestart(VisualizerOptions other) {
        for (int i : new int[] {STYLE, RESOLUTION, LINES, REACTION, NEGATIVE, PIPES, NUMBERS, FRACTALS, WORMHOLE, WAVES,
                GALAXY, LASERS, INK, NETWORK, LAVA, MACHINE, TOGETHER, FADE, ORDER}) {
            if (values[i] != other.values[i]) return true;
        }
        return color != other.color || color2 != other.color2;
    }
}

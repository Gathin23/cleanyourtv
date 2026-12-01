package com.gathin.tvhome;

import java.util.Random;

/** The handful of colours the machine is in, from dark to bright, and one apart for its lamps; others after a while. */
final class DotColors {
    static final int SHADES = 4;
    private static final float BLEND_S = 3f;
    /** The shades, the one apart, and how bright it is far off. */
    private static final float[][] KINDS = {
            {0f, 0f, 0f, 0.8f, 0.03f, 0.04f, 1f, 0.76f, 0.06f, 1f, 0.98f, 0.9f, 0.1f, 0.9f, 0.25f, 0f},
            {0.03f, 0f, 0.01f, 0.72f, 0.04f, 0.05f, 0.1f, 0.74f, 0.18f, 1f, 0.95f, 0.7f, 1f, 0.75f, 0.05f, 0.62f},
            {0f, 0f, 0f, 0.4f, 0f, 0.02f, 0.93f, 0.08f, 0.06f, 1f, 0.88f, 0.76f, 1f, 0.8f, 0.1f, 0f},
            {0f, 0f, 0f, 0.3f, 0.2f, 0.02f, 0.95f, 0.72f, 0.06f, 1f, 0.96f, 0.82f, 0.95f, 0.08f, 0.06f, 0f},
            {0f, 0.01f, 0.05f, 0.03f, 0.25f, 0.5f, 0.92f, 0.14f, 0.08f, 1f, 0.9f, 0.55f, 0.1f, 0.85f, 0.9f, 0.06f},
            {0.02f, 0f, 0f, 0.55f, 0.02f, 0.03f, 0.9f, 0.07f, 0.06f, 1f, 0.84f, 0.2f, 1f, 1f, 0.95f, 0.66f},
    };

    final float[] shades = new float[SHADES * 3];
    final float[] apart = new float[3];
    float fog;

    private final Random random;
    private int kind;
    private float left;

    DotColors(Random random) {
        this.random = random;
        restart();
    }

    void restart() {
        kind = random.nextInt(KINDS.length);
        left = Scene.lasting(random, 30f);
        go(1f);
    }

    void update(float dt, boolean hurry) {
        left -= hurry ? dt * Scene.HURRY : dt;
        if (left <= 0f) {
            kind = (kind + 1 + (hurry ? 0 : random.nextInt(KINDS.length - 1))) % KINDS.length;
            left = Scene.lasting(random, 30f);
        }
        go(Scene.rate(dt, BLEND_S / 3f));
    }

    private void go(float by) {
        float[] to = KINDS[kind];
        for (int c = 0; c < shades.length; c++) shades[c] += (to[c] - shades[c]) * by;
        for (int c = 0; c < 3; c++) apart[c] += (to[shades.length + c] - apart[c]) * by;
        fog += (to[shades.length + 3] - fog) * by;
    }
}

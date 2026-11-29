package com.gathin.tvhome;

import java.util.Random;

/**
 * visualizer_negative: now and then the lines being drawn fade to their opposite colours and later back, through a soft
 * grey rather than through the colours in between. As bright as before, so nothing gets glaring, and the background
 * and the trails already there are left alone. Fades take seconds and never follow the beat: no flashing.
 */
final class ColorNegative {
    private static final float FADE_S = 4f;

    private final boolean enabled;
    private final Random random;
    private float amount;
    private float wait;
    private boolean on;

    ColorNegative(boolean enabled, Random random) {
        this.enabled = enabled;
        this.random = random;
        wait = 8f + random.nextFloat() * 10f;
    }

    void update(float dt) {
        if (!enabled) return;
        amount = Math.max(0f, Math.min(1f, amount + (on ? dt : -dt) / FADE_S));
        wait -= dt;
        if (wait > 0) return;
        on = !on;
        wait = 14f + random.nextFloat() * 14f;
    }

    /** 0 for the colours as they are, 1 for their opposites. */
    float amount() {
        return amount;
    }

    /** Turns the r, g, b at the offset as far as the fade is. */
    void apply(float[] rgb, int o) {
        if (amount <= 0f) return;
        float t = amount * amount * (3f - 2f * amount);
        float sum = Math.max(rgb[o], Math.max(rgb[o + 1], rgb[o + 2])) + Math.min(rgb[o], Math.min(rgb[o + 1], rgb[o + 2]));
        for (int k = o; k < o + 3; k++) rgb[k] += (sum - 2 * rgb[k]) * t;
    }
}

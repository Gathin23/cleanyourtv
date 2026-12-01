package com.gathin.tvhome;

import java.util.Random;

/**
 * Whirls in a fluid that carry each other along, as whirls in a real one do: a pair turning opposite ways shoots off as
 * a jet, two the same way dance round each other. No GL in here.
 */
final class Vortices {
    static final int MAX = 8;
    private static final float LIFE_S = 4.5f;

    /** x, y (the height of the picture is 1), strength, and radius squared, by whirl. */
    final float[] data = new float[MAX * 4];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final Random random;
    private int next;

    Vortices(Random random) {
        this.random = random;
        for (int i = 0; i < MAX; i++) data[i * 4 + 3] = 0.004f;
    }

    /** Two that shoot off together from x, y in a direction. */
    void jet(float x, float y, float angle, float strength) {
        float apart = 0.05f + 0.02f * random.nextFloat();
        float px = -(float) Math.sin(angle) * apart;
        float py = (float) Math.cos(angle) * apart;
        put(x + px, y + py, strength);
        put(x - px, y - py, -strength);
    }

    void whirl(float x, float y, float strength) {
        put(x, y, strength);
    }

    private void put(float x, float y, float strength) {
        int o = next * 4;
        data[o] = x;
        data[o + 1] = y;
        data[o + 2] = strength;
        data[o + 3] = 0.0018f + 0.002f * random.nextFloat();
        next = (next + 1) % MAX;
    }

    void update(float dt, float aspect) {
        for (int i = 0; i < MAX; i++) {
            vx[i] = 0;
            vy[i] = 0;
            for (int j = 0; j < MAX; j++) {
                if (i == j) continue;
                float dx = data[i * 4] - data[j * 4];
                float dy = data[i * 4 + 1] - data[j * 4 + 1];
                float f = data[j * 4 + 2] / (dx * dx + dy * dy + data[j * 4 + 3]);
                vx[i] -= dy * f;
                vy[i] += dx * f;
            }
        }
        float fade = (float) Math.exp(-dt / LIFE_S);
        for (int i = 0; i < MAX; i++) {
            int o = i * 4;
            float speed = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i]);
            float most = speed > 1.2f ? 1.2f / speed : 1f;
            // Stays about in the picture.
            data[o] = Math.max(-0.1f, Math.min(aspect + 0.1f, data[o] + vx[i] * most * dt));
            data[o + 1] = Math.max(-0.1f, Math.min(1.1f, data[o + 1] + vy[i] * most * dt));
            data[o + 2] *= fade;
            data[o + 3] += 0.0012f * dt;
        }
    }
}

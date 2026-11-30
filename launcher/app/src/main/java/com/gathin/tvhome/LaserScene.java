package com.gathin.tvhome;

import java.util.Random;

/**
 * visualizer_lasers: fans of laser beams from along the edges, moving in patterns that change with the beat. Beams dim
 * and brighten with the spectrum, never all the way off, and patterns turn into each other: nothing strobes.
 */
final class LaserScene extends Scene {
    private static final int HEADS = 6;
    private static final int BEAMS = 9;
    private static final float[] HEAD_X = {0.1f, 0.37f, 0.63f, 0.9f, 0.2f, 0.8f};
    private static final boolean[] TOP = {false, false, false, false, true, true};
    private static final int BEATS_A_PATTERN = 10;
    private static final int PARAMS = 6;

    private final Random random;
    private final GlowLines lines = new GlowLines(HEADS * BEAMS + HEADS * 2);
    /** Fan width, sweep width, sweep speed, the heads' lag, lean to the middle, curl of the fan. */
    private final float[] now = {0.9f, 0.4f, 0.8f, 0.6f, 0.1f, 0f};
    private final float[] to = now.clone();
    private final float[] lit = new float[HEADS * BEAMS];
    private int beats;
    private int beatsFor = BEATS_A_PATTERN;
    private float since;
    private float swing;
    private float hit;
    private int side;

    LaserScene(Random random) {
        this.random = random;
    }

    @Override void init(int width, int height) {
        lines.init();
    }

    @Override void release() {
        lines.release();
    }

    @Override void restart() {
        pattern();
    }

    @Override float wipe() {
        return 0.45f;
    }

    private void pattern() {
        to[0] = 0.12f + random.nextFloat() * (random.nextInt(3) == 0 ? 2.2f : 1.1f);
        to[1] = random.nextFloat() * 0.9f;
        to[2] = 0.4f + random.nextFloat() * 1.3f;
        to[3] = random.nextInt(3) == 0 ? 0f : random.nextFloat() * 1.6f;
        to[4] = -0.35f + random.nextFloat() * 0.9f;
        to[5] = (random.nextFloat() - 0.5f) * 1.2f;
        beats = 0;
        // In fours, as music goes.
        beatsFor = 4 * Math.max(1, Math.round(lasting(random, BEATS_A_PATTERN) / 4f));
        since = 0;
    }

    @Override void update(Music m, float dt) {
        since += dt;
        if (m.beat) {
            beats++;
            side = 1 - side;
            hit = Math.max(hit, 0.3f + 0.7f * m.strength);
            if (beats >= beatsFor && since > 2.5f) pattern();
        }
        if (since > (m.hurry ? 3f : 1.5f * beatsFor)) pattern();
        hit *= (float) Math.exp(-dt / 0.18f);
        for (int k = 0; k < PARAMS; k++) now[k] += (to[k] - now[k]) * rate(dt, 0.55f);
        swing += dt * now[2] * (0.5f + 1.6f * m.energy);
        for (int i = 0; i < lit.length; i++) {
            float v = m.at((i % BEAMS + 0.5f) / BEAMS * 0.9f);
            // The two sides answer each other from beat to beat.
            float mine = i / BEAMS % 2 == side ? 1f : 0.45f;
            float wanted = 0.22f + 0.55f * v + 0.6f * hit * mine;
            lit[i] += (wanted - lit[i]) * rate(dt, wanted > lit[i] ? 0.035f : 0.2f);
        }
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        lines.begin();
        float px = h / 1080f;
        float reach = (float) Math.hypot(w, h) * 1.05f;
        for (int k = 0; k < HEADS; k++) {
            float x = HEAD_X[k] * w;
            float y = TOP[k] ? h + 6 * px : -6 * px;
            float up = TOP[k] ? -1.5708f : 1.5708f;
            float inwards = (0.5f - HEAD_X[k]) * 2f * (TOP[k] ? 1 : -1);
            float sweep = now[1] * (float) Math.sin(swing + k * now[3]);
            float mix = TOP[k] ? 0.85f : k % 2 * 0.5f;
            float r = mix(m.color[0], m.color2[0], mix);
            float g = mix(m.color[1], m.color2[1], mix);
            float b = mix(m.color[2], m.color2[2], mix);
            for (int j = 0; j < BEAMS; j++) {
                float f = j / (float) (BEAMS - 1) - 0.5f;
                float a = up + inwards * now[4] + sweep + f * now[0] * (1f + 0.25f * hit)
                        + now[5] * f * f * (float) Math.sin(swing * 0.7f + k);
                float l = lit[k * BEAMS + j] * (TOP[k] ? 0.6f : 1f);
                lines.add(x, y, px * 1.6f, l * 1.1f, x + (float) Math.cos(a) * reach, y + (float) Math.sin(a) * reach,
                        px * (3.2f + 3f * m.bass), l * 0.32f, r, g, b);
            }
            lines.add(x - 14 * px, y, px * 5, 0.5f + 0.6f * hit, x + 14 * px, y, px * 5, 0.5f + 0.6f * hit, r, g, b);
        }
        lines.draw(w, h, lite ? 0.5f : 1f, true);
    }
}

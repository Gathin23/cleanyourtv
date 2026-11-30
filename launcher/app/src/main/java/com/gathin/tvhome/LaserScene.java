package com.gathin.tvhome;

import java.util.Random;

/**
 * visualizer_lasers: fans of laser beams from heads that stand along the edges, go round them, hang in the corners, circle
 * in the middle and more, moving in patterns that change with the beat. Kicks run out along the beams as a brighter
 * stretch. Beams dim and brighten with the spectrum, never all the way off, and all of it changes smoothly: no strobing.
 */
final class LaserScene extends Scene {
    private static final int HEADS = 6;
    private static final int BEAMS = 9;
    private static final int PIECES = 4;
    private static final int LAYOUTS = 8;
    private static final int PULSES = 3;
    private static final int BEATS_A_PATTERN = 10;
    private static final int PARAMS = 8;
    private static final float MOVE_S = 2.8f;
    /** Places and the ways they face, for the layouts that stand still: x and y of the screen, angle in quarter turns. */
    private static final float[][][] PLACES = {
            {{0.1f, 0f, 1f}, {0.37f, 0f, 1f}, {0.63f, 0f, 1f}, {0.9f, 0f, 1f}, {0.2f, 1f, 3f}, {0.8f, 1f, 3f}},
            {{0f, 0.15f, 0f}, {0f, 0.5f, 0f}, {0f, 0.85f, 0f}, {1f, 0.15f, 2f}, {1f, 0.5f, 2f}, {1f, 0.85f, 2f}},
            {{0f, 0f, 0.5f}, {1f, 0f, 1.5f}, {1f, 1f, 2.5f}, {0f, 1f, 3.5f}, {0.5f, 0f, 1f}, {0.5f, 1f, 3f}},
            {{0.08f, 1f, 3f}, {0.25f, 1f, 3f}, {0.42f, 1f, 3f}, {0.58f, 1f, 3f}, {0.75f, 1f, 3f}, {0.92f, 1f, 3f}},
    };
    private static final int ROUND = 4;
    private static final int STAR = 5;
    private static final int ORBIT = 6;
    private static final int FACING = 7;

    private final Random random;
    private final GlowLines lines = new GlowLines(HEADS * BEAMS * PIECES + HEADS);
    /** Fan width, sweep width, sweep speed, the heads' lag, lean to the middle, curl, how far beams are side by side, wave. */
    private final float[] now = {0.9f, 0.4f, 0.8f, 0.6f, 0.1f, 0f, 0f, 0f};
    private final float[] to = now.clone();
    private final float[] lit = new float[HEADS * BEAMS];
    private final float[] pulse = new float[PULSES];
    private final float[] pulseLight = new float[PULSES];
    private final float[] head = new float[4];
    private final float[] other = new float[4];
    private int nextPulse;
    private int beats;
    private int beatsFor = BEATS_A_PATTERN;
    private float since;
    private float swing;
    private float travel;
    private float hit;
    private int side;
    private int layout;
    private int nextLayout;
    private float move;
    private float layoutFor = 12f;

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
        layout = nextLayout = random.nextInt(LAYOUTS);
        move = 0f;
        layoutFor = lasting(random, 12f);
    }

    @Override float wipe() {
        return 0.45f;
    }

    private void pattern() {
        to[0] = 0.12f + random.nextFloat() * (random.nextInt(3) == 0 ? 2.2f : 1.1f);
        to[1] = random.nextFloat() * 0.9f;
        to[2] = 0.4f + random.nextFloat() * 1.3f;
        to[3] = random.nextInt(3) == 0 ? 0f : random.nextFloat() * 1.6f;
        to[4] = -0.2f + random.nextFloat() * 0.8f;
        to[5] = (random.nextFloat() - 0.5f) * 1.2f;
        // Now and then next to each other rather than from one point, and then hardly a fan.
        to[6] = random.nextInt(4) == 0 ? 0.12f + 0.2f * random.nextFloat() : 0f;
        if (to[6] > 0f) to[0] *= 0.15f;
        to[7] = random.nextInt(3) == 0 ? 0.25f + 0.35f * random.nextFloat() : 0f;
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
            pulse[nextPulse] = 0f;
            pulseLight[nextPulse] = 0.35f + 0.8f * m.strength;
            nextPulse = (nextPulse + 1) % PULSES;
            if (beats >= beatsFor && since > 2.5f) pattern();
        }
        if (since > (m.hurry ? 3f : 1.5f * beatsFor)) pattern();
        if (nextLayout != layout) {
            move += dt / MOVE_S * (m.hurry ? HURRY_MORPH : 1f);
            if (move >= 1f) {
                layout = nextLayout;
                move = 0f;
            }
        } else {
            layoutFor -= m.hurry ? dt * HURRY : dt;
            if (layoutFor <= 0 && (m.beat || layoutFor < -4f)) {
                nextLayout = (layout + 1 + (m.hurry ? 0 : random.nextInt(LAYOUTS - 1))) % LAYOUTS;
                layoutFor = lasting(random, 14f);
            }
        }
        hit *= (float) Math.exp(-dt / 0.18f);
        for (int k = 0; k < PULSES; k++) {
            pulse[k] += dt * 2.6f;
            pulseLight[k] *= (float) Math.exp(-dt / 0.5f);
        }
        for (int k = 0; k < PARAMS; k++) now[k] += (to[k] - now[k]) * rate(dt, 0.55f);
        swing += dt * now[2] * (0.5f + 1.6f * m.energy);
        travel += dt * (0.03f + 0.16f * m.energy + 0.1f * m.bass);
        for (int i = 0; i < lit.length; i++) {
            float v = m.at((i % BEAMS + 0.5f) / BEAMS * 0.9f);
            // The two halves answer each other from beat to beat.
            float mine = i / BEAMS % 2 == side ? 1f : 0.45f;
            float wanted = 0.22f + 0.55f * v + 0.5f * hit * mine;
            lit[i] += (wanted - lit[i]) * rate(dt, wanted > lit[i] ? 0.035f : 0.2f);
        }
    }

    /** Where a head is and which way it faces, in a layout: x, y in pixels, and the direction. */
    private void place(int which, int k, float w, float h, float[] out) {
        float x;
        float y;
        float a;
        if (which < PLACES.length) {
            float[] p = PLACES[which][k];
            x = p[0] * w;
            y = p[1] * h;
            a = p[2] * 1.5708f;
            // Corners look to the middle whatever the shape of the screen.
            if (which == 2 && k < 4) a = (float) Math.atan2(h / 2 - y, w / 2 - x);
        } else if (which == ROUND || which == FACING) {
            // Along the edge, all the way round; facing, as three pairs on opposite sides.
            float round = which == ROUND ? travel + k / (float) HEADS
                    : (k % 2) * 0.5f + travel * 0.7f + (k / 2 - 1) * 0.07f;
            float along = (round - (float) Math.floor(round)) * 2 * (w + h);
            if (along < w) {
                x = along;
                y = 0;
            } else if (along < w + h) {
                x = w;
                y = along - w;
            } else if (along < 2 * w + h) {
                x = 2 * w + h - along;
                y = h;
            } else {
                x = 0;
                y = 2 * (w + h) - along;
            }
            a = (float) Math.atan2(h / 2 - y, w / 2 - x);
        } else if (which == STAR) {
            a = travel * 3f + k * 6.2832f / HEADS;
            x = w / 2 + (float) Math.cos(a) * h * 0.03f;
            y = h / 2 + (float) Math.sin(a) * h * 0.03f;
        } else {
            // Two rings of three that turn against each other, one looking in and one out.
            boolean inner = k % 2 == 0;
            float round = travel * (inner ? 4f : -2.6f) + k * 6.2832f / HEADS;
            float far = inner ? 0.2f : 0.43f;
            x = w / 2 + (float) Math.cos(round) * h * far * 1.35f;
            y = h / 2 + (float) Math.sin(round) * h * far;
            a = round + (inner ? 0f : 3.1416f);
        }
        out[0] = x;
        out[1] = y;
        out[2] = (float) Math.cos(a);
        out[3] = (float) Math.sin(a);
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        lines.begin();
        float px = h / 1080f;
        float reach = (float) Math.hypot(w, h) * 1.05f;
        float turn = ease(move);
        for (int k = 0; k < HEADS; k++) {
            place(layout, k, w, h, head);
            if (nextLayout != layout) {
                place(nextLayout, k, w, h, other);
                for (int c = 0; c < 4; c++) head[c] = mix(head[c], other[c], turn);
                // Two that face opposite ways meet at nothing: to the one side then.
                if (Math.hypot(head[2], head[3]) < 0.05) head[2] = 0.05f;
            }
            float x = head[0];
            float y = head[1];
            float aim = (float) Math.atan2(head[3], head[2]);
            float middle = (float) Math.atan2(h / 2f - y, w / 2f - x) - aim;
            middle -= 6.2832f * Math.round(middle / 6.2832f);
            // In the middle itself there is no way to lean.
            float lean = middle * now[4] * ease((float) Math.hypot(w / 2f - x, h / 2f - y) / (h * 0.45f) - 0.2f);
            float sweep = now[1] * (float) Math.sin(swing + k * now[3]);
            float mix = k % 3 * 0.5f;
            float r = mix(m.color[0], m.color2[0], mix);
            float g = mix(m.color[1], m.color2[1], mix);
            float b = mix(m.color[2], m.color2[2], mix);
            float sideX = -(float) Math.sin(aim);
            float sideY = (float) Math.cos(aim);
            for (int j = 0; j < BEAMS; j++) {
                float f = j / (float) (BEAMS - 1) - 0.5f;
                float a = aim + lean + sweep + f * now[0] * (1f + 0.25f * hit)
                        + now[5] * f * f * (float) Math.sin(swing * 0.7f + k)
                        + now[7] * 0.4f * (float) Math.sin(swing * 2.2f + j * 0.8f + k);
                float l = lit[k * BEAMS + j] * 0.85f;
                float off = f * now[6] * h;
                float x0 = x + sideX * off;
                float y0 = y + sideY * off;
                float dx = (float) Math.cos(a) * reach;
                float dy = (float) Math.sin(a) * reach;
                float lightA = along(0f) * l;
                float wideA = px * 1.6f;
                for (int p = 1; p <= PIECES; p++) {
                    // Short pieces near the head, where there is more to see.
                    float q = p / (float) PIECES;
                    float t0 = (p - 1f) / PIECES * ((p - 1f) / PIECES * 0.5f + 0.5f);
                    float t1 = q * (q * 0.5f + 0.5f);
                    float lightB = along(t1) * l;
                    float wideB = px * mix(1.6f, 3.2f + 3f * m.bass, t1);
                    lines.add(x0 + dx * t0, y0 + dy * t0, wideA, lightA, x0 + dx * t1, y0 + dy * t1, wideB, lightB, r, g, b);
                    lightA = lightB;
                    wideA = wideB;
                }
            }
            lines.add(x - sideX * 12 * px, y - sideY * 12 * px, px * 5, 0.45f + 0.55f * hit,
                    x + sideX * 12 * px, y + sideY * 12 * px, px * 5, 0.45f + 0.55f * hit, r, g, b);
        }
        lines.draw(w, h, lite ? 0.4f : 0.8f, true);
    }

    /** How bright a beam is this far along it, with the kicks that are running out. */
    private float along(float t) {
        float l = mix(1.0f, 0.3f, t);
        for (int k = 0; k < PULSES; k++) {
            float d = (t - pulse[k]) / 0.16f;
            l += pulseLight[k] * (float) Math.exp(-d * d);
        }
        return l;
    }
}

package com.gathin.tvhome;

import java.util.Random;

/** visualizer_wormhole: flying through a bending tunnel of glowing rings and rails whose walls follow the spectrum. */
final class WormholeScene extends Scene {
    private static final int RINGS = 26;
    private static final int SIDES = 60;
    private static final int RAILS = 12;
    private static final int STARS = 70;
    private static final int PULSES = 4;
    private static final float GAP = 0.8f;

    private final Random random;
    private final GlowLines lines = new GlowLines(RINGS * SIDES + RINGS * RAILS + STARS);
    private final float[] starAngle = new float[STARS];
    private final float[] starRadius = new float[STARS];
    private final float[] starAt = new float[STARS];
    private final float[] pulse = new float[PULSES];
    private final float[] pulseLight = new float[PULSES];
    private final float[] wall = new float[SIDES];
    private final float[][] ring = new float[2][SIDES * 2];
    private int nextPulse;
    private float at;
    private float speed = 3f;
    private float roll;
    private float square = 2f;
    private float squareTo = 2f;
    private float squareFor;

    WormholeScene(Random random) {
        this.random = random;
        for (int i = 0; i < STARS; i++) star(i, random.nextFloat() * 22f);
    }

    private void star(int i, float z) {
        starAngle[i] = random.nextFloat() * 6.2832f;
        starRadius[i] = 0.15f + random.nextFloat() * 0.8f;
        starAt[i] = z;
    }

    @Override void init(int width, int height) {
        lines.init();
    }

    @Override void release() {
        lines.release();
    }

    @Override void restart() {
        at = random.nextFloat() * 1000f;
    }

    @Override void update(Music m, float dt) {
        float wanted = 2.2f + 9f * m.energy + 6f * m.bass;
        speed += (wanted - speed) * rate(dt, wanted > speed ? 0.12f : 0.5f);
        at += speed * dt;
        roll += dt * (0.06f + 0.3f * m.energy);
        squareFor -= m.hurry ? dt * HURRY : dt;
        if (squareFor <= 0) {
            squareFor = 8f + random.nextFloat() * 8f;
            squareTo = random.nextInt(3) == 0 ? 2f : 2f + random.nextFloat() * 5f;
        }
        square += (squareTo - square) * rate(dt, 2.5f);
        if (m.beat) {
            pulse[nextPulse] = RINGS * GAP;
            pulseLight[nextPulse] = 0.5f + 1.3f * m.strength;
            nextPulse = (nextPulse + 1) % PULSES;
        }
        for (int i = 0; i < PULSES; i++) pulse[i] -= dt * (26f + speed);
        for (int i = 0; i < STARS; i++) {
            starAt[i] -= dt * speed * 1.4f;
            if (starAt[i] < 0.3f) star(i, 20f + random.nextFloat() * 3f);
        }
        for (int s = 0; s < SIDES; s++) {
            // Over a few neighbours, so the wall is bent rather than dented, and the same at the end as at the start.
            float v = 0;
            for (int d = -2; d <= 2; d++) {
                float place = Math.abs(Math.floorMod(s + d, SIDES) * 2 - SIDES) / (float) SIDES;
                v += m.at(0.02f + 0.85f * place) * (3 - Math.abs(d)) / 9f;
            }
            wall[s] += (v - wall[s]) * rate(dt, v > wall[s] ? 0.04f : 0.22f);
        }
    }

    private static float bendX(float s) {
        return 1.5f * (float) Math.sin(s * 0.19f) + 0.7f * (float) Math.sin(s * 0.43f + 1f);
    }

    private static float bendY(float s) {
        return 1.0f * (float) Math.sin(s * 0.26f + 2f) + 0.5f * (float) Math.cos(s * 0.39f);
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        lines.begin();
        float bx = bendX(at);
        float by = bendY(at);
        float dx = (bendX(at + 0.5f) - bendX(at - 0.5f));
        float dy = (bendY(at + 0.5f) - bendY(at - 0.5f));
        float scale = h * 0.62f;
        float px = h / 1080f;
        int first = (int) Math.floor(at / GAP) + 1;
        boolean has = false;
        float lastLight = 0;
        float lastHalf = 0;
        int sides = lite ? SIDES / 2 : SIDES;
        int step = SIDES / sides;
        for (int k = RINGS - 1; k >= 0; k--) {
            int number = first + k;
            float s = number * GAP;
            float z = s - at;
            if (z < 0.12f) continue;
            float cx = bendX(s) - bx - dx * z;
            float cy = bendY(s) - by - dy * z;
            float light = (float) Math.exp(-z * 0.13f) * ease((z - 0.12f) / 0.9f) * ease((RINGS * GAP - z) / 4f);
            float glow = 0;
            for (int i = 0; i < PULSES; i++) {
                float d = (z - pulse[i]) / 0.9f;
                glow += pulseLight[i] * (float) Math.exp(-d * d);
            }
            float half = Math.min(9f * px, (1.1f + 1.2f * m.bass) * px * 2.4f / (0.35f + z * 0.5f)) * (1f + 0.6f * glow);
            float hue = 0.5f + 0.5f * (float) Math.sin(s * 0.3f);
            float r = mix(m.color[0], m.color2[0], hue);
            float g = mix(m.color[1], m.color2[1], hue);
            float b = mix(m.color[2], m.color2[2], hue);
            float strong = (number % 4 == 0 ? 0.95f : 0.5f) * light * (1f + 1.2f * glow) + light * 0.25f * m.bass;
            float twist = roll + s * 0.11f;
            float[] now = ring[k % 2];
            for (int i = 0; i < sides; i++) {
                int side = i * step;
                float a = 6.2832f * side / SIDES;
                float ca = (float) Math.cos(a);
                float sa = (float) Math.sin(a);
                float shape = (float) Math.pow(Math.pow(Math.abs(ca), square) + Math.pow(Math.abs(sa), square), -1 / square);
                float radius = 1.15f * shape * (1f + 0.1f * m.bass) - 0.5f * wall[side] * (0.5f + 0.5f * (float) Math.sin(s * 0.9f));
                float c = (float) Math.cos(a + twist) * radius;
                float q = (float) Math.sin(a + twist) * radius;
                now[i * 2] = w / 2f + (cx + c) / z * scale;
                now[i * 2 + 1] = h / 2f + (cy + q) / z * scale;
            }
            for (int i = 0; i < sides; i++) {
                int j = (i + 1) % sides;
                lines.add(now[i * 2], now[i * 2 + 1], half, strong, now[j * 2], now[j * 2 + 1], half, strong, r, g, b);
            }
            if (has) {
                float[] before = ring[(k + 1) % 2];
                for (int i = 0; i < RAILS; i++) {
                    int v = i * sides / RAILS;
                    lines.add(before[v * 2], before[v * 2 + 1], lastHalf * 0.6f, lastLight * 0.4f,
                            now[v * 2], now[v * 2 + 1], half * 0.6f, strong * 0.4f, r, g, b);
                }
            }
            has = true;
            lastLight = strong;
            lastHalf = half;
        }
        for (int i = 0; i < STARS; i++) {
            float z = starAt[i];
            float tail = z + 0.15f + speed * 0.05f;
            float light = 0.8f * ease((z - 0.3f) / 1.5f) * (float) Math.exp(-z * 0.12f) * (0.4f + 0.6f * m.energy);
            float x = (float) Math.cos(starAngle[i] + roll) * starRadius[i];
            float y = (float) Math.sin(starAngle[i] + roll) * starRadius[i];
            float cx = bendX(at + z) - bx - dx * z;
            float cy = bendY(at + z) - by - dy * z;
            float tx = bendX(at + tail) - bx - dx * tail;
            float ty = bendY(at + tail) - by - dy * tail;
            lines.add(w / 2f + (cx + x) / z * scale, h / 2f + (cy + y) / z * scale, px * 1.6f, light,
                    w / 2f + (tx + x) / tail * scale, h / 2f + (ty + y) / tail * scale, px * 0.6f, 0f, 0.8f, 0.85f, 0.95f);
        }
        lines.draw(w, h, 0.8f, false);
    }
}

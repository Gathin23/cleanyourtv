package com.gathin.tvhome;

import java.util.Random;

/**
 * visualizer_waves: the sound as a set of lines that is one thing after another: mountain ridges rolling away, strings
 * that swing like an aurora, rings spreading out, a globe, a twisting ribbon, the echoing waveform itself and a flower.
 * Every line is the same points, so each bends into the next. Beats run through the lines from first to last.
 */
final class WavesScene extends Scene {
    private static final int LINES = 27;
    private static final int POINTS = 89;
    private static final int MODES = 7;
    private static final int FLOWER = 6;
    private static final int BINS = 160;
    private static final float BEND_S = 3.5f;
    private static final float ROWS_A_SECOND = 15f;

    private final Random random;
    private final GlowLines lines = new GlowLines(LINES * (POINTS - 1));
    /** The spectrum of the last moments, the newest first in a ring. */
    private final float[][] past = new float[LINES + 2][POINTS];
    private final float[] live = new float[POINTS];
    private final float[] fresh = new float[POINTS];
    private final float[][] pastSound = new float[LINES + 2][POINTS];
    private final float[] sound = new float[POINTS];
    private static final int KICKS = 4;
    private final float[] kickAt = new float[KICKS];
    private final float[] kick = new float[KICKS];
    private final float[] kicked = new float[LINES];
    private int nextKick;
    /** The loudest the spectrum has been lately, to measure it against. */
    private float loudest = 0.2f;
    private int petals = 5;
    private float zoom = 1f;
    private final float[] swing = new float[LINES];
    private final float[] phase = new float[LINES];
    private final float[] at = new float[6];
    private final float[] x = new float[POINTS];
    private final float[] y = new float[POINTS];
    private final float[] light = new float[POINTS];
    private final float[] horizon = new float[BINS];
    private int newest;
    private float row;
    private int mode;
    private int next;
    private float bend;
    private float modeFor = 8f;
    private float time;
    private float turn;

    WavesScene(Random random) {
        this.random = random;
        for (int i = 0; i < LINES; i++) phase[i] = random.nextFloat() * 6.28f;
    }

    @Override void init(int width, int height) {
        lines.init();
    }

    @Override void release() {
        lines.release();
    }

    @Override void restart() {
        mode = next = random.nextInt(MODES);
        bend = 0;
        modeFor = 7f + random.nextFloat() * 5f;
    }

    @Override float wipe() {
        return 0.55f;
    }

    @Override void update(Music m, float dt) {
        if (next != mode) {
            bend += dt / BEND_S * (m.hurry ? HURRY_MORPH : 1f);
            if (bend >= 1f) {
                mode = next;
                bend = 0;
            }
        } else {
            modeFor -= m.hurry ? dt * HURRY : dt;
            if (modeFor <= 0 && (m.beat || modeFor < -4f)) {
                next = (mode + 1 + (m.hurry ? 0 : random.nextInt(MODES - 1))) % MODES;
                modeFor = 7f + random.nextFloat() * 6f;
                if (next == FLOWER) petals = 3 + random.nextInt(5);
            }
        }
        time += dt * (0.4f + 1.4f * m.energy);
        turn += dt * (0.03f + 0.15f * m.energy);
        for (int i = 0; i < POINTS; i++) {
            // The bass a quarter in from either side, so the end meets the start when the line is a ring.
            float place = (float) Math.abs(Math.cos(2 * Math.PI * i / (POINTS - 1)));
            fresh[i] = m.at(place * 0.85f) * (1f - 0.3f * place);
        }
        // Rounded: the spectrum has fewer steps than the line has points.
        for (int pass = 0; pass < 2; pass++) {
            float first = fresh[0];
            float before = fresh[POINTS - 2];
            for (int i = 0; i < POINTS; i++) {
                float after = i == POINTS - 1 ? fresh[1] : fresh[i + 1];
                float here = i == POINTS - 1 ? first : fresh[i];
                fresh[i] = 0.25f * before + 0.5f * here + 0.25f * after;
                before = here;
            }
            fresh[POINTS - 1] = fresh[0];
        }
        float max = 0.05f;
        for (int i = 0; i < POINTS; i++) max = Math.max(max, fresh[i]);
        loudest = Math.max(max, loudest * (float) Math.exp(-dt / 5f));
        for (int i = 0; i < POINTS; i++) {
            // Against the loudest lately, with the quiet pushed down: a full swing in any music.
            float v = fresh[i] / loudest;
            float place = (float) Math.abs(Math.cos(2 * Math.PI * i / (POINTS - 1)));
            v = (float) Math.pow(v, 1.5) + 0.45f * m.bass * (1f - place) * (1f - place);
            live[i] += (v - live[i]) * rate(dt, v > live[i] ? 0.03f : 0.13f);
            int j = i * (m.wave.length - 8) / POINTS + 2;
            float w = (m.wave[j - 2] + 2 * m.wave[j - 1] + 3 * m.wave[j] + 2 * m.wave[j + 1] + m.wave[j + 2]) / 9f;
            sound[i] += (w - sound[i]) * rate(dt, 0.03f);
        }
        if (m.beat) {
            kickAt[nextKick] = -2f;
            kick[nextKick] = 0.35f + 0.65f * m.strength;
            nextKick = (nextKick + 1) % KICKS;
        }
        java.util.Arrays.fill(kicked, 0f);
        for (int k = 0; k < KICKS; k++) {
            kickAt[k] += dt * 48f;
            kick[k] *= (float) Math.exp(-dt / 0.7f);
            for (int l = 0; l < LINES; l++) {
                float d = (l - kickAt[k]) / 2.6f;
                kicked[l] += kick[k] * (float) Math.exp(-d * d);
            }
        }
        float out = 1f + 0.07f * m.bass;
        zoom += (out - zoom) * rate(dt, out > zoom ? 0.03f : 0.15f);
        for (int l = 0; l < LINES; l++) {
            float v = m.at(l / (float) LINES * 0.9f);
            swing[l] += (v - swing[l]) * rate(dt, v > swing[l] ? 0.06f : 0.35f);
            phase[l] += dt * (0.5f + 0.08f * l + 3.2f * swing[l]);
        }
        row += dt * ROWS_A_SECOND * (0.6f + 0.8f * m.energy);
        while (row >= 1f) {
            row -= 1f;
            newest = (newest + past.length - 1) % past.length;
            System.arraycopy(live, 0, past[newest], 0, POINTS);
            System.arraycopy(sound, 0, pastSound[newest], 0, POINTS);
        }
    }

    /** The spectrum this many rows ago, between rows too, so nothing jumps. */
    private float ago(float rows, int point) {
        return between(past, rows, point);
    }

    private float between(float[][] rowsOf, float rows, int point) {
        int i = Math.max(0, Math.min(past.length - 2, (int) rows));
        float a = rowsOf[(newest + i) % past.length][point];
        float b = rowsOf[(newest + i + 1) % past.length][point];
        return a + (b - a) * Math.max(0f, Math.min(1f, rows - i));
    }

    /** x, y and light of a point of a line in a mode, into at from o on. */
    private void place(int which, int line, int point, int w, int h, int o) {
        float u = point / (float) (POINTS - 1);
        float t = line / (float) (LINES - 1);
        float k = kicked[line];
        float window = (float) Math.sin(Math.PI * u);
        float flow = (line + row) / LINES;
        switch (which) {
            case 0: {
                float near = 1f / (1f + 2.4f * flow);
                at[o] = w / 2f + (u - 0.5f) * w * 1.5f * near;
                at[o + 1] = h * (0.06f + 0.95f * (1f - near)) + (ago(line + row, point) * 0.42f + 0.10f * k) * window * h * near;
                at[o + 2] = (1f - flow) * (0.3f + 0.7f * window) + 0.35f * k * window;
                break;
            }
            case 1: {
                float apart = (line - LINES / 2f) * h * 0.016f * (0.5f + 0.5f * (float) Math.sin(time * 0.4f));
                float reach = h * (0.03f + 0.42f * swing[line] + 0.16f * k);
                float waves = 1.1f + 0.09f * line + 0.5f * (float) Math.sin(time * 0.21f);
                at[o] = u * w;
                at[o + 1] = h / 2f + apart * (0.35f + 0.65f * window)
                        + window * reach * (float) Math.sin(u * waves * 6.2832f + phase[line])
                        + window * h * 0.07f * (float) Math.sin(u * 3f + time * 0.9f);
                at[o + 2] = (0.2f + 0.9f * swing[line] + 0.6f * k) * (0.15f + 0.85f * window);
                break;
            }
            case 2: {
                // Closed, as the spectrum ends where it starts.
                double a = u * 2 * Math.PI + turn + flow * (0.9f + 0.8f * Math.sin(time * 0.25f));
                float radius = h * (0.05f + 0.72f * flow * flow + 0.1f * flow) + (ago(line + row, point) * 0.3f * (0.35f + flow) + 0.06f * k) * h;
                at[o] = w / 2f + (float) Math.cos(a) * radius * 1.15f;
                at[o + 1] = h / 2f + (float) Math.sin(a) * radius;
                at[o + 2] = (float) Math.pow(1f - flow, 0.7f) * ease(flow * 8f) * (0.35f + 0.8f * ago(line + row, point)) + 0.5f * k * (1f - flow);
                break;
            }
            case 3: {
                float lat = (t - 0.5f) * 3.0f;
                float lon = u * 6.2832f;
                float r = 0.62f + 0.42f * ago(Math.abs(line - LINES / 2) * 0.9f, point) + 0.12f * k;
                float x3 = (float) (Math.cos(lat) * Math.cos(lon)) * r;
                float y3 = (float) Math.sin(lat) * r;
                float z3 = (float) (Math.cos(lat) * Math.sin(lon)) * r;
                turned(x3, y3, z3, turn * 3f, 0.5f + 0.4f * (float) Math.sin(time * 0.3f), w, h, 0.62f, o);
                at[o + 2] = (0.3f + 0.7f * at[o + 2]) * (0.35f + 0.8f * live[point]) + 0.5f * k;
                break;
            }
            case 4: {
                float a = u * (5f + 2f * (float) Math.sin(time * 0.3f)) + t * 3.1416f + time * 1.4f;
                float r = (0.10f + 0.34f * ago(Math.abs(point - POINTS / 2) * 0.35f, point) + 0.12f * k) * (0.35f + 0.65f * window) * (0.5f + 0.5f * t);
                turned((u - 0.5f) * 2.3f, (float) Math.cos(a) * r, (float) Math.sin(a) * r, 0.35f * (float) Math.sin(time * 0.4f),
                        0.3f * (float) Math.sin(time * 0.27f), w, h, 0.85f, o);
                at[o + 2] = (0.25f + 0.75f * at[o + 2]) * (0.3f + 0.7f * window) + 0.4f * k;
                break;
            }
            case 5: {
                // The waveform, echoing out from the first line.
                float echo = between(pastSound, (line + row) * 0.6f, point);
                float first = line == 0 ? sound[point] : echo;
                at[o] = u * w;
                at[o + 1] = h / 2f + (t - 0.5f) * h * (0.15f + 0.45f * (0.5f + 0.5f * (float) Math.sin(time * 0.35f)))
                        + first * h * (0.2f + 0.1f * k) * (0.2f + 0.8f * window);
                at[o + 2] = (1f - 0.75f * t) * (0.4f + 1.2f * Math.abs(first)) + 0.4f * k;
                break;
            }
            default: {
                double a = u * 2 * Math.PI + turn * 1.5 + t * 0.9 * Math.sin(time * 0.3);
                float petal = (float) Math.sin(u * 2 * Math.PI * petals + time * 1.1f + t * 2.5f);
                float radius = h * (0.04f + 0.5f * t) * (1f + petal * (0.15f + 0.55f * swing[line]))
                        + h * (0.16f * ago(line * 0.5f, point) + 0.07f * k) * (0.3f + 0.7f * t);
                at[o] = w / 2f + (float) Math.cos(a) * radius * 1.1f;
                at[o + 1] = h / 2f + (float) Math.sin(a) * radius;
                at[o + 2] = (0.35f + 0.6f * swing[line]) * (0.6f + 0.4f * petal) + 0.55f * k;
                break;
            }
        }
    }

    /** A point of a 3D shape about as big as 1, turned round the upright and tipped; its light is how near it is, 0 to 1. */
    private void turned(float x3, float y3, float z3, float round, float tip, int w, int h, float size, int o) {
        float c = (float) Math.cos(round);
        float sn = (float) Math.sin(round);
        float x2 = x3 * c + z3 * sn;
        float z2 = -x3 * sn + z3 * c;
        float ct = (float) Math.cos(tip);
        float st = (float) Math.sin(tip);
        float y2 = y3 * ct - z2 * st;
        float z1 = y3 * st + z2 * ct;
        float near = 2.6f / (2.6f - z1);
        at[o] = w / 2f + x2 * near * size * h;
        at[o + 1] = h / 2f + y2 * near * size * h;
        at[o + 2] = Math.max(0f, Math.min(1f, 0.5f + 0.6f * z1));
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        lines.begin();
        java.util.Arrays.fill(horizon, -1f);
        float b = ease(bend);
        float ridges = (mode == 0 ? 1f - b : 0f) + (next == 0 && next != mode ? b : 0f);
        if (mode == 0 && next == mode) ridges = 1f;
        float px = h / 1080f;
        for (int l = 0; l < LINES; l++) {
            for (int p = 0; p < POINTS; p++) {
                place(mode, l, p, w, h, 0);
                if (next != mode) {
                    place(next, l, p, w, h, 3);
                    for (int k = 0; k < 3; k++) at[k] = mix(at[k], at[k + 3], b);
                }
                x[p] = w / 2f + (at[0] - w / 2f) * zoom;
                y[p] = h / 2f + (at[1] - h / 2f) * zoom;
                light[p] = at[2];
                // Behind a nearer ridge: the front lines come first.
                int bin = (int) (x[p] / w * BINS);
                if (ridges > 0 && bin >= 0 && bin < BINS && y[p] < horizon[bin]) light[p] *= 1f - ridges;
            }
            if (ridges > 0) {
                for (int p = 0; p < POINTS - 1; p++) {
                    int from = (int) Math.max(0, x[p] / w * BINS);
                    int to = (int) Math.min(BINS - 1, x[p + 1] / w * BINS);
                    for (int bin = from; bin <= to; bin++) {
                        float f = x[p + 1] == x[p] ? 0 : Math.max(0f, Math.min(1f, ((bin + 0.5f) / BINS * w - x[p]) / (x[p + 1] - x[p])));
                        horizon[bin] = Math.max(horizon[bin], mix(y[p], y[p + 1], f));
                    }
                }
            }
            float t = l / (float) (LINES - 1);
            float r = mix(m.color[0], m.color2[0], t);
            float g = mix(m.color[1], m.color2[1], t);
            float bl = mix(m.color[2], m.color2[2], t);
            float half = px * (1.2f + 1.2f * m.bass * (1f - t) + 1.6f * Math.min(1f, kicked[l])) * (1.4f - 0.8f * t);
            for (int p = 0; p < POINTS - 1; p++) {
                lines.add(x[p], y[p], half, light[p], x[p + 1], y[p + 1], half, light[p + 1], r, g, bl);
            }
        }
        lines.draw(w, h, lite ? 0.4f : 0.9f, false);
    }
}

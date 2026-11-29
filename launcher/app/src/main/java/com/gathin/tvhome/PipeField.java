package com.gathin.tvhome;

import java.util.Random;

/**
 * Pipes that roam freely through space: straight runs and round bends in any direction, off the edges of the picture
 * and back. How many are out and how fast each one goes follows the music. Centre lines and frames only, no GL.
 */
final class PipeField {
    static final int PIPES = 6;
    static final int SAMPLES = 130;
    /** Distance between two samples. */
    static final float SPACING = 0.17f;
    /** Radians of bend per unit of length. */
    private static final float BEND = 1.1f;
    /** Beyond this from the middle a pipe turns back, so there is always something to see. */
    static final float FAR_X = 9.5f;
    static final float FAR_Y = 5.2f;
    static final float FAR_Z = 5.5f;

    static final class Pipe {
        /** Newest sample first, in a ring: position, direction, and a side square to it, three floats each. */
        final float[] samples = new float[SAMPLES * 9];
        private int first;
        int count;
        /** The tip, ahead of the newest sample, in the same layout. */
        final float[] tip = new float[9];
        private final float[] target = new float[3];
        private float straight;
        private float since;
        private boolean returning;
        /** 0 to 1, grown in when the music asks for this many pipes and out when it does not. */
        float visible;

        /** Offset of the sample this many back from the newest. */
        int offset(int back) {
            return (first + back) % SAMPLES * 9;
        }

        /** Length from the newest sample to the tip. */
        float lead() {
            return since;
        }
    }

    final Pipe[] pipes = new Pipe[PIPES];
    private final Random random;
    private final float[] peak = new float[PIPES];
    private final float[] drive = new float[PIPES];
    private float busy;

    PipeField(Random random) {
        this.random = random;
        for (int i = 0; i < PIPES; i++) pipes[i] = new Pipe();
    }

    /** bands as AudioCapture gives them: every pipe listens to its own part of the spectrum. */
    void update(float dt, float[] bands, float energy) {
        busy += (energy - busy) * (1f - (float) Math.exp(-dt / 1.2f));
        int wanted = wanted(busy);
        int each = bands.length / PIPES;
        for (int i = 0; i < PIPES; i++) {
            float sum = 0;
            for (int b = i * each; b < (i + 1) * each; b++) sum += bands[b] * bands[b] * bands[b];
            sum /= each;
            peak[i] = Math.max(peak[i] * (float) Math.exp(-dt / 8f), Math.max(sum, 0.02f));
            float now = sum / peak[i];
            drive[i] += (now - drive[i]) * (1f - (float) Math.exp(-dt / (now > drive[i] ? 0.06f : 0.3f)));
            Pipe p = pipes[i];
            boolean on = i < wanted;
            if (p.count == 0 && on) start(p);
            p.visible = Math.max(0f, Math.min(1f, p.visible + (on ? dt / 0.8f : -dt / 1.2f)));
            if (p.visible <= 0f) p.count = 0;
            if (p.count > 0) go(p, dt * speed(i));
        }
    }

    /** One pipe in a whisper, all of them when it is busy. */
    static int wanted(float energy) {
        return Math.max(1, Math.min(PIPES, 1 + Math.round((energy - 0.2f) * 7f)));
    }

    /** Units a second. */
    float speed(int pipe) {
        return 0.8f + 8f * drive[pipe] * drive[pipe];
    }

    private void start(Pipe p) {
        p.tip[0] = (random.nextFloat() - 0.5f) * FAR_X;
        p.tip[1] = (random.nextFloat() - 0.5f) * FAR_Y;
        p.tip[2] = (random.nextFloat() - 0.5f) * FAR_Z;
        direction(p.tip, 3);
        // Any side square to the direction will do.
        int least = Math.abs(p.tip[3]) < 0.5f ? 0 : 1;
        p.tip[6] = least == 0 ? 1 : 0;
        p.tip[7] = least == 1 ? 1 : 0;
        p.tip[8] = 0;
        square(p.tip);
        System.arraycopy(p.tip, 3, p.target, 0, 3);
        p.straight = 1f;
        p.since = 0f;
        p.returning = false;
        p.first = 0;
        p.count = 1;
        System.arraycopy(p.tip, 0, p.samples, 0, 9);
    }

    private void go(Pipe p, float by) {
        while (by > 0) {
            float step = Math.min(by, SPACING - p.since);
            steer(p, step);
            for (int k = 0; k < 3; k++) p.tip[k] += p.tip[3 + k] * step;
            p.since += step;
            by -= step;
            if (p.since >= SPACING - 1e-5f) {
                p.since = 0f;
                p.first = (p.first + SAMPLES - 1) % SAMPLES;
                p.count = Math.min(SAMPLES, p.count + 1);
                System.arraycopy(p.tip, 0, p.samples, p.offset(0), 9);
            }
        }
    }

    private void steer(Pipe p, float step) {
        float[] t = p.tip;
        boolean outside = Math.abs(t[0]) > FAR_X || Math.abs(t[1]) > FAR_Y || Math.abs(t[2]) > FAR_Z;
        if (outside && !p.returning) {
            p.returning = true;
            p.target[0] = (random.nextFloat() - 0.5f) * FAR_X - t[0];
            p.target[1] = (random.nextFloat() - 0.5f) * FAR_Y - t[1];
            p.target[2] = (random.nextFloat() - 0.5f) * FAR_Z - t[2];
            normalize(p.target, 0);
        } else if (!outside) {
            p.returning = false;
        }
        float dot = t[3] * p.target[0] + t[4] * p.target[1] + t[5] * p.target[2];
        float left = (float) Math.acos(Math.max(-1f, Math.min(1f, dot)));
        if (left < 0.02f) {
            p.straight -= step;
            if (p.straight > 0 || p.returning) return;
            p.straight = 0.4f + random.nextFloat() * random.nextFloat() * 5f;
            turn(p);
            return;
        }
        float x = p.target[0] - t[3] * dot;
        float y = p.target[1] - t[4] * dot;
        float z = p.target[2] - t[5] * dot;
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length < 1e-4f) {
            // Straight back: bend to the side first.
            x = t[6];
            y = t[7];
            z = t[8];
            length = 1f;
        }
        float a = Math.min(left, step * BEND);
        float cos = (float) Math.cos(a);
        float sin = (float) Math.sin(a) / length;
        t[3] = t[3] * cos + x * sin;
        t[4] = t[4] * cos + y * sin;
        t[5] = t[5] * cos + z * sin;
        normalize(t, 3);
        square(t);
    }

    /** A new way to go, 35 to 130 degrees off the present one. */
    private void turn(Pipe p) {
        float[] t = p.tip;
        for (int attempt = 0; attempt < 12; attempt++) {
            direction(p.target, 0);
            float dot = t[3] * p.target[0] + t[4] * p.target[1] + t[5] * p.target[2];
            if (dot < 0.82f && dot > -0.65f) return;
        }
        System.arraycopy(t, 6, p.target, 0, 3);
    }

    private void direction(float[] out, int o) {
        float z = random.nextFloat() * 2 - 1;
        double a = random.nextFloat() * 2 * Math.PI;
        float r = (float) Math.sqrt(1 - z * z);
        out[o] = (float) Math.cos(a) * r;
        out[o + 1] = (float) Math.sin(a) * r;
        out[o + 2] = z;
    }

    /** Takes the part along the direction out of the side, so the tube does not twist as it bends. */
    private static void square(float[] t) {
        float dot = t[3] * t[6] + t[4] * t[7] + t[5] * t[8];
        for (int k = 0; k < 3; k++) t[6 + k] -= t[3 + k] * dot;
        normalize(t, 6);
    }

    private static void normalize(float[] v, int o) {
        float l = (float) Math.sqrt(v[o] * v[o] + v[o + 1] * v[o + 1] + v[o + 2] * v[o + 2]);
        if (l < 1e-6f) l = 1f;
        for (int k = o; k < o + 3; k++) v[k] /= l;
    }
}

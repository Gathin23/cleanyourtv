package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Random;

/**
 * Points in space that link to those near them. Busier music grows more of them, each out of one that is there; a beat
 * starts a signal at one point that runs along the links, and a strong one a bolt from there to the far end. No GL.
 */
final class Network {
    static final int MAX = 84;
    static final float REACH = 0.66f;
    static final int SIGNALS = 3;
    private static final float APART = 0.2f;
    private static final int LEAST = 24;

    final float[] pos = new float[MAX * 3];
    private final float[] speed = new float[MAX * 3];
    /** 0 to 1: how far a point has grown. */
    final float[] grown = new float[MAX];
    private final boolean[] alive = new boolean[MAX];
    /** How lit a point is by the signals passing. */
    final float[] heat = new float[MAX];
    private final int[][] far = new int[SIGNALS][MAX];
    private final float[] age = new float[SIGNALS];
    private final float[] power = new float[SIGNALS];
    /** The points of the last bolt, and how bright it still is. */
    final int[] bolt = new int[MAX];
    int boltLength;
    float boltLight;
    private final int[] queue = new int[MAX];
    private final int[] parent = new int[MAX];
    private final Random random;
    private int nextSignal;
    private float busy = 0.3f;
    private float time;
    private float form;

    Network(Random random) {
        this.random = random;
        for (int i = 0; i < LEAST; i++) {
            alive[i] = true;
            grown[i] = 1f;
            for (int k = 0; k < 3; k++) pos[i * 3 + k] = (random.nextFloat() - 0.5f) * 1.6f;
        }
        Arrays.fill(power, 0f);
        Arrays.fill(age, 99f);
    }

    int count() {
        int n = 0;
        for (boolean a : alive) if (a) n++;
        return n;
    }

    void update(float dt, float energy, float bass, boolean beat, float strength) {
        time += dt * (0.4f + 0.9f * energy);
        form += dt * 0.07f;
        busy += (energy - busy) * (1f - (float) Math.exp(-dt / 2.5f));
        int wanted = LEAST + Math.round((MAX - LEAST) * Math.min(1f, Math.max(0f, busy * 1.35f - 0.1f)));
        int have = count();
        // One at a time, so it is seen to grow.
        if (have < wanted && random.nextFloat() < dt * 14f) grow();
        else if (have > wanted && random.nextFloat() < dt * 6f) wither();
        if (beat) signal(strength);
        move(dt, bass);
        for (int s = 0; s < SIGNALS; s++) age[s] += dt;
        boltLight *= (float) Math.exp(-dt / 0.16f);
        for (int i = 0; i < MAX; i++) {
            grown[i] = Math.max(0f, Math.min(1f, grown[i] + (alive[i] ? dt / 0.6f : -dt / 0.8f)));
            float h = 0;
            for (int s = 0; s < SIGNALS; s++) {
                if (far[s][i] < 0) continue;
                float d = far[s][i] - age[s] * 13f;
                h += power[s] * (float) Math.exp(-d * d * 0.7f) * (float) Math.exp(-age[s] / 1.2f);
            }
            heat[i] = h;
        }
    }

    private void grow() {
        int from = pick();
        for (int i = 0; i < MAX; i++) {
            if (alive[i] || grown[i] > 0f) continue;
            alive[i] = true;
            for (int k = 0; k < 3; k++) {
                pos[i * 3 + k] = pos[from * 3 + k] + (random.nextFloat() - 0.5f) * 0.05f;
                speed[i * 3 + k] = (random.nextFloat() - 0.5f) * 1.6f;
            }
            for (int s = 0; s < SIGNALS; s++) far[s][i] = far[s][from] < 0 ? -1 : far[s][from] + 1;
            return;
        }
    }

    private void wither() {
        alive[pick()] = false;
    }

    private int pick() {
        int n = random.nextInt(Math.max(1, count()));
        for (int i = 0; i < MAX; i++) if (alive[i] && n-- == 0) return i;
        return 0;
    }

    private void move(float dt, float bass) {
        // Round, flat or drawn out, in turns.
        float wide = 1f + 0.5f * (float) Math.sin(form);
        float high = 1f - 0.45f * (float) Math.sin(form * 0.8f + 1f);
        for (int i = 0; i < MAX; i++) {
            if (grown[i] <= 0f) continue;
            int o = i * 3;
            float x = pos[o];
            float y = pos[o + 1];
            float z = pos[o + 2];
            float ax = 0.35f * (float) Math.sin(y * 2.3f + time) - 0.16f * x / wide;
            float ay = 0.35f * (float) Math.sin(z * 2.1f + time * 0.8f) - 0.4f * y / high;
            float az = 0.35f * (float) Math.sin(x * 2.5f - time * 0.9f) - 0.28f * z;
            float r = (float) Math.sqrt(x * x + y * y + z * z);
            float out = r > 1.9f ? -1.6f * (r - 1.9f) : 0.4f * bass;
            ax += x / (r + 0.1f) * out;
            ay += y / (r + 0.1f) * out;
            az += z / (r + 0.1f) * out;
            for (int j = 0; j < MAX; j++) {
                if (j == i || grown[j] <= 0f) continue;
                float dx = x - pos[j * 3];
                float dy = y - pos[j * 3 + 1];
                float dz = z - pos[j * 3 + 2];
                float d = dx * dx + dy * dy + dz * dz;
                if (d > APART) continue;
                // Everyone keeps a distance, so it is a web and not a knot.
                float f = 1.5f * (APART - d) / (d + 0.05f);
                ax += dx * f;
                ay += dy * f;
                az += dz * f;
            }
            float drag = (float) Math.exp(-dt * 1.6f);
            speed[o] = (speed[o] + ax * dt) * drag;
            speed[o + 1] = (speed[o + 1] + ay * dt) * drag;
            speed[o + 2] = (speed[o + 2] + az * dt) * drag;
            for (int k = 0; k < 3; k++) {
                speed[o + k] = Math.max(-1.5f, Math.min(1.5f, speed[o + k]));
                pos[o + k] += speed[o + k] * dt;
            }
        }
    }

    float distance(int a, int b) {
        float dx = pos[a * 3] - pos[b * 3];
        float dy = pos[a * 3 + 1] - pos[b * 3 + 1];
        float dz = pos[a * 3 + 2] - pos[b * 3 + 2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Counts the links from one point to every other, and for a strong beat follows the longest way back as a bolt. */
    private void signal(float strength) {
        int s = nextSignal;
        nextSignal = (nextSignal + 1) % SIGNALS;
        int[] steps = far[s];
        Arrays.fill(steps, -1);
        int from = pick();
        int head = 0;
        int tail = 0;
        queue[tail++] = from;
        steps[from] = 0;
        parent[from] = -1;
        int last = from;
        while (head < tail) {
            int a = queue[head++];
            last = a;
            for (int b = 0; b < MAX; b++) {
                if (!alive[b] || steps[b] >= 0 || distance(a, b) > REACH) continue;
                steps[b] = steps[a] + 1;
                parent[b] = a;
                queue[tail++] = b;
            }
        }
        age[s] = 0f;
        power[s] = 0.5f + 0.9f * strength;
        if (strength < 0.55f) return;
        boltLength = 0;
        for (int a = last; a >= 0 && boltLength < MAX; a = parent[a]) bolt[boltLength++] = a;
        boltLight = 0.5f + 0.7f * strength;
    }
}

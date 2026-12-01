package com.gathin.tvhome;

import java.util.Random;

/**
 * The inside of a machine without end that is flown through: halls of gears, pistons, rings, clockwork and presses, one
 * after another. The bass turns the gears, beats fire the pistons and run down the hall as light, and the lamps along the
 * walls show the spectrum. x is to the right, y up and z ahead, the one flying at 0. No GL in here.
 */
final class Machine {
    static final int GEARS = 0;
    static final int PISTONS = 1;
    static final int RINGS = 2;
    static final int CLOCK = 3;
    static final int PRESSES = 4;
    /** From here on in the open. */
    static final int YARD = 5;
    static final int PARADE = 6;
    static final int SWARM = 7;
    static final int ASSEMBLY = 8;
    static final int DEEP = 9;
    static final int KINDS = 10;
    static final float LONG = 14f;
    static final int AHEAD = 4;
    static final int PULSES = 3;
    private static final float WIDE = 2.7f;
    private static final float HIGH = 1.9f;
    private static final int LAMPS = 6;

    /** Takes one part after another. */
    interface Parts {
        /** model is four columns of four; base how bright it is, glow what it gives itself, accent 1 in the other colour. */
        void part(int mesh, float[] model, float base, float glow, float accent);

        /** Whether the parts that follow belong to one thing, at a place. */
        default void whole(boolean on, float x, float y, float z) {}
    }

    final float[] pulse = new float[PULSES];
    final float[] pulseLight = new float[PULSES];
    float bendX;
    float bendY;
    float roll;
    float eyeX;
    float eyeY;
    /** Which way the one flying looks, to the side and up. */
    float yaw;
    float pitch;
    float twist;
    /** How far it has come. */
    float way;
    final Spells spells;
    private float tumble;
    /** How much it is out in the open, 0 to 1. */
    float open;
    float march;

    private final Random random;
    private final MachineLand land = new MachineLand(this);
    private float swarming;
    private final int[] kind = new int[AHEAD + 1];
    private final int[] number = new int[AHEAD + 1];
    private final float[] lamp = new float[LAMPS];
    private final float[] stroke = new float[2];
    private final float[] strokeSpeed = new float[2];
    private final float[] model = new float[16];
    private float along;
    private float speed = 2f;
    float turn;
    private float turnSpeed = 0.5f;
    float belt;
    float time;
    private int side;
    private int nextPulse;
    private int left;
    private int made;
    private int coming;

    Machine(Random random) {
        this.random = random;
        spells = new Spells(random);
        time = random.nextFloat() * 60f;
        restart();
    }

    void restart() {
        coming = random.nextInt(KINDS);
        left = 2;
        for (int i = 0; i <= AHEAD; i++) hall(i, false);
    }

    int kind(int i) {
        return kind[i];
    }

    private void hall(int i, boolean hurry) {
        if (left <= 0) {
            if (hurry) {
                coming = (coming + 1) % KINDS;
                left = 2;
            } else {
                // Out of the tunnels and back in, more often than from one tunnel to another.
                boolean out = coming >= YARD ? random.nextInt(3) == 0 : random.nextInt(3) != 0;
                int last = coming;
                while (coming == last) coming = out ? YARD + random.nextInt(KINDS - YARD) : random.nextInt(YARD);
                left = Math.max(1, Math.round(Scene.lasting(random, out ? 4f : 2.5f)));
            }
        }
        left--;
        kind[i] = coming;
        number[i] = made++;
    }

    void update(Scene.Music m, float dt) {
        dt = Math.min(0.1f, dt);
        time += dt;
        float wanted = (2.2f + 4.5f * m.energy + 1.5f * m.bass) * (1f + 0.35f * open);
        speed += (wanted - speed) * Scene.rate(dt, 0.7f);
        spells.update(dt, m.hurry);
        float go = speed * dt * (m.hurry ? 1.6f : 1f) * (1f - 1.9f * spells.of(Spells.BACK));
        along += go;
        way += go;
        while (along < 0f) {
            along += LONG;
            for (int i = AHEAD; i > 0; i--) {
                kind[i] = kind[i - 1];
                number[i] = number[i - 1];
            }
            number[0] = number[1] - 1;
        }
        while (along >= LONG) {
            along -= LONG;
            for (int i = 0; i < AHEAD; i++) {
                kind[i] = kind[i + 1];
                number[i] = number[i + 1];
            }
            hall(AHEAD, m.hurry);
        }
        float spin = 0.25f + 0.9f * m.energy + 1.9f * m.bass;
        turnSpeed += (spin - turnSpeed) * Scene.rate(dt, spin > turnSpeed ? 0.06f : 0.3f);
        turn += turnSpeed * dt;
        belt += dt * (0.5f + 2f * m.energy);
        if (m.beat) {
            side = 1 - side;
            strokeSpeed[side] = Math.max(strokeSpeed[side], 6f + 5f * m.strength);
            pulse[nextPulse] = 0f;
            pulseLight[nextPulse] = 0.25f + 0.5f * m.strength;
            nextPulse = (nextPulse + 1) % PULSES;
        }
        for (int k = 0; k < PULSES; k++) {
            pulse[k] += dt * 30f;
            pulseLight[k] *= (float) Math.exp(-dt / 0.8f);
        }
        for (int k = 0; k < 2; k++) {
            // Out fast, back slowly.
            strokeSpeed[k] -= dt * (stroke[k] * 30f + 4f);
            strokeSpeed[k] = Math.max(-1.6f, strokeSpeed[k]);
            stroke[k] += strokeSpeed[k] * dt;
            if (stroke[k] < 0f) {
                stroke[k] = 0f;
                strokeSpeed[k] = Math.max(0f, strokeSpeed[k]);
            } else if (stroke[k] > 1f) {
                stroke[k] = 1f;
                strokeSpeed[k] = Math.min(0f, strokeSpeed[k]);
            }
        }
        for (int i = 0; i < LAMPS; i++) {
            float v = m.at((i + 0.5f) / LAMPS * 0.9f);
            lamp[i] += (v - lamp[i]) * Scene.rate(dt, v > lamp[i] ? 0.05f : 0.3f);
        }
        float curl = spells.of(Spells.CURL);
        bendX = 0.016f * (float) Math.sin(time * 0.23f) + 0.014f * curl * (float) Math.cos(time * 0.31f);
        bendY = 0.009f * (float) Math.sin(time * 0.17f + 1f) + 0.018f * curl * (float) Math.sin(time * 0.37f + 0.8f);
        twist = 0.004f * (float) Math.sin(time * 0.19f) + 0.06f * spells.of(Spells.TWIST) * (float) Math.sin(time * 0.33f + 1f);
        tumble += dt * spells.of(Spells.TUMBLE) * (0.5f + 1.1f * m.energy);
        // Ends upright again.
        if (spells.much[Spells.TUMBLE] <= 0f) tumble -= (tumble - 6.2832f * Math.round(tumble / 6.2832f)) * Scene.rate(dt, 1.5f);
        roll = tumble + 0.24f * (float) Math.sin(time * 0.29f) + 0.14f * (float) Math.sin(time * 0.67f);
        yaw = (0.3f * (float) Math.sin(time * 0.37f) + 0.22f * (float) Math.sin(time * 0.83f + 1f)) * (1f + 0.3f * open);
        pitch = 0.16f * (float) Math.sin(time * 0.43f + 2f) + 0.12f * (float) Math.sin(time * 0.91f);
        // Back in the middle before a tunnel begins.
        boolean out = kind[0] >= YARD && (kind[1] >= YARD || along < LONG * 0.25f) || kind[0] < YARD && kind[1] >= YARD && along > LONG * 0.9f;
        open += ((out ? 1f : 0f) - open) * Scene.rate(dt, 0.6f);
        swarming += ((kind[1] == SWARM && kind[0] >= YARD ? 1f : 0f) - swarming) * Scene.rate(dt, 1.2f);
        march += dt * (2.2f + 4f * m.energy);
        eyeX = (0.6f * (float) Math.sin(time * 0.47f) + 0.35f * (float) Math.sin(time * 1.03f)) * (1f + 2.4f * open);
        eyeY = (0.4f * (float) Math.sin(time * 0.39f + 2f) + 0.2f * (float) Math.sin(time * 0.97f)) * (1f + 1.6f * open) + 0.5f * open;
    }

    /** The light the beats give, 0 to 1. */
    float hit() {
        return Math.min(1f, pulseLight[0] + pulseLight[1] + pulseLight[2]);
    }

    /** One of the two that the beats fire in turn. */
    float strokeOf(int which) {
        return stroke[Math.floorMod(which, 2)];
    }

    /** How bright a lamp is, with a part of the spectrum each. */
    float lamp(int which) {
        return Math.min(1f, lamp[Math.floorMod(which, LAMPS)] * 1.3f);
    }

    /** From near to far. */
    void draw(Parts to) {
        land.insects(to, swarming);
        land.eye(to, spells.of(Spells.EYE));
        land.heads(to, spells.of(Spells.HEADS));
        for (int i = 0; i <= AHEAD; i++) {
            float z = i * LONG - along;
            int n = number[i];
            if (kind[i] < YARD) {
                frame(to, z, i < 3);
                // Too small to see further off.
                if (i < 3) plates(to, z, n);
                if (i < AHEAD && kind[i + 1] >= YARD) land.portal(to, z + LONG);
            } else if (i < AHEAD && kind[i + 1] < YARD) {
                land.portal(to, z + LONG);
            }
            switch (kind[i]) {
                case GEARS:
                    gears(to, z, n);
                    row(to, z, HIGH + 0.25f, 1f);
                    row(to, z, -HIGH - 0.2f, -1f);
                    break;
                case PISTONS: pistons(to, z); break;
                case RINGS: rings(to, z); break;
                case CLOCK:
                    clock(to, z, n);
                    row(to, z, HIGH + 0.45f, -1f);
                    break;
                case PRESSES: presses(to, z); break;
                case YARD: land.yard(to, z, n, i < 3); break;
                case PARADE: land.parade(to, z, n, i < 2); break;
                case SWARM: land.swarm(to, z, n, i < 2); break;
                case ASSEMBLY: land.assembly(to, z, n, i < 2); break;
                default: land.deep(to, z, n); break;
            }
        }
    }

    /** What every hall has: ribs, rails, pipes and the lamps. */
    private void frame(Parts to, float z, boolean near) {
        for (int k = 0; k < 2; k++) {
            float at = z + k * LONG / 2;
            box(to, -WIDE - 0.2f, 0, at, 0.25f, HIGH + 0.5f, 0.22f, 0.55f, 0, 0);
            box(to, WIDE + 0.2f, 0, at, 0.25f, HIGH + 0.5f, 0.22f, 0.55f, 0, 0);
            box(to, 0, HIGH + 0.3f, at, WIDE + 0.4f, 0.2f, 0.22f, 0.55f, 0, 0);
            box(to, 0, -HIGH - 0.3f, at, WIDE + 0.4f, 0.2f, 0.22f, 0.45f, 0, 0);
        }
        float middle = z + LONG / 2;
        box(to, 0, -HIGH - 0.65f, middle, WIDE + 0.7f, 0.08f, LONG / 2, 0.2f, 0, 0);
        box(to, 0, HIGH + 0.75f, middle, WIDE + 0.7f, 0.08f, LONG / 2, 0.14f, 0, 0);
        for (int s = -1; s <= 1; s += 2) {
            box(to, s * (WIDE + 0.75f), 0, middle, 0.08f, HIGH + 0.7f, LONG / 2, 0.17f, 0, 0);
            pipe(to, s * (WIDE + 0.1f), HIGH - 0.1f, middle, 0.13f, LONG / 2, 0.7f);
            pipe(to, s * (WIDE + 0.1f), HIGH - 0.42f, middle, 0.08f, LONG / 2, 0.5f);
            pipe(to, s * (WIDE + 0.05f), -HIGH + 0.05f, middle, 0.16f, LONG / 2, 0.6f);
            for (int l = 0; l < (near ? LAMPS : 0); l++) {
                float v = Math.min(1f, lamp[l] * 1.3f);
                box(to, s * (WIDE + 0.5f), 0.95f, z + (l + 0.5f) * LONG / LAMPS, 0.08f, 0.16f, 0.42f, 0.3f, 0.12f + 0.8f * v, 1f);
            }
        }
    }

    /** Plates on the walls with gaps between them, no two alike, and something behind some. */
    private void plates(Parts to, float z, int n) {
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 4; k++) {
                int which = Math.floorMod(n * 7 + k * 5 + s * 3, 8);
                float at = z + (k + 0.5f) * LONG / 4;
                float y = (which % 3 - 1) * 0.55f;
                box(to, s * (WIDE + 0.66f), y, at, 0.05f, 0.5f + 0.1f * (which % 4), 1.25f, 0.26f + 0.07f * (which % 5), 0, 0);
                if (which % 2 == 0) across(to, MachineMesh.SMALL_GEAR, s * (WIDE + 0.52f), y, at, 0.55f + 0.06f * which, 0.08f, turn * (which % 4 == 0 ? 1.4f : -1.1f), 0.62f, 0);
                else box(to, s * (WIDE + 0.55f), -y, at + 0.4f, 0.12f, 0.18f, 0.5f, 0.6f, 0, 0);
            }
        }
        for (int k = 0; k < 7; k++) {
            box(to, 0, -HIGH - 0.52f, z + (k + 0.5f) * LONG / 7, WIDE + 0.6f, 0.06f, 0.16f, 0.42f, 0, 0);
            pipe2(to, HIGH + 0.55f, z + (k + 0.25f) * LONG / 7);
        }
    }

    /** From the one wall to the other. */
    private void pipe2(Parts to, float y, float z) {
        across(to, MachineMesh.CYLINDER, 0, y, z, 0.09f, WIDE + 0.6f, 0, 0.5f, 0);
    }

    /** One after another in mesh, flat along the floor or the ceiling. */
    private void row(Parts to, float z, float y, float way) {
        for (int k = 0; k < 4; k++) {
            float a = turn * 0.55f * way;
            if (k % 2 == 1) a = 3.1416f / MachineMesh.TEETH - a;
            flat(to, MachineMesh.GEAR, 0, y, z + (k + 0.5f) * LONG / 4, LONG / 8, 0.12f, a, 0.8f);
            upright(to, 0, y, z + (k + 0.5f) * LONG / 4, 0.2f, 0.5f, 0.9f, 0);
        }
    }

    /** With its axis up; angles from the right to ahead. */
    private void flat(Parts to, int mesh, float x, float y, float z, float r, float half, float a, float base) {
        float c = (float) Math.cos(a) * r;
        float s = (float) Math.sin(a) * r;
        java.util.Arrays.fill(model, 0f);
        model[0] = c;
        model[2] = s;
        model[4] = -s;
        model[6] = c;
        model[9] = half;
        place(x, y, z);
        emit(to, mesh, model, base, 0f, 0f);
    }

    /** Pairs in mesh along the walls. */
    private void gears(Parts to, float z, int n) {
        float big = 1.25f;
        float small = big * MachineMesh.SMALL_TEETH / MachineMesh.TEETH;
        for (int k = 0; k < 3; k++) {
            float at = z + (k + 0.5f) * LONG / 3;
            for (int s = -1; s <= 1; s += 2) {
                float way = (k + n + (s > 0 ? 1 : 0)) % 2 == 0 ? 1f : -1f;
                float a = turn * way * 0.8f;
                float y = k % 2 == 0 ? -0.45f : 0.35f;
                float x = s * (WIDE - 0.1f);
                across(to, MachineMesh.GEAR, x, y, at, big, 0.17f, a, 0.95f, 0);
                across(to, MachineMesh.CYLINDER, s * (WIDE + 0.3f), y, at, 0.16f, 0.6f, a, 0.6f, 0);
                // The other sits on it at an angle, its gaps where the teeth come.
                float to2 = 0.75f + (k % 2 == 0 ? 0f : -1.5f) + (s > 0 ? 0f : 0.2f);
                float far = big + small;
                float b = to2 + 3.1416f + 3.1416f / MachineMesh.SMALL_TEETH - (a - to2) * MachineMesh.TEETH / MachineMesh.SMALL_TEETH;
                across(to, MachineMesh.SMALL_GEAR, x, y + (float) Math.sin(to2) * far, at + (float) Math.cos(to2) * far, small, 0.21f, b, 0.75f, 0);
            }
        }
    }

    private void pistons(Parts to, float z) {
        for (int k = 0; k < 4; k++) {
            float at = z + (k + 0.5f) * LONG / 4;
            for (int s = -1; s <= 1; s += 2) {
                for (int v = -1; v <= 1; v += 2) {
                    float out = stroke[(k + (s > 0 ? 1 : 0) + (v > 0 ? 1 : 0)) % 2];
                    float x = s * 1.75f;
                    float end = v * (HIGH - 0.35f - 1.1f * out);
                    float root = v * (HIGH + 0.2f);
                    upright(to, x, root - v * 0.15f, at, 0.48f, 0.4f, 0.6f, 0);
                    upright(to, x, (root + end) / 2, at, 0.17f, Math.abs(root - end) / 2, 0.95f, 0);
                    upright(to, x, end, at, 0.42f, 0.17f, 0.85f, 0.25f * out);
                }
            }
        }
    }

    /** Straight through them, every other one turning the other way. */
    private void rings(Parts to, float z) {
        for (int k = 0; k < 5; k++) {
            float at = z + (k + 0.5f) * LONG / 5;
            float way = k % 2 == 0 ? 1f : -1f;
            facing(to, MachineMesh.RING_GEAR, 0, 0, at, 2.15f, 0.22f, turn * 0.5f * way, 0.85f, 0, 0);
            facing(to, MachineMesh.RING, 0, 0, at + 0.5f, 2.3f, 0.12f, -turn * 0.25f * way, 0.5f, 0, 0);
            // Small ones that run round on the inside.
            for (int g = 0; g < 3; g++) {
                float a = turn * 0.2f * way + g * 2.0944f;
                facing(to, MachineMesh.SMALL_GEAR, (float) Math.cos(a) * 1.72f, (float) Math.sin(a) * 1.72f, at, 0.43f, 0.24f,
                        a + (turn * 0.5f * way - a) * MachineMesh.RING_TEETH / MachineMesh.SMALL_TEETH + 3.1416f / MachineMesh.SMALL_TEETH, 1f, 0, 0);
            }
        }
    }

    /** Large wheels that face the one flying, with the way between them. */
    private void clock(Parts to, float z, int n) {
        for (int k = 0; k < 3; k++) {
            float at = z + (k + 0.5f) * LONG / 3;
            float base = (n * 3 + k) * 1.3f;
            float r = 1.5f;
            for (int g = 0; g < 2; g++) {
                float a = base + g * 3.1416f;
                float x = (float) Math.cos(a) * 2.45f;
                float y = (float) Math.sin(a) * 1.9f;
                float way = g == 0 ? 1f : -1f;
                facing(to, MachineMesh.GEAR, x, y, at + g * 0.5f, r, 0.2f, turn * 0.6f * way, 0.95f, 0, 0);
                facing(to, MachineMesh.SMALL_GEAR, x, y, at + g * 0.5f - 0.35f, r * 0.42f, 0.16f, turn * 0.6f * way, 0.7f, 0.1f, 0);
                facing(to, MachineMesh.CYLINDER, x, y, at + g * 0.5f, 0.17f, 1.4f, 0, 0.55f, 0, 0);
            }
            // A hand that goes round behind them, as a clock's would.
            float hand = turn * 0.3f + k;
            put(hand, 1);
            for (int c = 0; c < 4; c++) {
                model[c] *= 0.09f;
                model[4 + c] *= 2.6f;
                model[8 + c] *= 0.06f;
            }
            place(0, 0, at + 2f);
            emit(to, MachineMesh.BOX, model, 0.6f, 0.15f, 1f);
        }
    }

    /** A belt with things on it, and what comes down on them. */
    private void presses(Parts to, float z) {
        float middle = z + LONG / 2;
        box(to, 0, -HIGH + 0.2f, middle, 1.1f, 0.08f, LONG / 2, 0.5f, 0, 0);
        float gap = LONG / 7;
        for (int k = 0; k < 7; k++) {
            float at = z + (k + (belt / gap) % 1f) * gap;
            box(to, 0, -HIGH + 0.5f, at, 0.4f, 0.22f, 0.4f, 0.85f, 0, 0);
            across(to, MachineMesh.CYLINDER, 0, -HIGH + 0.08f, z + (k + 0.5f) * gap, 0.15f, 1.25f, -belt * 5f, 0.35f, 0);
        }
        for (int k = 0; k < 4; k++) {
            float at = z + (k + 0.5f) * LONG / 4;
            float down = stroke[k % 2];
            for (int s = -1; s <= 1; s += 2) {
                float x = s * (WIDE - 0.35f - 0.55f * down);
                box(to, x, -0.1f, at, 0.28f, 0.55f, 0.6f, 0.9f, 0.25f * down, 0);
                across(to, MachineMesh.CYLINDER, s * (WIDE + 0.1f), -0.1f, at, 0.2f, 0.6f, 0, 0.6f, 0);
                box(to, s * 0.75f, HIGH - 0.25f - 0.5f * down, at, 0.5f, 0.32f, 0.55f, 0.85f, 0.2f * down, 0);
                upright(to, s * 0.75f, HIGH, at, 0.14f, 0.6f, 0.95f, 0);
            }
        }
    }

    void box(Parts to, float x, float y, float z, float sx, float sy, float sz, float base, float glow, float accent) {
        java.util.Arrays.fill(model, 0f);
        model[0] = sx;
        model[5] = sy;
        model[10] = sz;
        place(x, y, z);
        emit(to, MachineMesh.BOX, model, base, glow, accent);
    }

    private void pipe(Parts to, float x, float y, float z, float r, float half, float base) {
        facing(to, MachineMesh.CYLINDER, x, y, z, r, half, 0, base, 0, 0);
    }

    /** With its axis ahead. */
    void facing(Parts to, int mesh, float x, float y, float z, float r, float half, float a, float base, float glow, float accent) {
        put(a, r);
        model[10] = half;
        place(x, y, z);
        emit(to, mesh, model, base, glow, accent);
    }

    /** With its axis from left to right; angles from ahead to up. */
    void across(Parts to, int mesh, float x, float y, float z, float r, float half, float a, float base, float glow) {
        float c = (float) Math.cos(a) * r;
        float s = (float) Math.sin(a) * r;
        java.util.Arrays.fill(model, 0f);
        model[2] = c;
        model[1] = s;
        model[6] = -s;
        model[5] = c;
        model[8] = half;
        place(x, y, z);
        emit(to, mesh, model, base, glow, 0f);
    }

    /** A cylinder with its axis up. */
    void upright(Parts to, float x, float y, float z, float r, float half, float base, float glow) {
        java.util.Arrays.fill(model, 0f);
        model[0] = r;
        model[6] = r;
        model[9] = half;
        place(x, y, z);
        emit(to, MachineMesh.CYLINDER, model, base, glow, 0f);
    }

    /** Between two places, so wide and thick to each side. */
    void limb(Parts to, int mesh, float[] a, float[] b, float wide, float thick, float base, float glow, float accent) {
        float l = along(a, b);
        for (int c = 0; c < 3; c++) {
            model[c] = right[c] * wide;
            model[4 + c] = up[c] * thick;
            model[8 + c] = ahead[c] * l / 2;
        }
        ends(a, b);
        emit(to, mesh, model, base, glow, accent);
    }

    /** Round the line from the one place to the other. */
    void spun(Parts to, int mesh, float[] a, float[] b, float r, float turned, float base, float glow, float accent) {
        float l = along(a, b);
        float c0 = (float) Math.cos(turned) * r;
        float s0 = (float) Math.sin(turned) * r;
        for (int c = 0; c < 3; c++) {
            model[c] = right[c] * c0 + up[c] * s0;
            model[4 + c] = up[c] * c0 - right[c] * s0;
            model[8 + c] = ahead[c] * l / 2;
        }
        ends(a, b);
        emit(to, mesh, model, base, glow, accent);
    }

    private final float[] ahead = new float[3];
    private final float[] right = new float[3];
    private final float[] up = new float[3];

    private float along(float[] a, float[] b) {
        float l = 0f;
        for (int c = 0; c < 3; c++) {
            ahead[c] = b[c] - a[c];
            l += ahead[c] * ahead[c];
        }
        l = Math.max(1e-4f, (float) Math.sqrt(l));
        for (int c = 0; c < 3; c++) ahead[c] /= l;
        // Any direction across it will do, as long as there is one.
        boolean steep = Math.abs(ahead[1]) > 0.95f;
        float ux = steep ? 1f : 0f;
        float uy = steep ? 0f : 1f;
        right[0] = uy * ahead[2];
        right[1] = -ux * ahead[2];
        right[2] = ux * ahead[1] - uy * ahead[0];
        float r = (float) Math.sqrt(right[0] * right[0] + right[1] * right[1] + right[2] * right[2]);
        for (int c = 0; c < 3; c++) right[c] /= r;
        up[0] = ahead[1] * right[2] - ahead[2] * right[1];
        up[1] = ahead[2] * right[0] - ahead[0] * right[2];
        up[2] = ahead[0] * right[1] - ahead[1] * right[0];
        return l;
    }

    private void ends(float[] a, float[] b) {
        model[3] = model[7] = model[11] = 0f;
        place((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2);
    }

    void ball(Parts to, float x, float y, float z, float rx, float ry, float rz, float base, float glow, float accent) {
        java.util.Arrays.fill(model, 0f);
        model[0] = rx;
        model[5] = ry;
        model[10] = rz;
        place(x, y, z);
        emit(to, MachineMesh.BALL, model, base, glow, accent);
    }

    private void emit(Parts to, int mesh, float[] model, float base, float glow, float accent) {
        // Already passed by.
        if (model[14] + 1.4f * (Math.abs(model[2]) + Math.abs(model[6]) + Math.abs(model[10])) < -1.5f) return;
        to.part(mesh, model, base, glow, accent);
    }

    private void put(float a, float r) {
        java.util.Arrays.fill(model, 0f);
        model[0] = (float) Math.cos(a) * r;
        model[1] = (float) Math.sin(a) * r;
        model[4] = -model[1];
        model[5] = model[0];
        model[10] = 1f;
    }

    private void place(float x, float y, float z) {
        model[12] = x;
        model[13] = y;
        model[14] = z;
        model[15] = 1f;
    }
}

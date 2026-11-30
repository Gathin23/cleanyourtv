package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Random;

/**
 * Points in space that link to those near them. Busier music grows more of them, each out of one that is there; a beat
 * starts a signal at one point that runs along the links, and a strong one a bolt from there to the far end. Between times
 * of being a free web it takes one form after another. When the music drops in after a quiet stretch it bursts and comes
 * together as something else. No GL.
 */
final class Network {
    static final int MAX = 84;
    static final float REACH = 0.66f;
    static final int SIGNALS = 3;
    private static final float APART = 0.2f;
    static final int FREE = 0;
    static final int GLOBE = 1;
    static final int CUBE = 2;
    static final int DOUGHNUT = 3;
    static final int HELIX = 4;
    static final int CELLS = 5;
    static final int RINGS = 6;
    static final int SHEET = 7;
    static final int TREE = 8;
    static final int CITY = 9;
    static final int TWO = 10;
    static final int FORMS = 11;
    /** Buildings of the city, with eight corners each; the points left over are antennas. */
    static final int TOWERS = 10;
    static final float GROUND = -0.85f;
    /** How near points are linked in each form. */
    private static final float[] REACHES = {REACH, REACH, REACH, REACH, REACH, REACH, REACH, REACH, 0.3f, 0.6f, 0.5f};
    static final int PACKETS = 40;
    /** A form needs a good many points to be made out. */
    private static final int LEAST_FORMED = 70;
    private static final float FASTEST = 3f;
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
    private int shape = FREE;
    private float shapeFor = 9f;
    /** 0 to 1: how firmly the points are drawn to the form. */
    private float pull;
    /** Fresh from a burst, and not to be drawn in yet. */
    private float loose;
    private float quiet;
    private float now;
    private float sinceDrop;
    private int drops;
    private final float[] target = new float[3];
    private float reach = REACH;
    /** Beats pull everything inwards, like a heart. */
    private boolean heart;
    /** How far the tree has come out, 0 to 1. */
    private float growth;
    private final float[] tree = new float[MAX * 3];
    private final int[] treeFrom = new int[MAX];
    private int treePoints;
    /** The levels the towers go by, set from outside. */
    final float[] towers = new float[TOWERS];
    /** Sparks on their way along links: from, to, and how far, 0 to 1. */
    final int[] packetFrom = new int[PACKETS];
    final int[] packetTo = new int[PACKETS];
    final float[] packetAt = new float[PACKETS];
    int packets;

    Network(Random random) {
        this.random = random;
        plant();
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

    /** A trunk that parts into three, each branch into two, and so on. */
    private void plant() {
        treePoints = 0;
        branch(-1, 0f, -1.5f, 0f, 0f, 1f, 0f, 5, 0);
    }

    private void branch(int from, float x, float y, float z, float dx, float dy, float dz, int points, int depth) {
        for (int k = 0; k < points; k++) {
            if (treePoints >= MAX) return;
            if (from >= 0) {
                x += dx * 0.2f;
                y += dy * 0.2f;
                z += dz * 0.2f;
            }
            tree[treePoints * 3] = x;
            tree[treePoints * 3 + 1] = y;
            tree[treePoints * 3 + 2] = z;
            treeFrom[treePoints] = Math.max(0, from);
            from = treePoints++;
        }
        if (depth == 3) return;
        int parts = depth == 0 ? 3 : 2;
        float round = depth * 1.1f + x * 2f;
        for (int p = 0; p < parts; p++) {
            float a = round + p * 6.2832f / parts;
            float out = depth == 0 ? 0.75f : 0.6f;
            float nx = dx + (float) Math.cos(a) * out;
            float ny = dy * 0.8f + 0.25f;
            float nz = dz + (float) Math.sin(a) * out;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            branch(from, x, y, z, nx / l, ny / l, nz / l, depth == 0 ? 4 : 3, depth + 1);
        }
    }

    float reach() {
        return reach;
    }

    /** 0 to 1: how much a point belongs to the second of two networks. */
    float other(int i) {
        return shape == TWO && i % 2 == 1 ? pull : 0f;
    }

    int shape() {
        return shape;
    }

    int drops() {
        return drops;
    }

    void show(int shape, float seconds) {
        this.shape = shape;
        shapeFor = seconds;
        pull = 0f;
        growth = 0f;
        heart = random.nextInt(5) < 2;
    }

    private void nextShape(boolean inOrder) {
        show((shape + 1 + (inOrder ? 0 : random.nextInt(FORMS - 1))) % FORMS, Scene.lasting(random, 14f));
    }

    /** Everything flies apart from the middle, and is something else when it comes together. */
    private void burst(float strength) {
        drops++;
        sinceDrop = 0f;
        loose = 1f;
        for (int i = 0; i < MAX; i++) {
            float x = pos[i * 3];
            float y = pos[i * 3 + 1];
            float z = pos[i * 3 + 2];
            float by = (1.4f + 1.4f * random.nextFloat()) * (0.5f + 0.5f * strength) / ((float) Math.sqrt(x * x + y * y + z * z) + 0.1f);
            speed[i * 3] += x * by;
            speed[i * 3 + 1] += y * by;
            speed[i * 3 + 2] += z * by;
        }
        // Two that were apart become one.
        if (shape == TWO) show(GLOBE, Scene.lasting(random, 14f));
        else nextShape(false);
    }

    void update(float dt, float energy, float bass, boolean beat, float strength, boolean hurry) {
        now += (energy - now) * (1f - (float) Math.exp(-dt / 0.35f));
        quiet += (energy - quiet) * (1f - (float) Math.exp(-dt / 5f));
        sinceDrop += dt;
        // Much more going on than in the last few seconds, all of a sudden.
        if (beat && sinceDrop > 9f && now > 0.45f && now > quiet + 0.2f) burst(strength);
        shapeFor -= hurry ? dt * Scene.HURRY : dt;
        if (shapeFor <= 0 && (beat || shapeFor < -4f)) nextShape(hurry);
        loose = Math.max(0f, loose - dt / 1.5f);
        float wantedPull = shape == FREE ? 0f : 1f - loose;
        pull += (wantedPull - pull) * (1f - (float) Math.exp(-dt / 0.9f));
        time += dt * (0.4f + 0.9f * energy);
        form += dt * 0.07f;
        busy += (energy - busy) * (1f - (float) Math.exp(-dt / 2.5f));
        int wanted = LEAST + Math.round((MAX - LEAST) * Math.min(1f, Math.max(0f, busy * 1.35f - 0.1f)));
        // A branch or a tower with a point missing would be broken.
        if (shape == TREE || shape == CITY) wanted = MAX;
        else if (shape != FREE) wanted = Math.max(LEAST_FORMED, wanted);
        int have = count();
        // One at a time, so it is seen to grow.
        if (have < wanted && random.nextFloat() < dt * (shape == FREE ? 14f : 30f)) grow();
        else if (have > wanted && random.nextFloat() < dt * 6f) wither();
        float wide = REACHES[shape];
        reach += (wide - reach) * (1f - (float) Math.exp(-dt / 0.7f));
        growth = Math.min(1f, growth + dt * (0.06f + 0.22f * energy));
        if (beat && heart) squeeze(strength);
        if (beat) signal(strength);
        move(dt, bass);
        traffic(dt, energy);
        for (int s = 0; s < SIGNALS; s++) age[s] += dt;
        boltLight *= (float) Math.exp(-dt / 0.16f);
        for (int i = 0; i < MAX; i++) {
            // Waiting to come out of its branch, it does not show yet.
            boolean waits = shape == TREE && i % treePoints >= 2 + (int) (growth * treePoints);
            grown[i] = Math.max(0f, Math.min(1f, grown[i] + (alive[i] && !waits ? dt / 0.6f : -dt / 0.8f)));
            float h = 0;
            for (int s = 0; s < SIGNALS; s++) {
                if (far[s][i] < 0) continue;
                float d = far[s][i] - age[s] * 13f;
                h += power[s] * (float) Math.exp(-d * d * 0.7f) * (float) Math.exp(-age[s] / 1.2f);
            }
            heat[i] = h;
        }
    }

    private void squeeze(float strength) {
        for (int i = 0; i < MAX * 3; i++) speed[i] -= pos[i] * (0.8f + 1.6f * strength);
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
            float free = 1f - 0.9f * pull;
            ax *= free;
            ay *= free;
            az *= free;
            if (shape != FREE && pull > 0.01f) {
                place(i, bass);
                ax += (target[0] - x) * 22f * pull;
                ay += (target[1] - y) * 22f * pull;
                az += (target[2] - z) * 22f * pull;
            }
            for (int j = 0; j < MAX; j++) {
                if (j == i || grown[j] <= 0f) continue;
                float dx = x - pos[j * 3];
                float dy = y - pos[j * 3 + 1];
                float dz = z - pos[j * 3 + 2];
                float d = dx * dx + dy * dy + dz * dz;
                if (d > APART) continue;
                // Everyone keeps a distance, so it is a web and not a knot.
                float f = 1.5f * free * (APART - d) / (d + 0.05f);
                ax += dx * f;
                ay += dy * f;
                az += dz * f;
            }
            float drag = (float) Math.exp(-dt * (1.6f + 4.5f * pull));
            speed[o] = (speed[o] + ax * dt) * drag;
            speed[o + 1] = (speed[o + 1] + ay * dt) * drag;
            speed[o + 2] = (speed[o + 2] + az * dt) * drag;
            for (int k = 0; k < 3; k++) {
                speed[o + k] = Math.max(-FASTEST, Math.min(FASTEST, speed[o + k]));
                pos[o + k] += speed[o + k] * dt;
            }
        }
    }

    /** Where a point belongs in the form, into target. */
    private void place(int i, float bass) {
        float u = (i + 0.5f) / MAX;
        float t = time;
        switch (shape) {
            case GLOBE: {
                float y = 1f - 2f * u;
                float r = (float) Math.sqrt(1f - y * y);
                float a = i * 2.39996f + t * 0.15f;
                at((float) Math.cos(a) * r * 1.3f, y * 1.3f, (float) Math.sin(a) * r * 1.3f);
                break;
            }
            case CUBE: {
                // Seven to each of the twelve edges.
                int edge = i / 7;
                float along = ((i % 7 + 0.5f) / 7f - 0.5f) * 2f;
                float p = edge % 4 < 2 ? -1f : 1f;
                float q = edge % 2 == 0 ? -1f : 1f;
                int axis = edge / 4;
                at(axis == 0 ? along : p, axis == 0 ? p : axis == 1 ? along : q, axis == 2 ? along : q);
                break;
            }
            case DOUGHNUT: {
                float a = (i / 6) * 6.2832f / 14f;
                float b = (i % 6) * 6.2832f / 6f + t * 0.5f;
                float r = 1.15f + 0.45f * (float) Math.cos(b);
                at((float) Math.cos(a) * r, 0.45f * (float) Math.sin(b), (float) Math.sin(a) * r);
                break;
            }
            case HELIX: {
                // Two strands, and the middles of the rungs between them.
                int strand = i / 28;
                float x = ((i % 28) / 27f - 0.5f) * 3.8f;
                float a = x * 2f + strand * 3.1416f + t * 0.5f;
                float r = strand == 2 ? 0f : 0.58f;
                at(x, (float) Math.cos(a) * r, (float) Math.sin(a) * r);
                break;
            }
            case CELLS: {
                // Two that come together and part again, as if dividing.
                int cell = i % 2;
                int k = i / 2;
                float y = 1f - 2f * (k + 0.5f) / (MAX / 2f);
                float r = (float) Math.sqrt(1f - y * y);
                float a = k * 2.39996f + t * 0.3f * (cell == 0 ? 1 : -1);
                float apart = 0.65f + 0.35f * (float) Math.sin(t * 0.7f);
                float side = cell == 0 ? -apart : apart;
                at((float) Math.cos(a) * r * 0.72f + side, y * 0.72f, (float) Math.sin(a) * r * 0.72f);
                break;
            }
            case RINGS: {
                int ring = i / 28;
                float a = (i % 28) * 6.2832f / 28f;
                float r = 0.95f + 0.28f * ring;
                float x = (float) Math.cos(a) * r;
                float y = (float) Math.sin(a) * r;
                // Each turns about an axis of its own, like a gyroscope.
                float tilt = t * (0.5f + 0.22f * ring) * (ring == 1 ? -1 : 1) + ring * 1.1f;
                float c = (float) Math.cos(tilt);
                float s = (float) Math.sin(tilt);
                if (ring == 1) at(x * c, y, x * s);
                else at(x, y * c, y * s);
                break;
            }
            case TREE: {
                // Those that are not out yet wait where their branch begins.
                int p = i % treePoints;
                int out = 2 + (int) (growth * treePoints);
                while (p >= out && p > 0) p = treeFrom[p];
                float high = tree[p * 3 + 1] + 1.5f;
                at(tree[p * 3] + 0.06f * high * (float) Math.sin(t * 1.1f + high),
                        tree[p * 3 + 1] + 0.2f, tree[p * 3 + 2] + 0.06f * high * (float) Math.cos(t * 0.9f + high));
                break;
            }
            case CITY: {
                boolean antenna = i >= TOWERS * 8;
                int tower = antenna ? (i - TOWERS * 8) * 2 + 1 : i / 8;
                int corner = antenna ? 4 : i % 8;
                float wide = 0.19f + 0.09f * own(tower, 0.618f);
                float deep = 0.19f + 0.09f * own(tower, 0.414f);
                float high = 0.3f + 0.5f * own(tower, 0.732f) + 1.45f * towers[tower];
                at(planX(tower) + (antenna ? 0f : (corner & 1) == 0 ? -wide : wide),
                        GROUND + ((corner & 4) == 0 ? 0f : high) + (antenna ? 0.28f : 0f),
                        planZ(tower) + (antenna ? 0f : (corner & 2) == 0 ? -deep : deep));
                break;
            }
            case TWO: {
                int side = i % 2;
                float y = 1f - 2f * (i / 2 + 0.5f) / (MAX / 2f);
                float r = (float) Math.sqrt(1f - y * y);
                float a = i / 2 * 2.39996f + t * 0.5f * (side == 0 ? 1 : -1);
                // They circle each other, now nearer and now farther.
                float apart = 1.15f + 0.25f * (float) Math.sin(t * 0.5f);
                float round = t * 0.25f + side * 3.1416f;
                at((float) Math.cos(round) * apart + (float) Math.cos(a) * r * 0.68f, y * 0.68f + 0.15f * (float) Math.sin(t * 0.6f + side * 3),
                        (float) Math.sin(round) * apart * 0.6f + (float) Math.sin(a) * r * 0.68f);
                break;
            }
            default: {
                float x = (i % 12 / 11f - 0.5f) * 3.7f;
                float z = (i / 12 / 6f - 0.5f) * 2.2f;
                float d = (float) Math.sqrt(x * x + z * z);
                at(x, (0.12f + 0.4f * bass) * (float) Math.sin(d * 3.4f - t * 3.2f), z);
                break;
            }
        }
        float swell = shape == CITY ? 1f : 1f + 0.16f * bass;
        for (int k = 0; k < 3; k++) target[k] *= swell;
    }

    /** A number of a building's own, 0 to 1. */
    private static float own(int tower, float by) {
        return (tower + 1) * by % 1f;
    }

    /** Where a building stands: four to a row, in three rows, with two places left open. */
    static float planX(int tower) {
        int spot = tower < 5 ? tower : tower < 9 ? tower + 1 : tower + 2;
        return (spot % 4 - 1.5f) * 0.82f;
    }

    static float planZ(int tower) {
        int spot = tower < 5 ? tower : tower < 9 ? tower + 1 : tower + 2;
        return (spot / 4 - 1) * 0.82f;
    }

    /** How firmly two points are linked, 0 for not at all to 1: by how near they are, in the city by what they are of. */
    float tie(int a, int b) {
        float city = shape == CITY ? pull : 0f;
        float t = 0f;
        if (city < 1f) {
            float d = distance(a, b);
            t = d > reach ? 0f : (1f - d / reach) * (1f - city);
        }
        if (city > 0.05f) t += cityTie(Math.min(a, b), Math.max(a, b)) * city;
        return t;
    }

    private float cityTie(int a, int b) {
        int corners = TOWERS * 8;
        if (b >= corners) {
            // An antenna, and the roof it is on.
            return a < corners && a / 8 == (b - corners) * 2 + 1 && (a & 4) != 0 ? 0.5f : 0f;
        }
        // The edges of a building join corners that differ one way only.
        if (a / 8 == b / 8) return Integer.bitCount(a % 8 ^ b % 8) == 1 ? 0.9f : 0f;
        // Streets.
        return (a & 4) == 0 && (b & 4) == 0 && distance(a, b) < 0.5f ? 0.16f : 0f;
    }

    private void at(float x, float y, float z) {
        target[0] = x;
        target[1] = y;
        target[2] = z;
    }

    /** The sparks: more of them, and quicker, when it is busy. */
    private void traffic(float dt, float energy) {
        packets = Math.round(5 + (PACKETS - 5) * Math.min(1f, energy * 1.2f));
        for (int k = 0; k < packets; k++) {
            packetAt[k] += dt * (1.6f + 5.5f * energy) * (0.7f + 0.6f * (k % 5) / 4f);
            boolean lost = !linked(packetFrom[k], packetTo[k]);
            if (packetAt[k] < 1f && !lost) continue;
            int from = lost ? pick() : packetTo[k];
            int to = from;
            // The first linked one from somewhere at random on.
            int start = random.nextInt(MAX);
            for (int n = 0; n < MAX; n++) {
                int other = (start + n) % MAX;
                if (other == packetFrom[k] || !linked(from, other)) continue;
                to = other;
                break;
            }
            packetFrom[k] = from;
            packetTo[k] = to;
            packetAt[k] = 0f;
        }
    }

    /** From one of the two networks across to the other, between the points of theirs that are nearest. */
    private void arc(float strength) {
        int from = -1;
        int to = -1;
        float least = 99f;
        for (int a = 0; a < MAX; a += 2) {
            if (!alive[a]) continue;
            for (int b = 1; b < MAX; b += 2) {
                // Now this way across, now that.
                float d = alive[b] ? distance(a, b) + 0.35f * random.nextFloat() : 99f;
                if (d >= least) continue;
                least = d;
                from = a;
                to = b;
            }
        }
        if (from < 0) return;
        bolt[0] = from;
        bolt[1] = to;
        boltLength = 2;
        boltLight = 0.6f + 0.7f * strength;
    }

    /** A point linked to this one other than where one comes from, or the same where there is none. */
    int next(int from, int avoid) {
        int start = random.nextInt(MAX);
        for (int n = 0; n < MAX; n++) {
            int other = (start + n) % MAX;
            if (other != avoid && linked(from, other)) return other;
        }
        return avoid >= 0 && linked(from, avoid) ? avoid : from;
    }

    private boolean linked(int a, int b) {
        return a != b && alive[a] && alive[b] && tie(a, b) > 0.02f;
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
                if (!alive[b] || steps[b] >= 0 || tie(a, b) <= 0.02f) continue;
                steps[b] = steps[a] + 1;
                parent[b] = a;
                queue[tail++] = b;
            }
        }
        age[s] = 0f;
        power[s] = 0.5f + 0.9f * strength;
        if (strength < 0.45f) return;
        if (shape == TWO && pull > 0.4f) {
            arc(strength);
            return;
        }
        if (strength < 0.55f) return;
        boltLength = 0;
        for (int a = last; a >= 0 && boltLength < MAX; a = parent[a]) bolt[boltLength++] = a;
        boltLight = 0.5f + 0.7f * strength;
    }
}

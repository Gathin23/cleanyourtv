package com.gathin.tvhome;

import java.util.Random;

/**
 * visualizer_network: a {@link Network} growing in space, its signals and sparks running along glowing links, bolts through
 * it, and now and then some panes of glass between points that are linked. A {@link Camera} goes round it, in on its
 * main part and now and then along the links, with enough of it in the picture.
 */
final class NetworkScene extends Scene {
    private static final int MAX_LINES = 2600;
    /** Links of one point at most, so a crowd stays a web. */
    private static final int MOST_LINKS = 6;
    private static final int PIECES = 4;

    private final Random random;
    private final Network net;
    private final GlowLines lines = new GlowLines(MAX_LINES);
    private final float[] seen = new float[Network.MAX * 4];
    private final float[] level = new float[Network.MAX];
    private static final int MAX_FACETS = 900;
    private final GlowFacets facets = new GlowFacets(MAX_FACETS);
    private final int[] linkedTo = new int[MOST_LINKS];
    private final Camera camera;
    /** The middle of it all, and of the main part, round one of its points. */
    private final float[] middle = new float[3];
    private final float[] main = new float[3];
    private final float[] near = new float[3];
    private final float[] sums = new float[9];
    private int hub;
    /** How much further back the eye is because there was too little to see, and whether there is now. */
    private float back;
    private boolean empty;
    /** Once in a while there may be. */
    private boolean lost;
    private float drift;
    /** How much there is of the glass now, 0 to 1, and for how long. */
    private float glass;
    private boolean glassy;
    private float glassFor = 5f;
    private float time;
    /** Riding along: between which points, how far, and where the eye has followed to. */
    private int rideFrom;
    private int rideTo;
    private float rideAt;
    private float ride;
    private final float[] follow = new float[3];
    private float city;
    private final float[] spot = new float[8];

    NetworkScene(Random random) {
        this.random = random;
        net = new Network(random);
        camera = new Camera(random, true);
    }

    @Override void init(int width, int height) {
        lines.init();
        facets.init();
    }

    @Override void release() {
        lines.release();
        facets.release();
    }

    @Override void restart() {
        net.show(random.nextInt(Network.FORMS), 8f);
    }

    @Override float wipe() {
        return 0.38f;
    }

    @Override void update(Music m, float dt) {
        time += dt;
        glassFor -= m.hurry ? dt * 2f : dt;
        if (glassFor <= 0) {
            glassy = !glassy;
            glassFor = glassy ? 7f + random.nextFloat() * 8f : 9f + random.nextFloat() * 12f;
        }
        glass += ((glassy ? 1f : 0f) - glass) * rate(dt, 1.8f);
        for (int k = 0; k < Network.TOWERS; k++) {
            // The bass in the middle of the city.
            float v = m.at(Math.min(0.8f, (float) Math.hypot(net.planX[k], net.planZ[k]) * 0.45f + 0.013f * k));
            net.towers[k] += (v - net.towers[k]) * rate(dt, v > net.towers[k] ? 0.05f : 0.25f);
        }
        ride(m, dt);
        net.update(dt, m.energy, m.bass, m.beat, m.strength, m.hurry);
        drift += dt * 0.16f;
        for (int i = 0; i < Network.MAX; i++) {
            float v = m.at(i * 0.618034f % 1f * 0.9f);
            level[i] += (v - level[i]) * rate(dt, v > level[i] ? 0.04f : 0.22f);
        }
    }

    private void ride(Music m, float dt) {
        camera.update(m, dt);
        if (camera.began()) {
            hub = busiest();
            lost = random.nextInt(6) == 0;
        }
        ride = camera.along;
        // Back as long as there is too little in the picture, and in again after.
        back = Math.max(0f, Math.min(2.6f, back + dt * (empty ? 1.1f : -0.3f)));
        gather(dt);
        rideAt += dt * (0.9f + 2.2f * m.energy);
        if (rideAt >= 1f) {
            rideAt = 0f;
            int to = net.next(rideTo, rideFrom);
            rideFrom = rideTo;
            rideTo = to;
        }
        for (int k = 0; k < 3; k++) {
            float at = mix(net.pos[rideFrom * 3 + k], net.pos[rideTo * 3 + k], rideAt);
            // Behind it a little, so the corners are round.
            follow[k] += (at - follow[k]) * rate(dt, 0.55f);
        }
    }

    /** Of some of the points the one with the most going on round it. */
    private int busiest() {
        int best = hub;
        float most = -1f;
        for (int k = 0; k < 24; k++) {
            int i = random.nextInt(Network.MAX);
            if (net.grown[i] < 0.5f) continue;
            float there = 0f;
            for (int j = 0; j < Network.MAX; j++) there += around(i, j) * (1f + 2f * net.heat[j]);
            if (there > most) {
                most = there;
                best = i;
            }
        }
        return best;
    }

    /** How much a point counts as being round another. */
    private float around(int i, int j) {
        float d = net.distance(i, j);
        return net.grown[j] * (float) Math.exp(-d * d * 4f);
    }

    /** Where the middle is, that of the main part, and that of what is round the one that rides. */
    private void gather(float dt) {
        float all = 0.001f;
        float some = 0.001f;
        float close = 0.001f;
        float[] a = sums;
        java.util.Arrays.fill(a, 0f);
        for (int j = 0; j < Network.MAX; j++) {
            float g = net.grown[j];
            if (g <= 0f) continue;
            float n = around(hub, j);
            float dx = net.pos[j * 3] - follow[0];
            float dy = net.pos[j * 3 + 1] - follow[1];
            float dz = net.pos[j * 3 + 2] - follow[2];
            float o = g * (float) Math.exp(-(dx * dx + dy * dy + dz * dz) * 2f);
            all += g;
            some += n;
            close += o;
            for (int k = 0; k < 3; k++) {
                a[k] += net.pos[j * 3 + k] * g;
                a[3 + k] += net.pos[j * 3 + k] * n;
                a[6 + k] += net.pos[j * 3 + k] * o;
            }
        }
        float by = rate(dt, 1.1f);
        for (int k = 0; k < 3; k++) {
            middle[k] += (a[k] / all - middle[k]) * by;
            main[k] += (a[3 + k] / some - main[k]) * by;
            near[k] += (a[6 + k] / close - near[k]) * by;
        }
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        float angle = camera.yaw;
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        city += ((net.shape() == Network.CITY ? 1f : 0f) - city) * 0.02f;
        // A city is seen from above.
        float tip = mix(camera.pitch, Math.max(0.16f, Math.min(1.2f, 0.42f + 0.6f * camera.pitch)), city);
        float ct = (float) Math.cos(tip);
        float st = (float) Math.sin(tip);
        float px = h / 1080f;
        // In among the points for a while, and back out.
        float eye = mix((3.45f + 0.35f * (float) Math.sin(drift)) * camera.distance, 1.7f, ride) + back;
        float cr = (float) Math.cos(camera.roll);
        float sr = (float) Math.sin(camera.roll);
        float tx = mix(mix(middle[0], main[0], camera.focus), mix(follow[0], near[0], 0.5f), ride);
        float ty = mix(mix(middle[1], main[1], camera.focus), mix(follow[1], near[1], 0.5f), ride);
        float tz = mix(mix(middle[2], main[2], camera.focus), mix(follow[2], near[2], 0.5f), ride);
        float all = 0f;
        float inside = 0f;
        for (int i = 0; i < Network.MAX; i++) {
            float px3 = net.pos[i * 3] - tx;
            float py3 = net.pos[i * 3 + 1] - ty;
            float pz3 = net.pos[i * 3 + 2] - tz;
            float x = px3 * c + pz3 * s;
            float z = -px3 * s + pz3 * c;
            float y = py3 * ct - z * st;
            z = py3 * st + z * ct;
            x -= camera.side;
            float flat = x;
            x = flat * cr - y * sr;
            y = flat * sr + y * cr;
            float near = 3.2f / Math.max(0.45f, eye - z) * (1f + 0.04f * m.bass);
            seen[i * 4] = w / 2f + x * near * h * 0.46f;
            seen[i * 4 + 1] = h / 2f + y * near * h * 0.46f;
            // Close by, lines and points get no thicker than this.
            seen[i * 4 + 2] = Math.min(2.6f, near);
            seen[i * 4 + 3] = Math.max(0.2f, Math.min(1.3f, near * near * 0.75f)) * ease((eye - z) / 1.1f);
            all += net.grown[i];
            if (eye - z > 0.4f && seen[i * 4] > 0 && seen[i * 4] < w && seen[i * 4 + 1] > 0 && seen[i * 4 + 1] < h) inside += net.grown[i];
        }
        empty = all > 6f && inside < (lost && ride > 0.5f ? 7f : Math.max(16f, Math.min(45f, all * 0.4f))) && inside < all * 0.85f;
        lines.begin();
        facets.begin();
        for (int a = 0; a < Network.MAX; a++) {
            if (net.grown[a] <= 0f) continue;
            float hot = net.heat[a];
            int links = 0;
            for (int b = a + 1; b < Network.MAX; b++) {
                if (net.grown[b] <= 0f) continue;
                if (links >= MOST_LINKS) break;
                float tie = net.tie(a, b);
                if (tie <= 0.004f) continue;
                for (int k = 0; k < links; k++) pane(m, a, b, linkedTo[k]);
                linkedTo[links++] = b;
                float there = net.grown[a] * net.grown[b] * (float) Math.sqrt(tie);
                float la = there * seen[a * 4 + 3] * (0.34f + 0.4f * level[a] + 1.1f * hot);
                float lb = there * seen[b * 4 + 3] * (0.34f + 0.4f * level[b] + 1.1f * net.heat[b]);
                float t = Math.min(1f, 0.5f * (hot + net.heat[b]));
                // The second of two networks has the colours the other way round.
                float turned = 0.5f * (net.other(a) + net.other(b));
                t = mix(t, 1f - t, turned);
                lines.add(seen[a * 4], seen[a * 4 + 1], px * seen[a * 4 + 2] * (0.8f + 0.7f * hot), la,
                        seen[b * 4], seen[b * 4 + 1], px * seen[b * 4 + 2] * (0.8f + 0.7f * net.heat[b]), lb,
                        mix(m.color[0], m.color2[0], t), mix(m.color[1], m.color2[1], t), mix(m.color[2], m.color2[2], t));
            }
            float size = px * seen[a * 4 + 2] * net.grown[a] * (1.8f + 2.5f * level[a] + 2.5f * hot + m.bass);
            float light = seen[a * 4 + 3] * (0.55f + 0.6f * level[a] + 0.9f * hot);
            lines.add(seen[a * 4], seen[a * 4 + 1], size, light, seen[a * 4] + 0.5f, seen[a * 4 + 1], size, light,
                    mix(m.color[0], m.color2[0], Math.min(1f, hot)), mix(m.color[1], m.color2[1], Math.min(1f, hot)),
                    mix(m.color[2], m.color2[2], Math.min(1f, hot)));
        }
        if (city > 0.05f && net.shape() == Network.CITY) {
            for (int tower = 0; tower < net.buildings; tower++) windows(m, tower, px);
        }
        for (int k = 0; k < net.packets; k++) spark(m, k, px);
        if (net.boltLight > 0.02f) bolt(m, px);
        facets.draw(w, h);
        lines.draw(w, h, lite ? 0.3f : 0.6f, false);
    }

    /** A pane between three points that are all linked to each other, as bright as the signals at its corners. */
    private void pane(Music m, int a, int b, int c) {
        if (glass < 0.02f || !facets.room() || net.shape() == Network.CITY || net.distance(b, c) > net.reach() * 0.85f) return;
        // Each pane has a time of its own to be glass, so only some of them are.
        float own = (a * 0.618f + b * 0.414f + c * 0.732f) % 1f;
        float there = glass * ease(1.6f * (float) Math.sin(time * (0.35f + 0.4f * own) + own * 40f) - 0.35f);
        if (there < 0.02f) return;
        for (int k = 0; k < 3; k++) {
            int i = k == 0 ? a : k == 1 ? b : c;
            float hot = Math.min(1f, net.heat[i]);
            float light = there * net.grown[a] * net.grown[b] * net.grown[c] * seen[i * 4 + 3] * (0.02f + 0.03f * level[i] + 0.09f * hot)
                    // Large panes right before the eye would be a wall.
                    / (0.6f + 0.4f * seen[i * 4 + 2] * seen[i * 4 + 2]);
            facets.corner(seen[i * 4], seen[i * 4 + 1], mix(m.color[0], m.color2[0], hot) * light,
                    mix(m.color[1], m.color2[1], hot) * light, mix(m.color[2], m.color2[2], hot) * light);
        }
    }

    /** Corners of a building's walls as seen from outside: bottom left, bottom right; those above are 4 more. */
    private static final int[][] WALLS = {{2, 3}, {1, 0}, {3, 1}, {0, 2}};

    /** Lit windows on the walls that face the eye, more of them the higher the building stands. */
    private void windows(Music m, int tower, float px) {
        float up = net.towers[tower];
        for (int wall = 0; wall < 4; wall++) {
            int a = tower * 8 + WALLS[wall][0];
            int b = tower * 8 + WALLS[wall][1];
            if (net.grown[a] < 0.5f || net.grown[b] < 0.5f) return;
            float ux = seen[b * 4] - seen[a * 4];
            float uy = seen[b * 4 + 1] - seen[a * 4 + 1];
            float vx = seen[(a + 4) * 4] - seen[a * 4];
            float vy = seen[(a + 4) * 4 + 1] - seen[a * 4 + 1];
            if (ux * vy - uy * vx <= 0f) continue;
            float tall = (float) Math.hypot(net.pos[(a + 4) * 3] - net.pos[a * 3], net.pos[(a + 4) * 3 + 1] - net.pos[a * 3 + 1]);
            int cols = net.wide[tower] > 0.24f ? 4 : net.wide[tower] > 0.17f ? 3 : 2;
            float gap = 0.92f / cols;
            int floors = Math.max(2, Math.min(14, (int) (tall / 0.135f)));
            for (int floor = 0; floor < floors; floor++) {
                float v = (floor + 0.6f) / (floors + 0.2f);
                for (int col = 0; col < cols; col++) {
                    float own = (tower * 0.37f + wall * 0.71f + floor * 0.618f + col * 0.414f) % 1f;
                    // Some go on and off in their own time, some with the music.
                    float on = ease(0.5f + 1.3f * (float) Math.sin(time * (0.2f + 0.5f * own) + own * 60f)) * (0.2f + 0.9f * up)
                            + ease((m.bass - 0.3f - 0.5f * own) * 3f) * 0.6f;
                    float light = on * city * net.grown[a] * 0.5f * (seen[a * 4 + 3] + seen[b * 4 + 3]);
                    if (light < 0.06f) continue;
                    float left = 0.04f + gap * (col + 0.2f);
                    wallSpot(a, b, left, v, 0);
                    wallSpot(a, b, left + gap * 0.6f, v, 4);
                    float half = px * 2.1f * seen[a * 4 + 2];
                    lines.add(spot[0], spot[1], half, light, spot[4], spot[5], half, light, mix(m.color2[0], 1f, 0.25f),
                            mix(m.color2[1], 0.9f, 0.25f), mix(m.color2[2], 0.7f, 0.25f));
                }
            }
        }
    }

    /** A place on the wall over a and b, u across and v up, on the screen. */
    private void wallSpot(int a, int b, float u, float v, int o) {
        for (int k = 0; k < 2; k++) {
            float low = mix(seen[a * 4 + k], seen[b * 4 + k], u);
            float high = mix(seen[(a + 4) * 4 + k], seen[(b + 4) * 4 + k], u);
            spot[o + k] = mix(low, high, v);
        }
    }

    private void spark(Music m, int k, float px) {
        int a = net.packetFrom[k];
        int b = net.packetTo[k];
        if (a == b || net.grown[a] <= 0f || net.grown[b] <= 0f) return;
        float head = Math.min(1f, net.packetAt[k]);
        float tail = Math.max(0f, head - 0.3f);
        float near = mix(seen[a * 4 + 2], seen[b * 4 + 2], head);
        float light = mix(seen[a * 4 + 3], seen[b * 4 + 3], head) * net.grown[a] * net.grown[b] * 1.25f;
        lines.add(mix(seen[a * 4], seen[b * 4], tail), mix(seen[a * 4 + 1], seen[b * 4 + 1], tail), px * near * 0.8f, 0f,
                mix(seen[a * 4], seen[b * 4], head), mix(seen[a * 4 + 1], seen[b * 4 + 1], head), px * near * 2.1f, light,
                m.color2[0], m.color2[1], m.color2[2]);
    }

    /** The bolt's way from point to point, jagged anew every frame. */
    private void bolt(Music m, float px) {
        for (int k = 0; k + 1 < net.boltLength; k++) {
            int a = net.bolt[k];
            int b = net.bolt[k + 1];
            float x = seen[a * 4];
            float y = seen[a * 4 + 1];
            float dx = seen[b * 4] - x;
            float dy = seen[b * 4 + 1] - y;
            for (int p = 1; p <= PIECES; p++) {
                float f = p / (float) PIECES;
                float off = p == PIECES ? 0f : (random.nextFloat() - 0.5f) * 0.28f;
                float tx = seen[a * 4] + dx * f - dy * off;
                float ty = seen[a * 4 + 1] + dy * f + dx * off;
                float light = net.boltLight * 1.2f;
                lines.add(x, y, px * 2.2f, light, tx, ty, px * 2.2f, light, m.color2[0], m.color2[1], m.color2[2]);
                x = tx;
                y = ty;
            }
        }
    }
}

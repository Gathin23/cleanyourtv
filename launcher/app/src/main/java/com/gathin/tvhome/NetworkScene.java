package com.gathin.tvhome;

import java.util.Random;

/** visualizer_network: a {@link Network} growing in space, its signals running along glowing links and bolts through it. */
final class NetworkScene extends Scene {
    private static final int MAX_LINES = 700;
    /** Links of one point at most, so a crowd stays a web. */
    private static final int MOST_LINKS = 6;
    private static final int PIECES = 4;

    private final Random random;
    private final Network net;
    private final GlowLines lines = new GlowLines(MAX_LINES);
    private final float[] seen = new float[Network.MAX * 4];
    private final float[] level = new float[Network.MAX];
    private float angle;

    NetworkScene(Random random) {
        this.random = random;
        net = new Network(random);
    }

    @Override void init(int width, int height) {
        lines.init();
    }

    @Override void release() {
        lines.release();
    }

    @Override float wipe() {
        return 0.38f;
    }

    @Override void update(Music m, float dt) {
        net.update(dt, m.energy, m.bass, m.beat, m.strength);
        angle += dt * (0.08f + 0.25f * m.energy);
        for (int i = 0; i < Network.MAX; i++) {
            float v = m.at(i * 0.618034f % 1f * 0.9f);
            level[i] += (v - level[i]) * rate(dt, v > level[i] ? 0.04f : 0.22f);
        }
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float tip = 0.35f * (float) Math.sin(angle * 0.6f);
        float ct = (float) Math.cos(tip);
        float st = (float) Math.sin(tip);
        float px = h / 1080f;
        for (int i = 0; i < Network.MAX; i++) {
            float x = net.pos[i * 3] * c + net.pos[i * 3 + 2] * s;
            float z = -net.pos[i * 3] * s + net.pos[i * 3 + 2] * c;
            float y = net.pos[i * 3 + 1] * ct - z * st;
            z = net.pos[i * 3 + 1] * st + z * ct;
            float near = 3.2f / Math.max(0.6f, 3.2f - z) * (1f + 0.04f * m.bass);
            seen[i * 4] = w / 2f + x * near * h * 0.46f;
            seen[i * 4 + 1] = h / 2f + y * near * h * 0.46f;
            seen[i * 4 + 2] = near;
            seen[i * 4 + 3] = Math.max(0.12f, Math.min(1.3f, near * near * 0.75f));
        }
        lines.begin();
        for (int a = 0; a < Network.MAX; a++) {
            if (net.grown[a] <= 0f) continue;
            float hot = net.heat[a];
            int links = 0;
            for (int b = a + 1; b < Network.MAX; b++) {
                if (net.grown[b] <= 0f) continue;
                float d = net.distance(a, b);
                if (d > Network.REACH || ++links > MOST_LINKS) continue;
                float tie = 1f - d / Network.REACH;
                float there = net.grown[a] * net.grown[b] * (float) Math.sqrt(tie);
                float la = there * seen[a * 4 + 3] * (0.14f + 0.45f * level[a] + 1.1f * hot);
                float lb = there * seen[b * 4 + 3] * (0.14f + 0.45f * level[b] + 1.1f * net.heat[b]);
                float t = Math.min(1f, 0.5f * (hot + net.heat[b]));
                lines.add(seen[a * 4], seen[a * 4 + 1], px * seen[a * 4 + 2] * (0.8f + 0.7f * hot), la,
                        seen[b * 4], seen[b * 4 + 1], px * seen[b * 4 + 2] * (0.8f + 0.7f * net.heat[b]), lb,
                        mix(m.color[0], m.color2[0], t), mix(m.color[1], m.color2[1], t), mix(m.color[2], m.color2[2], t));
            }
            float size = px * seen[a * 4 + 2] * net.grown[a] * (1.8f + 2.5f * level[a] + 2.5f * hot + m.bass);
            float light = seen[a * 4 + 3] * (0.4f + 0.7f * level[a] + 0.9f * hot);
            lines.add(seen[a * 4], seen[a * 4 + 1], size, light, seen[a * 4] + 0.5f, seen[a * 4 + 1], size, light,
                    mix(m.color[0], m.color2[0], Math.min(1f, hot)), mix(m.color[1], m.color2[1], Math.min(1f, hot)),
                    mix(m.color[2], m.color2[2], Math.min(1f, hot)));
        }
        if (net.boltLight > 0.02f) bolt(m, px);
        lines.draw(w, h, lite ? 0.3f : 0.6f, false);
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

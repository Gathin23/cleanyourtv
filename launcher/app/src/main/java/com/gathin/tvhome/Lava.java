package com.gathin.tvhome;

import java.util.Random;

/**
 * The wax of a lava lamp: bits that stick together, drag each other along and share their warmth, so that together they
 * flow. They warm up in a pool, rise, cool far from it and come back; some of it is behind the rest. The lamp comes in several
 * ways that turn into each other: one pool, one at either end, none, upside down, or a lamp that slowly turns over.
 * The picture is 1 high and aspect wide. No GL in here.
 */
final class Lava {
    /** In front. */
    static final int BLOBS = 34;
    static final int BACK = 12;
    private static final int ALL = BLOBS + BACK;
    static final int FAR = 5;
    static final int BUBBLES = 18;
    static final int STYLES = 5;
    static final int CLASSIC = 0;
    static final int BOTH = 1;
    static final int FREE = 2;
    static final int HONEY = 3;
    static final int TILT = 4;
    private static final float POOL = 0.1f;
    /** How many bits the drops have, in front and behind. */
    private static final int[] DROPS = {5, 4, 4, 3, 3, 3, 3, 2, 2, 2, 1, 1, 1, 3, 3, 2, 2, 1, 1};
    private static final float PACE = 0.38f;
    private static final float QUIET_S = 5f;

    /** By bit: x, y, radius and how warm, as the shader has it; those in front, behind, and far off. */
    final float[] data = new float[(ALL + FAR) * 4];
    /** By blob: the way it is stretched, and how much along that and across it. */
    final float[] shape = new float[BLOBS * 4];
    /** x, y and size of the bubbles; size 0 for none. */
    final float[] bubbles = new float[BUBBLES * 3];
    /** The way up. */
    float upX = 0f;
    float upY = 1f;
    /** How high the pools stand, at the foot and at the head, as a part of the height. */
    float pool = POOL;
    float pool2;
    /** 0 to 1 for a burst that is on. */
    float erupting;
    /** Ripples over the pools, 0 to 1, and where they are. */
    float ripple;
    float time;

    private final Random random;
    private final float[] vx = new float[ALL];
    private final float[] vy = new float[ALL];
    private final float[] size = new float[ALL];
    private final float[] lit = new float[ALL];
    private final int[] drop = new int[ALL];
    private final float[] warm = new float[ALL];
    /** The stretch as a direction that has no front or back, and how fast it changes. */
    private final float[] qx = new float[BLOBS];
    private final float[] qy = new float[BLOBS];
    private final float[] qvx = new float[BLOBS];
    private final float[] qvy = new float[BLOBS];
    private final float[] bubbleSpeed = new float[BUBBLES];
    private int style;
    private float angle = 1.5708f;
    private float angleTo = 1.5708f;
    private float gravity = 1f;
    private float both;
    private float middle;
    private float turning;
    private float styleFor = 14f;
    private float usual = 0.3f;
    private float quiet;
    private boolean placed;

    Lava(Random random) {
        this.random = random;
        for (int i = 0; i < ALL; i++) size[i] = (i < BLOBS ? 0.038f : 0.03f) + (i % 5 == 0 ? 0.03f : 0.02f) * random.nextFloat();
        int at = 0;
        for (int k = 0; k < DROPS.length; k++) {
            for (int c = 0; c < DROPS[k]; c++) drop[at++] = k;
        }
        time = random.nextFloat() * 50f;
    }

    int style() {
        return style;
    }

    void show(int style) {
        this.style = style;
        // Upright as soon as may be, or on its head; the shorter way round.
        angleTo = style == HONEY ? -1.5708f : 1.5708f;
        angleTo = angle + turn(angleTo - angle);
        styleFor = Scene.lasting(random, 18f);
    }

    void restart() {
        show(random.nextInt(STYLES));
        angle = angleTo;
    }

    private static float turn(float a) {
        return a - 6.2832f * Math.round(a / 6.2832f);
    }

    private void place(float aspect) {
        for (int i = 0; i < ALL; i++) {
            int o = i * 4;
            boolean with = i > 0 && drop[i] == drop[i - 1];
            data[o] = with ? data[o - 4] + 0.05f * (random.nextFloat() - 0.5f) : aspect * (0.06f + 0.88f * random.nextFloat());
            data[o + 1] = with ? data[o - 3] + 0.05f * (random.nextFloat() - 0.5f) : 0.05f + 0.9f * random.nextFloat();
            warm[i] = with ? warm[i - 1] : 0.2f + 0.6f * random.nextFloat();
        }
        for (int i = 0; i < FAR; i++) {
            int o = (ALL + i) * 4;
            data[o] = aspect * random.nextFloat();
            data[o + 1] = random.nextFloat();
            data[o + 2] = 0.07f + 0.06f * random.nextFloat();
            data[o + 3] = 0.6f + 0.8f * random.nextFloat();
        }
        for (int i = 0; i < BUBBLES; i++) bubbles[i * 3 + 2] = 0f;
        placed = true;
    }

    void update(Scene.Music m, float dt, float aspect) {
        if (!placed) place(aspect);
        // Wax takes its time: it hardly minds the speed that is set.
        float clock = Math.min(0.05f, dt / m.speed);
        dt = clock * PACE * (float) Math.pow(m.speed, 0.35);
        time += dt * (0.6f + 0.35f * m.energy);
        styleFor -= m.hurry ? clock * Scene.HURRY : clock;
        if (styleFor <= 0 && (m.beat || styleFor < -4f)) show((style + 1 + (m.hurry ? 0 : random.nextInt(STYLES - 1))) % STYLES);
        change(m, dt);
        boolean burst = burst(m, clock);
        float hit = m.beat ? m.strength : 0f;
        if (m.beat) kick(m, hit);
        float mid = m.at(0.4f);
        // Less far from the foot to the head when it lies on its side.
        float half = Math.abs(upX) * aspect / 2 + Math.abs(upY) * 0.5f;
        float drag = (float) Math.exp(-dt / 0.9f);
        for (int i = 0; i < ALL; i++) {
            int o = i * 4;
            float x = data[o];
            float y = data[o + 1];
            boolean front = i < BLOBS;
            // Every other one belongs to the pool at the head when there are two.
            float way = drop[i] % 2 == 0 ? 1f : 1f - 2f * both;
            float from = (x - aspect / 2) * upX + (y - 0.5f) * upY;
            float up = half + from * way;
            float band = m.at(drop[i] * 0.618f % 1f * 0.7f);
            lit[i] += (band - lit[i]) * Scene.rate(dt, band > lit[i] ? 0.04f : 0.25f);
            float foot = Scene.ease((0.26f - up) / 0.14f);
            float head = Scene.ease((up - (2 * half - 0.3f)) / 0.16f);
            // Hot places wander along the foot, so wax goes up in bunches.
            float across = (x - aspect / 2) * -upY + (y - 0.5f) * upX;
            float spot = 0.5f + 0.5f * (float) Math.sin(across * 5f + (front ? 0f : 2f) + 1.4f * Math.sin(time * 0.37f) + time * 0.21f);
            float heat = middle * (0.02f + 0.5f * lit[i] + 0.25f * m.bass)
                    + foot * (0.25f + 0.35f * m.bass + 0.4f * lit[i] + 0.2f * m.energy) * (0.35f + 0.7f * spot * spot) * (0.45f + 1.1f * (drop[i] * 0.381f % 1f));
            warm[i] += dt * (heat - head * (0.35f + 0.4f * m.energy) - 0.035f);
            if (burst && up < 0.45f) warm[i] = 1f;
            float lift = (warm[i] - 0.45f) * 2f * (0.2f + 0.16f * m.energy + 0.4f * erupting) * gravity * way * (front ? 1f : 0.7f);
            float ax = upX * lift;
            float ay = upY * lift;
            // Without a way down they hang together in the middle, loosely.
            ax += (aspect / 2 - x) * 0.32f * middle;
            ay += (0.5f - y) * 0.6f * middle;
            // The liquid turns over slowly, more so with more in the middle of the sound.
            float stir = 0.04f + 0.06f * mid + 0.02f * m.energy;
            ax += stir * (float) (Math.sin(y * 5.3f + time * 1.1f) + 0.6 * Math.sin(y * 9.1f - time * 1.7f + i * 0.1f));
            ay += stir * 0.5f * (float) (Math.sin(x * 4.1f - time * 0.9f) + 0.6 * Math.sin(x * 7.7f + time * 1.3f));
            float share = 0f;
            for (int j = front ? 0 : BLOBS; j < (front ? BLOBS : ALL); j++) {
                if (j == i) continue;
                float dx = x - data[j * 4];
                float dy = y - data[j * 4 + 1];
                float d = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
                float reach = size[i] + size[j];
                boolean own = drop[j] == drop[i];
                float push = 0f;
                if (d < reach * 0.75f) {
                    push = 2.4f * (1f - d / (reach * 0.75f));
                } else if (own && d < 0.6f) {
                    // A drop holds together, the more the further it is pulled apart.
                    push = -0.55f * Scene.ease((d / reach - 0.75f) / 0.9f);
                } else if (!own && d < reach * 2.6f) {
                    // Others go their own way, unless they are pressed together.
                    push = 0.14f * Scene.ease((2.6f - d / reach) / 1.2f);
                } else if (!own && d < 0.7f) {
                    // So that it is not all on the one side.
                    push = 0.012f * (1f - d / 0.7f);
                }
                ax += dx / d * push;
                ay += dy / d * push;
                if (own && d < reach * 2.5f || d < reach) {
                    // Drags the others along, and warms them.
                    float near = own ? 1f - d / (reach * 2.5f) : 0.3f * (1f - d / reach);
                    ax += (vx[j] - vx[i]) * 1.6f * near;
                    ay += (vy[j] - vy[i]) * 1.6f * near;
                    share += (warm[j] - warm[i]) * near;
                }
            }
            warm[i] = Math.max(0f, Math.min(1f, warm[i] + share * 0.6f * dt));
            float in = size[i] * 0.6f;
            ax += wall(x, in, aspect);
            ay += wall(y, in, 1f);
            vx[i] = (vx[i] + ax * dt) * drag;
            vy[i] = (vy[i] + ay * dt) * drag;
            float speed = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i]);
            if (speed > 0.9f) {
                vx[i] *= 0.9f / speed;
                vy[i] *= 0.9f / speed;
            }
            data[o] = Math.max(-0.15f, Math.min(aspect + 0.15f, x + vx[i] * dt));
            data[o + 1] = Math.max(-0.15f, Math.min(1.15f, y + vy[i] * dt));
            data[o + 2] = size[i] * (1f + 0.04f * Math.min(1f, m.bass) + 0.06f * lit[i]);
            data[o + 3] = warm[i];
            if (front) stretch(i, speed, dt);
        }
        far(m, dt, aspect);
        bubble(m, dt, aspect);
    }

    private static float wall(float at, float in, float end) {
        return at < in ? (in - at) * 8f : at > end - in ? (end - in - at) * 8f : 0f;
    }

    /** Towards what the style has, all of it slowly. */
    private void change(Scene.Music m, float dt) {
        float slow = Scene.rate(dt, m.hurry ? 0.9f : 2.2f);
        boolean free = style == FREE;
        gravity += ((free ? 0f : 1f) - gravity) * slow;
        middle += ((free ? 1f : 0f) - middle) * slow;
        both += ((style == BOTH ? 1f : 0f) - both) * slow;
        pool += ((free ? -0.25f : POOL * (style == HONEY ? 1.4f : 1f) + 0.03f * m.bass) - pool) * slow;
        pool2 += ((style == BOTH ? POOL : -0.25f) - pool2) * slow;
        turning += ((style == TILT ? 0.2f + 0.08f * m.energy : 0f) - turning) * slow;
        angle += turning * dt;
        if (style == TILT) angleTo = angle;
        angle += (angleTo - angle) * Scene.rate(dt, m.hurry ? 1f : 2.5f);
        upX = (float) Math.cos(angle);
        upY = (float) Math.sin(angle);
        ripple *= (float) Math.exp(-dt / 0.7f);
        erupting *= (float) Math.exp(-dt / 1.4f);
    }

    /** After a quiet while the first that is loud again sets all of it off. */
    private boolean burst(Scene.Music m, float dt) {
        usual += (m.energy - usual) * Scene.rate(dt, 12f);
        if (m.energy < usual * 0.75f || m.energy < 0.12f) {
            quiet = Math.min(QUIET_S, quiet + dt);
        } else if (quiet >= QUIET_S && m.beat && m.energy > usual * 1.05f) {
            quiet = 0f;
            erupting = 1f;
            ripple = 1f;
            return true;
        } else if (m.energy > usual) {
            quiet = Math.max(0f, quiet - dt * 0.5f);
        }
        return false;
    }

    /** Jelly that has been given a knock; what hangs together comes apart when it is a hard one. */
    private void kick(Scene.Music m, float hit) {
        ripple = Math.max(ripple, 0.1f + 0.25f * hit);
        for (int i = 0; i < BLOBS; i++) {
            float a = random.nextFloat() * 6.2832f;
            float by = (0.8f + 1.8f * hit) * (0.5f + 0.5f * random.nextFloat());
            qvx[i] += (float) Math.cos(a) * by * 0.35f;
            qvy[i] += (float) Math.sin(a) * by * 0.35f;
            // In the foot it is a push up, whichever way that is.
            float away = warm[i] * hit * 0.035f * gravity * (drop[i] % 2 == 0 ? 1f : 1f - 2f * both);
            vx[i] += upX * away;
            vy[i] += upY * away;
            for (int j = 0; j < i; j++) {
                float dx = data[i * 4] - data[j * 4];
                float dy = data[i * 4 + 1] - data[j * 4 + 1];
                float d = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
                if (d > size[i] + size[j] || hit < 0.35f) continue;
                float apart = 0.025f * hit * (0.6f + middle) / d;
                vx[i] += dx * apart;
                vy[i] += dy * apart;
                vx[j] -= dx * apart;
                vy[j] -= dy * apart;
            }
        }
    }

    private void stretch(int i, float speed, float dt) {
        float much = Math.min(0.3f, speed * 1.1f);
        float c = speed > 1e-4f ? vx[i] / speed : 1f;
        float s = speed > 1e-4f ? vy[i] / speed : 0f;
        float toX = much * (c * c - s * s);
        float toY = much * 2f * c * s;
        qvx[i] = (qvx[i] + (toX - qx[i]) * 55f * dt) * (float) Math.exp(-dt * 2.8f);
        qvy[i] = (qvy[i] + (toY - qy[i]) * 55f * dt) * (float) Math.exp(-dt * 2.8f);
        qx[i] += qvx[i] * dt;
        qy[i] += qvy[i] * dt;
        float q = (float) Math.sqrt(qx[i] * qx[i] + qy[i] * qy[i]);
        if (q > 0.55f) {
            qx[i] *= 0.55f / q;
            qy[i] *= 0.55f / q;
            q = 0.55f;
        }
        double a = Math.atan2(qy[i], qx[i]) / 2;
        shape[i * 4] = (float) Math.cos(a);
        shape[i * 4 + 1] = (float) Math.sin(a);
        shape[i * 4 + 2] = (float) Math.exp(q);
        shape[i * 4 + 3] = (float) Math.exp(-q * 0.7f);
    }

    /** Far off and small, up and round again. */
    private void far(Scene.Music m, float dt, float aspect) {
        float speed = 0.02f + 0.07f * m.energy;
        for (int i = 0; i < FAR; i++) {
            int o = (ALL + i) * 4;
            data[o] += dt * speed * data[o + 3] * upX * gravity + dt * 0.02f * (float) Math.sin(time * 0.4f + i * 2f);
            data[o + 1] += dt * speed * data[o + 3] * upY * gravity + dt * 0.02f * (float) Math.cos(time * 0.3f + i);
            float r = data[o + 2] * 1.6f;
            data[o] = round(data[o], -r, aspect + r);
            data[o + 1] = round(data[o + 1], -r, 1 + r);
        }
    }

    private static float round(float v, float from, float to) {
        return v < from ? to : v > to ? from : v;
    }

    /** Little ones that the high notes shake loose. */
    private void bubble(Scene.Music m, float dt, float aspect) {
        float high = m.at(0.85f);
        for (int i = 0; i < BUBBLES; i++) {
            int o = i * 3;
            if (bubbles[o + 2] <= 0f) {
                if (random.nextFloat() > dt * (0.08f + 1.4f * high)) continue;
                bubbles[o] = aspect * random.nextFloat();
                bubbles[o + 1] = random.nextFloat();
                if (gravity > 0.5f) {
                    // From the foot, all along it.
                    float half = Math.abs(upX) * aspect / 2 + Math.abs(upY) * 0.5f;
                    float back = (bubbles[o] - aspect / 2) * upX + (bubbles[o + 1] - 0.5f) * upY + half - 0.06f;
                    bubbles[o] -= back * upX;
                    bubbles[o + 1] -= back * upY;
                }
                bubbles[o + 2] = 0.004f + 0.007f * random.nextFloat();
                bubbleSpeed[i] = 0.1f + 0.16f * random.nextFloat();
                continue;
            }
            float rise = bubbleSpeed[i] * (0.5f + m.energy) * dt;
            bubbles[o] += rise * (upX + 0.35f * (float) Math.sin(time * 3f + i));
            bubbles[o + 1] += rise * (upY + 0.35f * (float) Math.cos(time * 2.6f + i));
            if (bubbles[o] < -0.05f || bubbles[o] > aspect + 0.05f || bubbles[o + 1] < -0.05f || bubbles[o + 1] > 1.05f) bubbles[o + 2] = 0f;
        }
    }
}

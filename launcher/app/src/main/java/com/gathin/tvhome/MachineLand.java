package com.gathin.tvhome;

/**
 * What is outside the machine's tunnels: a yard with factories, robots on parade, insects and walkers, the hall where the
 * robots are made, and a depth full of wheels. Everything is put together out of the same few parts. No GL in here.
 */
final class MachineLand {
    private static final float LONG = Machine.LONG;
    private static final float GROUND = -2.6f;
    private static final int INSECTS = 6;

    private final Machine m;
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    /** Whose place and turn at() uses: x, y, z, the way it looks, and its size. */
    private float ox;
    private float oy;
    private float oz;
    private float yawC = 1f;
    private float yawS;
    private float pitchC = 1f;
    private float pitchS;
    private float size = 1f;

    MachineLand(Machine machine) {
        m = machine;
    }

    private void stand(float x, float y, float z, float yaw, float pitch, float s) {
        ox = x;
        oy = y;
        oz = z;
        yawC = (float) Math.cos(yaw);
        yawS = (float) Math.sin(yaw);
        pitchC = (float) Math.cos(pitch);
        pitchS = (float) Math.sin(pitch);
        size = s;
    }

    /** From its own right, up and front to the world. */
    private void at(float[] out, float x, float y, float z) {
        float y1 = y * pitchC + z * pitchS;
        float z1 = z * pitchC - y * pitchS;
        out[0] = ox + size * (x * yawC + z1 * yawS);
        out[1] = oy + size * y1;
        out[2] = oz + size * (z1 * yawC - x * yawS);
    }

    private void limb(Machine.Parts to, int mesh, float x0, float y0, float z0, float x1, float y1, float z1, float wide, float thick, float base,
            float glow, float accent) {
        at(p, x0, y0, z0);
        at(q, x1, y1, z1);
        m.limb(to, mesh, p, q, wide * size, thick * size, base, glow, accent);
    }

    private void ball(Machine.Parts to, float x, float y, float z, float r, float base, float glow, float accent) {
        at(p, x, y, z);
        m.ball(to, p[0], p[1], p[2], r * size, r * size, r * size, base, glow, accent);
    }

    void ground(Machine.Parts to, float z) {
        m.box(to, 0, GROUND - 0.1f, z + LONG / 2, 34f, 0.1f, LONG / 2, 0.3f, 0, 0);
        for (int k = 0; k < 3; k++) m.box(to, 0, GROUND + 0.02f, z + (k + 0.5f) * LONG / 3, 34f, 0.03f, 0.1f, 0.6f, 0, 0);
        for (int s = -1; s <= 1; s += 2) {
            // In pieces, so they follow the bend.
            for (int k = 0; k < 4; k++) m.box(to, s * 2.1f, GROUND + 0.08f, z + (k + 0.5f) * LONG / 4, 0.09f, 0.08f, LONG / 8, 0.75f, 0, 0);
        }
    }

    /** Where a tunnel ends or begins in the open: the wall it is in. */
    void portal(Machine.Parts to, float z) {
        for (int s = -1; s <= 1; s += 2) m.box(to, s * 10f, 1f, z, 6.6f, 5f, 0.35f, 0.5f, 0, 0);
        m.box(to, 0, 4.6f, z, 3.5f, 2f, 0.35f, 0.5f, 0, 0);
        m.facing(to, MachineMesh.RING_GEAR, 0, 0, z, 3.5f, 0.5f, m.turn * 0.3f, 0.8f, 0, 0);
    }

    void yard(Machine.Parts to, float z, int n, boolean near) {
        ground(to, z);
        for (int s = -1; s <= 1; s += 2) {
            int which = Math.floorMod(n * 5 + s * 2, 7);
            float x = s * (8.5f + which % 3);
            float high = 2f + 0.5f * (which % 4);
            m.box(to, x, GROUND + high / 2, z + 5f, 3f, high / 2, 4f, 0.55f + 0.05f * (which % 3), 0, 0);
            // A roof like a saw.
            for (int k = 0; k < 4; k++) {
                float at = z + 1.6f + k * 2f;
                set(p, x, GROUND + high + 0.05f, at);
                set(q, x, GROUND + high + 1.1f, at + 1.5f);
                m.limb(to, MachineMesh.BOX, p, q, 3f, 0.08f, 0.75f, 0, 0);
            }
            for (int w = 0; w < (near ? 4 : 0); w++) {
                float v = m.lamp(w + (s > 0 ? 1 : 0));
                m.box(to, x - s * 3.02f, GROUND + high * 0.55f, z + 2f + w * 2f, 0.05f, 0.35f, 0.55f, 0.3f, 0.1f + 0.8f * v, 1f);
            }
            float cx = x + s * 1.2f;
            float top = GROUND + high + 3.4f + which % 2;
            m.upright(to, cx, (GROUND + top) / 2, z + 10.5f, 0.55f, (top - GROUND) / 2, 0.7f, 0);
            m.upright(to, cx, top, z + 10.5f, 0.7f, 0.18f, 0.95f, 0);
            for (int k = near ? 0 : 2; k < 4; k++) {
                float u = (m.time * 0.16f + k * 0.25f + which * 0.1f) % 1f;
                float r = (0.35f + 1.3f * u) * Math.min(1f, (1f - u) * 4f) * (0.8f + 0.5f * m.hit());
                m.ball(to, cx + s * u * 1.2f + 0.3f * (float) Math.sin(u * 7f + k), top + 0.3f + 3.6f * u, z + 10.5f + u * 2.5f, r, r, r, 0.55f + 0.3f * u, 0, 0);
            }
            // Half in the ground.
            m.across(to, MachineMesh.GEAR, s * (4.9f + which % 2), GROUND - 0.3f, z + 7f + which * 0.5f, 2.2f + 0.25f * (which % 3), 0.3f,
                    m.turn * 0.4f * s, 0.9f, 0);
        }
        // A bridge with something that hangs from it and goes from the one side to the other.
        for (int s = -1; s <= 1; s += 2) m.box(to, s * 4f, 0.6f, z + 12.5f, 0.16f, 3.2f, 0.16f, 0.6f, 0, 0);
        m.box(to, 0, 3.8f, z + 12.5f, 4.3f, 0.2f, 0.25f, 0.7f, 0, 0);
        float hang = 2.6f * (float) Math.sin(m.time * 0.6f + n);
        m.box(to, hang, 3.2f, z + 12.5f, 0.04f, 0.5f, 0.04f, 0.7f, 0, 0);
        m.box(to, hang, 2.5f, z + 12.5f, 0.4f, 0.28f, 0.4f, 0.9f, 0, 0);
    }

    void parade(Machine.Parts to, float z, int n, boolean near) {
        ground(to, z);
        for (int k = 0; k < 2; k++) {
            for (int s = -1; s <= 1; s += 2) {
                int which = n * 2 + k;
                robot(to, s * 3f, z + (k + 0.5f) * LONG / 2, s > 0 ? -2.5f : 2.5f, 1.5f, which + (s > 0 ? 1 : 0), near);
                if (!near || k == 1) continue;
                robot(to, s * 7.5f, z + (k + 0.1f) * LONG / 2, s > 0 ? -2.3f : 2.3f, 2.6f, which, false);
            }
        }
    }

    /** One that marches on the spot, its arms going up with the beats. yaw is the way it looks, 0 for ahead. */
    void robot(Machine.Parts to, float x, float z, float yaw, float s, int which, boolean all) {
        float step = (float) Math.sin(m.march + (which % 2) * 3.1416f);
        float up = m.strokeOf(which);
        float b = 0.06f * (float) Math.cos(m.march * 2f);
        stand(x, GROUND + 0.02f, z, yaw, 0, s);
        whole(to);
        for (int k = -1; k <= 1; k += 2) {
            float swing = step * k;
            float raise = Math.max(0f, swing);
            float kx = k * 0.26f;
            float ky = 0.6f + 0.16f * raise + b * 0.5f;
            float kz = 0.1f + 0.26f * raise;
            float fy = 0.14f + 0.26f * raise;
            float fz = 0.1f * raise - 0.12f * Math.max(0f, -swing);
            limb(to, MachineMesh.CYLINDER, k * 0.22f, 1.12f + b, 0, kx, ky, kz, 0.17f, 0.17f, 0.6f, 0, 0);
            limb(to, MachineMesh.CYLINDER, kx, ky + 0.05f, kz, kx, fy, fz, 0.2f, 0.2f, 0.9f, 0, 0);
            limb(to, MachineMesh.BOX, kx, fy - 0.04f, fz - 0.18f, kx, fy - 0.04f, fz + 0.38f, 0.19f, 0.1f, 0.7f, 0, 0);
            // The arms: down and swinging, or up with bent elbows.
            float ex = k * (0.8f + 0.1f * up);
            float ey = 1.5f + 0.3f * up + b;
            float ez = 0.05f - 0.22f * swing * (1f - up);
            float hx = k * (0.78f - 0.02f * up);
            float hy = 1.06f + 1.2f * up + b;
            float hz = 0.2f - 0.4f * swing * (1f - up);
            limb(to, MachineMesh.CYLINDER, k * 0.58f, 1.9f + b, 0, ex, ey, ez, 0.14f, 0.14f, 0.6f, 0, 0);
            limb(to, MachineMesh.CYLINDER, ex, ey, ez, hx, hy, hz, 0.18f, 0.18f, 0.9f, 0, 0);
            ball(to, hx, hy + (hy > ey ? 0.06f : -0.06f), hz, 0.18f, 0.7f, 0, 0);
            ball(to, k * 0.58f, 1.92f + b, 0, 0.24f, 0.9f, 0, 0);
            if (!all) continue;
            ball(to, kx, ky, kz + 0.04f, 0.2f, 0.75f, 0, 0);
            ball(to, ex, ey, ez, 0.18f, 0.7f, 0, 0);
            limb(to, MachineMesh.CYLINDER, k * 0.34f, 2.52f + b, 0, k * 0.46f, 2.52f + b, 0, 0.13f, 0.13f, 0.7f, 0, 0);
        }
        // Hips, belly, chest and shoulders, each reaching into the next.
        limb(to, MachineMesh.BOX, 0, 1.0f + b, 0, 0, 1.22f + b, 0, 0.36f, 0.22f, 0.6f, 0, 0);
        limb(to, MachineMesh.CYLINDER, 0, 1.18f + b, 0, 0, 1.5f + b, 0, 0.3f, 0.24f, 0.45f, 0, 0);
        limb(to, MachineMesh.BOX, 0, 1.42f + b, 0.02f, 0, 2.06f + b, 0.02f, 0.5f, 0.3f, 0.85f, 0, 0);
        limb(to, MachineMesh.CYLINDER, 0, 2.02f + b, 0, 0, 2.26f + b, 0, 0.16f, 0.16f, 0.45f, 0, 0);
        // A head like a bucket, with one wide eye and a mouth of bars.
        limb(to, MachineMesh.CYLINDER, 0, 2.2f + b, 0, 0, 2.66f + b, 0, 0.36f, 0.34f, 0.95f, 0, 0);
        ball(to, 0, 2.66f + b, 0, 0.35f, 0.95f, 0, 0);
        limb(to, MachineMesh.BOX, -0.25f, 2.56f + b, 0.27f, 0.25f, 2.56f + b, 0.27f, 0.1f, 0.12f, 0.3f, 0.5f + 0.5f * m.hit(), 1f);
        if (!all) {
            loose(to);
            return;
        }
        for (int k = -1; k <= 1; k++) limb(to, MachineMesh.BOX, k * 0.1f, 2.26f + b, 0.34f, k * 0.1f, 2.38f + b, 0.34f, 0.03f, 0.04f, 0.15f, 0, 0);
        limb(to, MachineMesh.BOX, 0, 2.95f + b, 0, 0, 3.3f + b, 0, 0.025f, 0.025f, 0.8f, 0, 0);
        ball(to, 0, 3.32f + b, 0, 0.07f, 0.3f, 0.45f + 0.5f * m.hit(), 1f);
        // What drives it, in its chest.
        at(p, 0, 1.76f + b, 0.32f);
        at(q, 0, 1.76f + b, 0.42f);
        m.spun(to, MachineMesh.SMALL_GEAR, p, q, 0.25f * s, m.turn * 2f, 0.55f, 0, 0);
        loose(to);
    }

    /** What comes now is of the one that stands here, and stays together. */
    private void whole(Machine.Parts to) {
        to.whole(true, ox, oy, oz);
    }

    private void loose(Machine.Parts to) {
        to.whole(false, 0, 0, 0);
    }

    void swarm(Machine.Parts to, float z, int n, boolean near) {
        ground(to, z);
        int which = Math.floorMod(n, 4);
        float s = n % 2 == 0 ? 1f : -1f;
        walker(to, s * (6.5f + which), z + LONG / 2, n);
        // Stalks of pipe with a lamp on them.
        for (int k = 0; k < (near ? 5 : 2); k++) {
            float x = ((n * 3 + k * 7) % 11 - 5) * 2.1f;
            if (Math.abs(x) < 2.2f) x += 5f;
            float at = z + (k + 0.5f) * LONG / 5;
            float high = 1.2f + (n + k * 3) % 4 * 0.5f;
            float lean = 0.3f * (float) Math.sin(m.time * 0.9f + k + n);
            set(p, x, GROUND, at);
            set(q, x + lean, GROUND + high, at);
            m.limb(to, MachineMesh.CYLINDER, p, q, 0.07f, 0.07f, 0.7f, 0, 0);
            float r = 0.2f + 0.12f * m.lamp(k);
            m.ball(to, x + lean, GROUND + high + 0.15f, at, r, r, r, 0.3f, 0.15f + 0.8f * m.lamp(k), 1f);
        }
    }

    /** On eight legs, a large thing that goes its own way. */
    private void walker(Machine.Parts to, float x, float z, int n) {
        float go = m.march * 0.5f + n;
        float bob = 0.12f * (float) Math.sin(go * 2f) + 0.25f * m.hit();
        stand(x, GROUND, z + 1.5f * (float) Math.sin(m.time * 0.2f + n), 2.6f + 0.4f * (float) Math.sin(m.time * 0.3f + n), 0, 1.5f);
        whole(to);
        for (int k = 0; k < 8; k++) {
            int side = k < 4 ? -1 : 1;
            float a = (k % 4 - 1.5f) * 0.55f;
            float lift = Math.max(0f, (float) Math.sin(go + (k % 2) * 3.1416f + (side > 0 ? 1.6f : 0)));
            float reach = 1.75f;
            float fx = side * reach * (float) Math.cos(a);
            float fz = reach * (float) Math.sin(a) * 1.2f + 0.3f * (float) Math.cos(go + (k % 2) * 3.1416f);
            float kx = fx * 0.62f;
            float kz = fz * 0.62f;
            limb(to, MachineMesh.BOX, side * 0.4f, 1.4f + bob, fz * 0.15f, kx, 2.1f + 0.3f * lift + bob * 0.5f, kz, 0.07f, 0.09f, 0.7f, 0, 0);
            limb(to, MachineMesh.BOX, kx, 2.1f + 0.3f * lift + bob * 0.5f, kz, fx, 0.45f * lift, fz, 0.06f, 0.06f, 0.95f, 0, 0);
        }
        at(p, 0, 1.45f + bob, -0.5f);
        m.ball(to, p[0], p[1], p[2], 1.0f, 0.75f, 1.2f, 0.75f, 0, 0);
        ball(to, 0, 1.4f + bob, 0.5f, 0.45f, 0.9f, 0, 0);
        for (int e = -1; e <= 1; e++) ball(to, e * 0.2f, 1.55f + bob - 0.06f * Math.abs(e), 0.86f, 0.12f, 0.3f, 0.5f + 0.5f * m.hit(), 1f);
        at(p, 0, 2.05f + bob, -0.5f);
        at(q, 0, 2.2f + bob, -0.5f);
        m.spun(to, MachineMesh.GEAR, p, q, 0.75f, m.turn, 0.8f, 0, 0);
        loose(to);
    }

    /** They go along with the one flying, round about. much is how much of them there is. */
    void insects(Machine.Parts to, float much) {
        if (much <= 0.02f) return;
        for (int i = 0; i < INSECTS; i++) {
            float t = m.time * (0.5f + 0.06f * i) + i * 2.4f;
            float far = 4.5f + 2.2f * i + 3f * (float) Math.sin(t * 0.43f) + (1f - much) * 40f;
            float wide = 1.2f + far * 0.3f;
            float x = wide * (float) Math.sin(t * 0.83f + i);
            float y = 1f + (0.5f + 0.13f * far) * (float) Math.sin(t * 1.07f + i * 1.7f) * 0.7f + 0.25f * m.hit() * (float) Math.sin(i * 5f);
            float vx = wide * 0.83f * (float) Math.cos(t * 0.83f + i);
            insect(to, x, y, far, (float) Math.atan2(vx, 1.8f) + (i % 3 == 0 ? 3.1416f : 0f), 0.2f * (float) Math.cos(t * 1.07f + i * 1.7f),
                    0.75f + 0.2f * (i % 3), i);
        }
    }

    /** Of three kinds: a fly, a beetle with its shell open, and a long one with long wings. */
    private void insect(Machine.Parts to, float x, float y, float z, float yaw, float pitch, float s, int i) {
        stand(x, y, z, yaw, pitch, s);
        int type = i % 3;
        whole(to);
        float flap = (float) Math.sin(m.time * 15f + i * 2f);
        ball(to, 0, 0, 0, 0.36f, 0.75f, 0, 0);
        ball(to, 0, 0.04f, 0.5f, 0.25f, 0.9f, 0, 0);
        for (int e = -1; e <= 1; e += 2) {
            ball(to, e * 0.17f, 0.12f, 0.62f, 0.14f, 0.35f, 0.45f + 0.5f * m.lamp(i), 1f);
            limb(to, MachineMesh.BOX, e * 0.08f, 0.2f, 0.68f, e * 0.3f, 0.45f, 1.05f, 0.018f, 0.018f, 0.8f, 0, 0);
            float wing = type == 2 ? 1.7f : 1.15f;
            float lift = (type == 1 ? 0.35f : 0.1f) + 0.55f * flap;
            limb(to, MachineMesh.BOX, e * 0.15f, 0.25f, 0.05f, e * wing, 0.25f + lift * wing, -0.15f, type == 2 ? 0.16f : 0.26f, 0.015f, 1f, 0.08f, 0);
            if (type != 1) limb(to, MachineMesh.BOX, e * 0.15f, 0.22f, -0.2f, e * wing * 0.8f, 0.22f - 0.3f * flap + 0.2f, -0.75f, 0.14f, 0.015f, 0.85f, 0.05f, 0);
            else limb(to, MachineMesh.BOX, e * 0.1f, 0.3f, 0.2f, e * 0.75f, 0.7f, -0.7f, 0.3f, 0.05f, 0.65f, 0, 0);
            if (z > 14f) continue;
            for (int l = -1; l <= 1; l++) {
                limb(to, MachineMesh.BOX, e * 0.2f, -0.2f, l * 0.2f, e * 0.5f, -0.6f, l * 0.35f - 0.15f, 0.03f, 0.03f, 0.6f, 0, 0);
            }
        }
        int rings = type == 2 ? 5 : 2;
        for (int r = 0; r < rings; r++) {
            float back = -0.45f - r * 0.36f;
            float wag = 0.05f * r * (float) Math.sin(m.time * 4f + i - r * 0.7f);
            ball(to, wag, -0.05f * r, back, (type == 2 ? 0.22f : 0.4f) - 0.03f * r, r % 2 == 0 ? 0.55f : 0.9f, 0, 0);
        }
        loose(to);
    }

    /** Wide and high, where robots come along on a belt and arms put them together. */
    void assembly(Machine.Parts to, float z, int n, boolean near) {
        ground(to, z);
        float wide = 8.5f;
        float high = 5f;
        for (int s = -1; s <= 1; s += 2) {
            m.box(to, s * wide, (high + GROUND) / 2, z + LONG / 2, 0.15f, (high - GROUND) / 2, LONG / 2, 0.3f, 0, 0);
            for (int k = 0; k < 2; k++) {
                m.box(to, s * (wide - 0.5f), (high + GROUND) / 2, z + k * 7f, 0.25f, (high - GROUND) / 2, 0.3f, 0.6f, 0, 0);
                set(p, s * (wide - 0.6f), high - 1.6f, z + k * 7f);
                set(q, s * 3f, high - 0.1f, z + k * 7f);
                m.limb(to, MachineMesh.BOX, p, q, 0.12f, 0.12f, 0.6f, 0, 0);
                m.box(to, s * (wide - 0.3f), 1.2f, z + 3.5f + k * 7f, 0.06f, 0.5f, 1.6f, 0.3f, 0.1f + 0.75f * m.lamp(k * 2 + (s > 0 ? 1 : 0)), 1f);
            }
        }
        for (int k = 0; k < 2; k++) m.box(to, 0, high, z + k * 7f, wide, 0.18f, 0.22f, 0.6f, 0, 0);
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 3.4f;
            m.box(to, x, GROUND + 0.45f, z + LONG / 2, 0.85f, 0.1f, LONG / 2, 0.5f, 0, 0);
            float gap = LONG / 4;
            for (int k = 0; k < 4; k++) {
                float at = z + (k + (m.belt / gap) % 1f) * gap;
                m.upright(to, x, GROUND + 1.05f, at, 0.42f, 0.42f, 0.8f, 0);
                if (near) m.ball(to, x, GROUND + 1.75f, at, 0.26f, 0.26f, 0.26f, 0.95f, 0, 0);
            }
            for (int k = 0; k < 3; k++) arm(to, s * 5.6f, z + (k + 0.5f) * LONG / 3, s, n * 3 + k);
        }
    }

    private void arm(Machine.Parts to, float x, float z, float s, int which) {
        float down = m.strokeOf(which);
        float swing = 0.9f * (float) Math.sin(m.time * 1.1f + which * 1.9f);
        float by = GROUND + 0.5f;
        m.upright(to, x, by - 0.1f, z, 0.45f, 0.4f, 0.6f, 0);
        float ex = x - s * 0.4f;
        float ey = by + 1.9f - 0.2f * down;
        float ez = z + swing * 0.3f;
        set(p, x, by + 0.2f, z);
        set(q, ex, ey, ez);
        m.limb(to, MachineMesh.BOX, p, q, 0.17f, 0.2f, 0.85f, 0, 0);
        m.ball(to, ex, ey, ez, 0.24f, 0.24f, 0.24f, 0.7f, 0, 0);
        float hx = x - s * 1.9f;
        float hy = by + 1.6f - 0.6f * down;
        float hz = z + swing;
        set(p, ex, ey, ez);
        set(q, hx, hy, hz);
        m.limb(to, MachineMesh.BOX, p, q, 0.11f, 0.13f, 0.95f, 0, 0);
        // Where it welds.
        m.box(to, hx, hy - 0.1f, hz, 0.06f + 0.05f * down, 0.12f + 0.12f * down, 0.06f + 0.05f * down, 0.4f, 0.15f + 0.85f * down, 1f);
    }

    /** No floor and no walls: wheels, chains, and what hangs from them. */
    void deep(Machine.Parts to, float z, int n) {
        for (int k = 0; k < 4; k++) {
            int which = n * 4 + k;
            float s = which % 2 == 0 ? 1f : -1f;
            float at = z + (k + 0.5f) * LONG / 4;
            float r = 3.2f + which % 3 * 0.8f;
            float x = s * (r + 1.6f);
            float y = (which % 5 - 2) * 1.1f;
            float a = m.turn * 0.35f * s + which;
            m.facing(to, MachineMesh.GEAR, x, y, at, r, 0.35f, a, 0.9f, 0, 0);
            m.facing(to, MachineMesh.SMALL_GEAR, x, y, at - 0.6f, r * 0.4f, 0.2f, a, 0.65f, 0, 0);
            m.facing(to, MachineMesh.CYLINDER, x, y, at, 0.35f, 3f, 0, 0.55f, 0, 0);
            // A chain, of which the links go by.
            float cx = -s * (2.6f + which % 3);
            for (int c = 0; c < 6; c++) {
                float cy = -6f + (c * 2f + m.belt * s) % 12f;
                if (cy < -6f) cy += 12f;
                m.box(to, cx, cy, at + 1f, c % 2 == 0 ? 0.16f : 0.06f, 0.62f, c % 2 == 0 ? 0.06f : 0.16f, 0.75f, 0, 0);
            }
            float w = m.strokeOf(which);
            m.box(to, -s * (5.5f + which % 2), -2.4f - 0.8f * w, at, 1.2f, 0.25f, 1.2f, 0.6f, 0, 0);
            m.upright(to, -s * (5.5f + which % 2), -5f - 0.8f * w, at, 0.35f, 2.4f, 0.85f, 0);
            m.box(to, -s * (5.5f + which % 2), -2f - 0.8f * w, at, 0.3f, 0.18f, 0.3f, 0.3f, 0.2f + 0.75f * m.lamp(which), 1f);
        }
    }

    /** Far off, and looking. */
    void eye(Machine.Parts to, float much) {
        if (much <= 0.02f) return;
        float r = 6f * much * (1f + 0.07f * m.hit());
        float x = 5f * (float) Math.sin(m.time * 0.27f);
        float y = 1.5f + 2.5f * (float) Math.sin(m.time * 0.21f + 1f);
        float z = 24f;
        to.whole(true, x, y, z);
        m.ball(to, x, y, z, r, r, r, 0.95f, 0.1f, 0);
        // It looks round and then back at the one flying.
        float a = 0.5f * (float) Math.sin(m.time * 0.9f) * (float) Math.sin(m.time * 0.31f);
        float b = 0.35f * (float) Math.sin(m.time * 0.7f + 2f);
        float lx = -x / z + a;
        float ly = -y / z + b;
        float l = (float) Math.sqrt(lx * lx + ly * ly + 1f);
        float dx = lx / l;
        float dy = ly / l;
        float dz = -1f / l;
        float wide = 0.5f + 0.16f * m.hit();
        for (int k = 0; k < 2; k++) {
            float out = r * (0.83f + 0.1f * k);
            set(p, x + dx * out, y + dy * out, z + dz * out);
            set(q, x + dx * (out + r * 0.06f), y + dy * (out + r * 0.06f), z + dz * (out + r * 0.06f));
            m.spun(to, k == 0 ? MachineMesh.RING_GEAR : MachineMesh.GEAR, p, q, r * (k == 0 ? 0.55f : 0.42f), m.turn * (k == 0 ? 0.5f : -0.8f), k == 0 ? 0.5f : 0.6f,
                    k == 0 ? 0.1f : 0.3f, k == 0 ? 0f : 1f);
        }
        m.ball(to, x + dx * r * 0.9f, y + dy * r * 0.9f, z + dz * r * 0.9f, r * wide * 0.45f, r * wide * 0.45f, r * 0.25f, 0.03f, 0, 0);
        // Lids of plates round it, that close now and then.
        float shut = (float) Math.pow(Math.max(0f, Math.sin(m.time * 0.8f)), 24) + 0.15f;
        for (int k = 0; k < 10; k++) {
            float c = k * 0.62832f + m.turn * 0.1f;
            float in = r * (1.15f - 0.75f * shut);
            set(p, x + (float) Math.cos(c) * in, y + (float) Math.sin(c) * in, z - r * 0.95f);
            set(q, x + (float) Math.cos(c) * r * 1.7f, y + (float) Math.sin(c) * r * 1.7f, z - r * 0.2f);
            m.limb(to, MachineMesh.BOX, p, q, r * 0.16f, r * 0.1f, 0.7f, 0, 0);
        }
        loose(to);
    }

    /** Large ones that drift by on their own. */
    void heads(Machine.Parts to, float much) {
        if (much <= 0.02f) return;
        for (int i = 0; i < 5; i++) {
            float t = (m.time * 0.05f + i * 0.2f) % 1f;
            float z = 46f - 48f * t;
            float side = i % 2 == 0 ? 1f : -1f;
            float x = side * (1.7f + 0.7f * (i % 3) + 1.6f * (float) Math.sin(t * 5f + i));
            float y = 0.9f * (float) Math.sin(m.time * 0.6f + i * 2f);
            float s = much * (0.75f + 0.25f * (i % 3)) * Math.min(1f, t * 6f);
            stand(x, y, z, 3.1416f + 0.6f * (float) Math.sin(m.time * 0.7f + i) - side * 0.3f, 0.35f * (float) Math.sin(m.time * 0.5f + i * 1.3f), s);
            whole(to);
            float jaw = 0.12f + 0.5f * m.strokeOf(i);
            at(p, 0, 0.35f, 0);
            m.ball(to, p[0], p[1], p[2], 0.9f * s, 0.95f * s, 0.9f * s, 0.8f, 0, 0);
            for (int e = -1; e <= 1; e += 2) {
                ball(to, e * 0.36f, 0.5f, 0.7f, 0.25f, 0.2f, 0, 0);
                ball(to, e * 0.36f, 0.5f, 0.86f, 0.13f + 0.06f * m.hit(), 0.3f, 0.5f + 0.5f * m.hit(), 1f);
                limb(to, MachineMesh.CYLINDER, e * 0.85f, 0.35f, 0, e * 1.1f, 0.35f, 0, 0.3f, 0.3f, 0.9f, 0, 0);
                limb(to, MachineMesh.BOX, e * 0.55f, -0.1f, 0.2f, e * 0.5f, -0.6f - jaw, 0.35f, 0.08f, 0.12f, 0.7f, 0, 0);
            }
            limb(to, MachineMesh.BOX, -0.55f, -0.18f, 0.5f, 0.55f, -0.18f, 0.5f, 0.12f, 0.35f, 0.65f, 0, 0);
            limb(to, MachineMesh.BOX, -0.5f, -0.6f - jaw, 0.4f, 0.5f, -0.6f - jaw, 0.4f, 0.14f, 0.4f, 0.75f, 0, 0);
            for (int k = -2; k <= 2; k++) {
                limb(to, MachineMesh.BOX, k * 0.2f, -0.28f, 0.75f, k * 0.2f, -0.42f, 0.75f, 0.07f, 0.04f, 1f, 0.1f, 0);
                limb(to, MachineMesh.BOX, k * 0.2f, -0.5f - jaw, 0.72f, k * 0.2f, -0.36f - jaw, 0.72f, 0.07f, 0.04f, 1f, 0.1f, 0);
            }
            at(p, 0, 1.2f, 0);
            at(q, 0, 1.36f, 0);
            m.spun(to, MachineMesh.GEAR, p, q, 0.6f * s, m.turn * 1.5f + i, 0.8f, 0, 0);
            loose(to);
        }
    }

    private static void set(float[] to, float x, float y, float z) {
        to[0] = x;
        to[1] = y;
        to[2] = z;
    }
}

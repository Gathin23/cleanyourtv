package com.gathin.tvhome;

/** The parts the machine is made of, as triangles: six floats a corner, its place and the way its face looks. No GL in here. */
final class MachineMesh {
    static final int BOX = 0;
    static final int CYLINDER = 1;
    static final int GEAR = 2;
    static final int SMALL_GEAR = 3;
    /** A ring with its teeth on the inside, and one without teeth. */
    static final int RING_GEAR = 4;
    static final int RING = 5;
    static final int BALL = 6;
    static final int COUNT = 7;
    static final int TEETH = 24;
    static final int SMALL_TEETH = 12;
    static final int RING_TEETH = 60;

    private float[] data = new float[4096];
    private int at;
    /** The first corner of each part, and one past the last of all. */
    final int[] first = new int[COUNT + 1];

    MachineMesh() {
        box(-1, 1, -1, 1, -1, 1);
        next(0);
        cylinder(20);
        next(1);
        gear(TEETH);
        next(2);
        gear(SMALL_TEETH);
        next(3);
        ring(RING_TEETH, true);
        next(4);
        ring(8, false);
        next(5);
        ball(12, 7);
        next(6);
        data = java.util.Arrays.copyOf(data, at);
    }

    float[] data() {
        return data;
    }

    private void next(int part) {
        first[part + 1] = at / 6;
    }

    /** A flat four-sided face, its corners in order round it. */
    private void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
            float nx, float ny, float nz) {
        corner(ax, ay, az, nx, ny, nz);
        corner(bx, by, bz, nx, ny, nz);
        corner(cx, cy, cz, nx, ny, nz);
        corner(ax, ay, az, nx, ny, nz);
        corner(cx, cy, cz, nx, ny, nz);
        corner(dx, dy, dz, nx, ny, nz);
    }

    private void corner(float x, float y, float z, float nx, float ny, float nz) {
        if (at + 6 > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
        data[at++] = x;
        data[at++] = y;
        data[at++] = z;
        data[at++] = nx;
        data[at++] = ny;
        data[at++] = nz;
    }

    private void box(float x0, float x1, float y0, float y1, float z0, float z1) {
        face(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1);
        face(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1);
        face(x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, -1, 0, 0);
        face(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0);
        face(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0);
        face(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0);
    }

    /** Along z from -1 to 1, 1 wide to each side. */
    private void cylinder(int sides) {
        for (int i = 0; i < sides; i++) {
            float a = i * 6.2832f / sides;
            float b = (i + 1) * 6.2832f / sides;
            wall(a, 1, b, 1, 1, 1);
            for (int s = -1; s <= 1; s += 2) face(0, 0, s, x(a, 1), y(a, 1), s, x(b, 1), y(b, 1), s, 0, 0, s, 0, 0, s);
        }
    }

    private void ball(int round, int rows) {
        for (int y = 0; y < rows; y++) {
            float v0 = (y / (float) rows - 0.5f) * 3.14159f;
            float v1 = ((y + 1) / (float) rows - 0.5f) * 3.14159f;
            for (int i = 0; i < round; i++) {
                float a = i * 6.2832f / round;
                float b = (i + 1) * 6.2832f / round;
                point(a, v0);
                point(b, v0);
                point(b, v1);
                point(a, v0);
                point(b, v1);
                point(a, v1);
            }
        }
    }

    /** Round rather than flat: its normal is the way out. */
    private void point(float a, float v) {
        float r = (float) Math.cos(v);
        corner(x(a, r), (float) Math.sin(v), y(a, r), x(a, r), (float) Math.sin(v), y(a, r));
    }

    private static float x(float a, float r) {
        return (float) Math.cos(a) * r;
    }

    private static float y(float a, float r) {
        return (float) Math.sin(a) * r;
    }

    /** From one place round the axis to another, half thick to each side; out 1 looks away from the axis. */
    private void wall(float a, float ra, float b, float rb, float half, float out) {
        float nx = (y(b, rb) - y(a, ra)) * out;
        float ny = -(x(b, rb) - x(a, ra)) * out;
        float l = (float) Math.sqrt(nx * nx + ny * ny) + 1e-6f;
        face(x(a, ra), y(a, ra), -half, x(b, rb), y(b, rb), -half, x(b, rb), y(b, rb), half, x(a, ra), y(a, ra), half, nx / l, ny / l, 0);
    }

    /** Both flat sides between an edge that goes from ra to rb and one from ia to ib. */
    private void plate(float a, float ia, float ra, float b, float ib, float rb, float half) {
        for (int s = -1; s <= 1; s += 2) {
            face(x(a, ia), y(a, ia), s * half, x(a, ra), y(a, ra), s * half, x(b, rb), y(b, rb), s * half, x(b, ib), y(b, ib), s * half, 0, 0, s);
        }
    }

    /** The middle of a tooth's height at 1, a tooth at angle 0, and 1 thick to each side. */
    private void gear(int teeth) {
        float step = 6.2832f / teeth;
        float high = 2f / teeth;
        float rim = 0.78f;
        // Where a tooth begins, where it is at its full height, and the same down again, in parts of the way to the next.
        float[] at = {-0.3f, -0.16f, 0.16f, 0.3f, 0.7f};
        float[] r = {1 - high, 1 + high * 0.8f, 1 + high * 0.8f, 1 - high, 1 - high};
        for (int t = 0; t < teeth; t++) {
            for (int k = 0; k < 4; k++) {
                float a = (t + at[k]) * step;
                float b = (t + at[k + 1]) * step;
                plate(a, rim, r[k], b, rim, r[k + 1], 1);
                wall(a, r[k], b, r[k + 1], 1, 1);
            }
            wall((t - 0.3f) * step, rim, (t + 0.7f) * step, rim, 1, -1);
        }
        for (int i = 0; i < 12; i++) {
            float a = i * 0.5236f;
            float b = (i + 1) * 0.5236f;
            plate(a, 0.1f, 0.3f, b, 0.1f, 0.3f, 1.3f);
            wall(a, 0.3f, b, 0.3f, 1.3f, 1);
            wall(a, 0.1f, b, 0.1f, 1.3f, -1);
        }
        for (int s = 0; s < 5; s++) spoke(s * 1.25664f, 0.28f, 0.8f, 0.07f, 0.6f);
    }

    private void spoke(float a, float from, float to, float wide, float half) {
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        float ax = c * from - s * wide;
        float ay = s * from + c * wide;
        float bx = c * to - s * wide;
        float by = s * to + c * wide;
        float cx = c * to + s * wide;
        float cy = s * to - c * wide;
        float dx = c * from + s * wide;
        float dy = s * from - c * wide;
        for (int k = -1; k <= 1; k += 2) face(ax, ay, k * half, bx, by, k * half, cx, cy, k * half, dx, dy, k * half, 0, 0, k);
        face(ax, ay, -half, bx, by, -half, bx, by, half, ax, ay, half, -s, c, 0);
        face(dx, dy, -half, cx, cy, -half, cx, cy, half, dx, dy, half, s, -c, 0);
    }

    /** 1 wide to the inside, teeth or a flat edge there, and 1 thick to each side. */
    private void ring(int teeth, boolean toothed) {
        float step = 6.2832f / teeth;
        float out = toothed ? 1.28f : 1.22f;
        float[] at = {-0.28f, -0.14f, 0.14f, 0.28f, 0.72f};
        float low = 1.035f;
        float[] r = {low, 0.965f, 0.965f, low, low};
        for (int t = 0; t < teeth; t++) {
            if (!toothed) {
                plate(t * step, 1, out, (t + 1) * step, 1, out, 1);
                wall(t * step, 1, (t + 1) * step, 1, 1, -1);
                wall(t * step, out, (t + 1) * step, out, 1, 1);
                continue;
            }
            for (int k = 0; k < 4; k++) {
                float a = (t + at[k]) * step;
                float b = (t + at[k + 1]) * step;
                plate(a, r[k], out, b, r[k + 1], out, 1);
                wall(a, r[k], b, r[k + 1], 1, -1);
            }
            wall((t - 0.28f) * step, out, (t + 0.72f) * step, out, 1, 1);
        }
    }
}

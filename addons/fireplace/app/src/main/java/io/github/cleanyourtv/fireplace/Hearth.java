package io.github.cleanyourtv.fireplace;

/**
 * The still parts of the fireplace, ray-cast once at 640x360 from a small 3D model so the light falls the way it
 * would in a real firebox: a splayed brick firebox (back wall, angled side walls, a sloping smoke shelf, a brick floor
 * under ash and coals) seen through a long lens from in front of the opening, with seven logs piled at random as
 * capped cylinders, in three depth layers that the flame layers are drawn between. Every surface is
 * lit by a row of point lights where the flames are (inverse square, by the angle it faces them, shadowed by the logs)
 * plus a little warm bounce light, which is what keeps the screen edges warm for Ambilight without painting a band.
 * The fire's light is split into a left and a right half so the glow can lean slowly. A frame is
 * ambient + fireL * kL + fireR * kR, then back flames, middle logs, middle flames, front logs, front flames.
 * Plain Java, no Canvas.
 */
final class Hearth {

    static final int W = 640, H = 360;

    /** Packed 0xRRGGBB: the scene with no fire. */
    final int[] ambient = new int[W * H];
    /** Packed 0xRRGGBB: the light the left and right halves of the fire add at glow 1. */
    final int[] fireL = new int[W * H], fireR = new int[W * H];
    /** Embers under the flames (coal bed, back log seams): level 0..255 and a pulse phase 0..255. */
    final byte[] emberBack = new byte[W * H], phaseBack = new byte[W * H];
    /** Middle [0] and front [1] logs, drawn over flames: 0xFF000000 | ambient colour, fire light, embers and phase. */
    final int[][] logAmbient = {new int[W * H], new int[W * H]}, logFire = {new int[W * H], new int[W * H]};
    final byte[][] emberLog = {new byte[W * H], new byte[W * H]}, phaseLog = {new byte[W * H], new byte[W * H]};

    // ---- The model, in metres: x right, y up, z into the firebox; the opening is at z = 0. ----

    /** A long lens from further back, so the back wall fills the frame and the side walls show as narrow strips. */
    private static final float CAM_Y = 0.34f, CAM_Z = -1.5f, FOCAL = 1000f, CX = 320f, CY = 110f;
    /** Half-width at the opening and at the back, depth, and the smoke shelf's height at front and back. */
    private static final float W0 = 0.60f, WB = 0.40f, ZB = 0.42f, TOP0 = 0.68f, TOPB = 0.56f;
    private static final float SPLAY = (W0 - WB) / ZB, SHELF = (TOP0 - TOPB) / ZB;

    /** Logs: start xyz, end xyz, radius; back ones (behind every flame), middle ones, then front ones. */
    private static final float[][] LOGS = {
            {-0.36f, 0.062f, 0.36f, 0.30f, 0.058f, 0.375f, 0.062f},
            {0.06f, 0.07f, 0.27f, 0.36f, 0.185f, 0.37f, 0.05f},
            {0.14f, 0.055f, 0.17f, -0.10f, 0.19f, 0.31f, 0.052f},
            {-0.43f, 0.048f, 0.22f, -0.12f, 0.075f, 0.29f, 0.048f},
            {-0.40f, 0.055f, 0.12f, 0.18f, 0.06f, 0.17f, 0.055f},
            {0.15f, 0.042f, 0.13f, 0.43f, 0.048f, 0.22f, 0.042f},
            {-0.32f, 0.028f, 0.05f, -0.16f, 0.03f, 0.07f, 0.028f},
    };
    private static final int MID_FROM = 2, FRONT_FROM = 4;
    /** Point lights along the flames and over the coals: x, y, z. */
    private static final float[][] LIGHTS = {
            {-0.27f, 0.20f, 0.26f}, {-0.13f, 0.25f, 0.26f}, {0f, 0.27f, 0.26f}, {0.13f, 0.25f, 0.26f}, {0.27f, 0.20f, 0.26f},
            {-0.15f, 0.03f, 0.20f}, {0.12f, 0.025f, 0.215f}, {-0.42f, 0.03f, 0.09f}, {0.42f, 0.03f, 0.08f},
            // The small flames licking over the front logs light their faces.
            {-0.16f, 0.21f, 0.06f}, {0.17f, 0.20f, 0.07f},
    };
    private static final float[] LIGHT_POWER = {0.9f, 1.1f, 1.2f, 1.1f, 0.9f, 0.5f, 0.5f, 0.6f, 0.6f, 0.7f, 0.7f};
    private static final float FIRE_R = 1.0f, FIRE_G = 0.50f, FIRE_B = 0.20f;
    /** Exposure of the direct fire light, and the warm bounce light every surface gets from the glowing firebox. */
    private static final float EXPOSURE = 0.030f, BOUNCE = 0.42f;
    private static final float AMB = 0.035f;
    private static final int M_BACK = 0, M_SIDE_L = 1, M_SIDE_R = 2, M_FLOOR = 3, M_SHELF = 4;

    // Scratch for one hit.
    private float hx, hy, hz, nx, ny, nz;
    private int material, hitLog;
    private float hitS, hitA, hitCap;
    private final float[] lit = new float[2];
    // Build-time scratch for the front logs' right half, before it is folded into logFire.
    private int[] logFireRight = new int[W * H];

    Hearth() {
        bake();
    }

    private Hearth(boolean empty) {
        logFireRight = null;
    }

    /** The baked buffers, in the order write() and read() use. */
    private int[][] ints() {
        return new int[][] {ambient, fireL, fireR, logAmbient[0], logAmbient[1], logFire[0], logFire[1]};
    }

    private byte[][] bytes() {
        return new byte[][] {emberBack, phaseBack, emberLog[0], emberLog[1], phaseLog[0], phaseLog[1]};
    }

    /** Saves the baked hearth, so the next start can skip the bake (seconds on a slow TV). */
    void write(java.nio.channels.FileChannel ch) throws java.io.IOException {
        java.nio.ByteBuffer buf = java.nio.ByteBuffer.allocate(W * H * 4);
        for (int[] a : ints()) {
            buf.clear();
            buf.asIntBuffer().put(a);
            ch.write(buf);
        }
        for (byte[] a : bytes()) ch.write(java.nio.ByteBuffer.wrap(a));
    }

    /** A hearth saved by write(); throws if the file is short. */
    static Hearth read(java.nio.channels.FileChannel ch) throws java.io.IOException {
        Hearth h = new Hearth(true);
        long size = (long) W * H * (4 * h.ints().length + h.bytes().length);
        if (ch.size() != size) throw new java.io.IOException("cache is " + ch.size() + " bytes, not " + size);
        java.nio.MappedByteBuffer m = ch.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, size);
        for (int[] a : h.ints()) {
            m.asIntBuffer().get(a);
            m.position(m.position() + a.length * 4);
        }
        for (byte[] a : h.bytes()) m.get(a);
        return h;
    }

    private void bake() {
        float[] d = new float[3];
        for (int sy = 0; sy < H; sy++) {
            for (int sx = 0; sx < W; sx++) {
                d[0] = (sx + 0.5f - CX) / FOCAL;
                d[1] = -(sy + 0.5f - CY) / FOCAL;
                d[2] = 1f;
                int i = sy * W + sx;
                // Background: the walls, or a back log in front of them.
                float tWall = wall(d);
                float wx = hx, wy = hy, wz = hz, wnx = nx, wny = ny, wnz = nz;
                int wallMat = material;
                float tBack = logHit(d, 0, MID_FROM);
                if (tBack < tWall) {
                    shadeLog(i, -1);
                } else {
                    hx = wx;
                    hy = wy;
                    hz = wz;
                    nx = wnx;
                    ny = wny;
                    nz = wnz;
                    material = wallMat;
                    shadeWall(i);
                }
                // Middle and front logs, each over the flames behind them.
                float behind = Math.min(tWall, tBack);
                float tMid = logHit(d, MID_FROM, FRONT_FROM);
                if (tMid < behind) {
                    shadeLog(i, 0);
                    behind = tMid;
                }
                if (logHit(d, FRONT_FROM, LOGS.length) < behind) shadeLog(i, 1);
            }
        }
        logFireRight = null;
    }

    /** Screen pixels per metre at depth z. */
    static float pixelsPerMetre(float z) {
        return FOCAL / (z - CAM_Z);
    }

    /** Screen position of a world point; for placing the flames on the logs. */
    static float screenX(float x, float z) {
        return CX + FOCAL * x / (z - CAM_Z);
    }

    static float screenY(float y, float z) {
        return CY - FOCAL * (y - CAM_Y) / (z - CAM_Z);
    }

    // ---- Ray casting ----

    /** The firebox is convex and the camera inside its extended planes, so the visible wall is the nearest exit. */
    private float wall(float[] d) {
        float best = Float.MAX_VALUE;
        best = exit(d, 0, 1, 0, 0, best, M_FLOOR);
        best = exit(d, 0, 0, -1, ZB, best, M_BACK);
        best = exit(d, 1, 0, -SPLAY, W0, best, M_SIDE_L);
        best = exit(d, -1, 0, -SPLAY, W0, best, M_SIDE_R);
        best = exit(d, 0, -1, -SHELF, TOP0, best, M_SHELF);
        hx = d[0] * best;
        hy = CAM_Y + d[1] * best;
        hz = CAM_Z + d[2] * best;
        return best;
    }

    /** The plane p . x + pd >= 0 bounds the inside; returns the nearer of best and where the ray leaves through it. */
    private float exit(float[] d, float px, float py, float pz, float pd, float best, int mat) {
        float nd = px * d[0] + py * d[1] + pz * d[2];
        if (nd >= 0f) return best;
        float t = -(py * CAM_Y + pz * CAM_Z + pd) / nd;
        if (t > 0f && t < best) {
            float len = (float) Math.sqrt(px * px + py * py + pz * pz);
            nx = px / len;
            ny = py / len;
            nz = pz / len;
            material = mat;
            return t;
        }
        return best;
    }

    /** Nearest hit on logs [from, to) as capped cylinders; sets the hit point, normal and bark coordinates. */
    private float logHit(float[] d, int from, int to) {
        float best = Float.MAX_VALUE;
        for (int k = from; k < to; k++) {
            float[] g = LOGS[k];
            float ax = g[3] - g[0], ay = g[4] - g[1], az = g[5] - g[2];
            float len = (float) Math.sqrt(ax * ax + ay * ay + az * az);
            ax /= len;
            ay /= len;
            az /= len;
            float r = g[6];
            float wx = -g[0], wy = CAM_Y - g[1], wz = CAM_Z - g[2];
            float da = d[0] * ax + d[1] * ay + d[2] * az, wa = wx * ax + wy * ay + wz * az;
            float dpx = d[0] - da * ax, dpy = d[1] - da * ay, dpz = d[2] - da * az;
            float wpx = wx - wa * ax, wpy = wy - wa * ay, wpz = wz - wa * az;
            float qa = dpx * dpx + dpy * dpy + dpz * dpz, qb = 2 * (wpx * dpx + wpy * dpy + wpz * dpz);
            float qc = wpx * wpx + wpy * wpy + wpz * wpz - r * r;
            float disc = qb * qb - 4 * qa * qc;
            if (disc >= 0f) {
                float t = (-qb - (float) Math.sqrt(disc)) / (2 * qa);
                float s = wa + t * da;
                if (t > 0f && t < best && s >= 0f && s <= len) {
                    best = t;
                    float px = wx + t * d[0] - s * ax, py = wy + t * d[1] - s * ay, pz = wz + t * d[2] - s * az;
                    nx = px / r;
                    ny = py / r;
                    nz = pz / r;
                    hitLog = k;
                    hitS = s;
                    hitA = angle(px, py, pz, ax, ay, az) * r;
                    hitCap = -1f;
                }
            }
            // The two sawn ends.
            for (int e = 0; e < 2; e++) {
                if (Math.abs(da) < 1e-5f) break;
                float s0 = e == 0 ? 0f : len;
                float t = (s0 - wa) / da;
                if (t <= 0f || t >= best) continue;
                float px = wx + t * d[0] - s0 * ax, py = wy + t * d[1] - s0 * ay, pz = wz + t * d[2] - s0 * az;
                float rr = (float) Math.sqrt(px * px + py * py + pz * pz);
                if (rr > r) continue;
                best = t;
                float sg = e == 0 ? -1f : 1f;
                nx = ax * sg;
                ny = ay * sg;
                nz = az * sg;
                hitLog = k;
                hitS = s0;
                hitCap = rr / r;
                hitA = angle(px, py, pz, ax, ay, az);
            }
        }
        if (best < Float.MAX_VALUE) {
            hx = d[0] * best;
            hy = CAM_Y + d[1] * best;
            hz = CAM_Z + d[2] * best;
        }
        return best;
    }

    /** Angle of a radial vector round the axis, from a fixed reference, -pi..pi. */
    private static float angle(float px, float py, float pz, float ax, float ay, float az) {
        // Reference: world up with the axis part taken out, and its cross with the axis.
        float ux = -ay * ax, uy = 1f - ay * ay, uz = -ay * az;
        float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= ul;
        uy /= ul;
        uz /= ul;
        float vx = ay * uz - az * uy, vy = az * ux - ax * uz, vz = ax * uy - ay * ux;
        return (float) Math.atan2(px * vx + py * vy + pz * vz, px * ux + py * uy + pz * uz);
    }

    // ---- Shading ----

    private static int rgb(float r, float g, float b) {
        return (clamp(Math.round(r)) << 16) | (clamp(Math.round(g)) << 8) | clamp(Math.round(b));
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        return rgb(ar + (((b >> 16) & 255) - ar) * t, ag + (((b >> 8) & 255) - ag) * t, ab + ((b & 255) - ab) * t);
    }

    static int scale(int c, float m) {
        return rgb(((c >> 16) & 255) * m, ((c >> 8) & 255) * m, (c & 255) * m);
    }

    private static int addRgb(int a, int b) {
        return rgb(((a >> 16) & 255) + ((b >> 16) & 255), ((a >> 8) & 255) + ((b >> 8) & 255), (a & 255) + (b & 255));
    }

    /** Direct fire light at the hit point for its normal, into lit[left, right]; walls are shadowed by the logs. */
    private void fireLight(boolean shadows) {
        lit[0] = 0f;
        lit[1] = 0f;
        for (int l = 0; l < LIGHTS.length; l++) {
            float[] p = LIGHTS[l];
            float lx = p[0] - hx, ly = p[1] - hy, lz = p[2] - hz;
            float d2 = lx * lx + ly * ly + lz * lz;
            float dl = (float) Math.sqrt(d2);
            float ndl = (nx * lx + ny * ly + nz * lz) / dl;
            if (ndl <= 0f) continue;
            float e = LIGHT_POWER[l] * ndl / (d2 + 0.03f);
            if (shadows) e *= 1f - occlusion(l, lx, ly, lz);
            float left = Math.max(0f, Math.min(1f, 0.5f - p[0] * 2.2f));
            lit[0] += e * left;
            lit[1] += e * (1f - left);
        }
    }

    /** Logs that hold a light among the coals under them: light shines out round such a log, not through it. */
    private static final boolean[][] HOLDS = new boolean[LIGHTS.length][LOGS.length];
    /** Each log's centre and bounding radius, for a quick miss before the exact test. */
    private static final float[][] BOUND = new float[LOGS.length][4];

    static {
        for (int k = 0; k < LOGS.length; k++) {
            float[] g = LOGS[k];
            float ax = g[3] - g[0], ay = g[4] - g[1], az = g[5] - g[2];
            BOUND[k][0] = g[0] + ax / 2;
            BOUND[k][1] = g[1] + ay / 2;
            BOUND[k][2] = g[2] + az / 2;
            BOUND[k][3] = (float) Math.sqrt(ax * ax + ay * ay + az * az) / 2 + g[6] * 1.4f;
            for (int l = 0; l < LIGHTS.length; l++) {
                float[] p = LIGHTS[l];
                HOLDS[l][k] = segSeg(p[0], p[1], p[2], 1e-4f, 0, 0, g[0], g[1], g[2], ax, ay, az) < g[6] * 1.4f;
            }
        }
    }

    /** How much the logs block the segment from the hit point to light l: soft, by how close it passes an axis. */
    private float occlusion(int l, float lx, float ly, float lz) {
        float occ = 0f;
        float len2 = lx * lx + ly * ly + lz * lz;
        for (int k = 0; k < LOGS.length; k++) {
            if (HOLDS[l][k]) continue;
            float[] bd = BOUND[k];
            // Quick miss: the segment passes further from the log's centre than its bounding radius.
            float cx = bd[0] - hx, cy = bd[1] - hy, cz = bd[2] - hz;
            float t = Math.max(0f, Math.min(1f, (cx * lx + cy * ly + cz * lz) / len2));
            float dx = cx - t * lx, dy = cy - t * ly, dz = cz - t * lz;
            if (dx * dx + dy * dy + dz * dz > bd[3] * bd[3]) continue;
            float[] g = LOGS[k];
            float r = g[6];
            float dist = segSeg(hx, hy, hz, lx, ly, lz, g[0], g[1], g[2], g[3] - g[0], g[4] - g[1], g[5] - g[2]);
            if (dist < r * 1.4f) occ = Math.max(occ, Math.min(1f, (r * 1.4f - dist) / (r * 0.8f)));
        }
        return occ * 0.9f;
    }

    /** Closest distance between segments p + s u and q + t v, s, t in [0, 1]. */
    private static float segSeg(float px, float py, float pz, float ux, float uy, float uz, float qx, float qy, float qz,
            float vx, float vy, float vz) {
        float wx = px - qx, wy = py - qy, wz = pz - qz;
        float a = ux * ux + uy * uy + uz * uz, b = ux * vx + uy * vy + uz * vz, c = vx * vx + vy * vy + vz * vz;
        float dd = ux * wx + uy * wy + uz * wz, e = vx * wx + vy * wy + vz * wz;
        float den = a * c - b * b;
        float s = den > 1e-8f ? Math.max(0f, Math.min(1f, (b * e - c * dd) / den)) : 0f;
        float t = Math.max(0f, Math.min(1f, (b * s + e) / c));
        s = Math.max(0f, Math.min(1f, (b * t - dd) / a));
        float dx = wx + s * ux - t * vx, dy = wy + s * uy - t * vy, dz = wz + s * uz - t * vz;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void store(int i, int albedo, float ao, float bounce, int[] amb, int[] fl, int[] fr, boolean opaque, boolean shadows) {
        fireLight(shadows);
        float r = (albedo >> 16) & 255, g = (albedo >> 8) & 255, b = albedo & 255;
        float el = (lit[0] * EXPOSURE + bounce * 0.5f) * ao, er = (lit[1] * EXPOSURE + bounce * 0.5f) * ao;
        int a = rgb(r * AMB * ao, g * AMB * ao * 0.9f, b * AMB * ao * 0.9f);
        amb[i] = opaque ? 0xFF000000 | a : a;
        fl[i] = rgb(r * FIRE_R * el, g * FIRE_G * el, b * FIRE_B * el);
        fr[i] = rgb(r * FIRE_R * er, g * FIRE_G * er, b * FIRE_B * er);
    }

    private void shadeWall(int i) {
        int albedo;
        float ao = 1f, bounce = BOUNCE;
        // Coordinates on the surface in metres, and its two tangents, for the brick bevels.
        float u, v, tux = 1, tuy = 0, tuz = 0, tvx = 0, tvy = 1, tvz = 0;
        if (material == M_FLOOR || material == M_SHELF) {
            u = hx;
            v = hz;
            tvy = 0;
            tvz = 1;
        } else if (material == M_BACK) {
            u = hx;
            v = hy;
        } else {
            u = hz * (float) Math.sqrt(1 + SPLAY * SPLAY);
            v = hy;
            float sg = material == M_SIDE_L ? 1f : -1f;
            tux = -sg * SPLAY;
            tuz = 1;
        }
        if (material == M_SHELF) {
            // Soot, thick and lumpy.
            float n = Noise.value(u * 40f, v * 40f, 7) * 0.5f + Noise.hash((int) (u * 900), (int) (v * 900), 8) * 0.3f;
            albedo = scale(0x46382E, 0.6f + n * 0.6f);
        } else {
            boolean floor = material == M_FLOOR;
            float bw = floor ? 0.115f : 0.22f, bh = floor ? 0.22f : 0.068f, mortar = 0.006f;
            // Running bond; the floor's bricks run front to back.
            float vv = v + 0.002f, row = (float) Math.floor(vv / bh);
            float uu = u + ((int) row & 1) * bw * 0.5f + 0.37f, col = (float) Math.floor(uu / bw);
            float fu = uu - col * bw, fv = vv - row * bh;
            float eu = Math.min(fu, bw - fu), ev = Math.min(fv, bh - fv), edge = Math.min(eu, ev);
            float tone = 0.8f + Noise.hash((int) col, (int) row, 31 + material) * 0.35f;
            int brick = mix(0x8C4630, 0xA25C3C, Noise.hash((int) row, (int) col, 37));
            float tex = Noise.value(u * 90f, v * 90f, 33) * 0.16f + Noise.hash((int) (u * 1400), (int) (v * 1400), 35) * 0.08f;
            if (edge < mortar * 0.5f) {
                // Mortar: paler than the brick, set back, so it sits in shadow.
                albedo = scale(0x8A7A6A, 0.85f + tex);
                ao = 0.6f;
            } else {
                albedo = scale(brick, tone * (0.88f + tex));
                // Rounded brick edges: tilt the normal toward the nearest joint, so edges catch or lose the light.
                float bev = 0.012f;
                if (edge < bev) {
                    float k = (1f - edge / bev) * 0.7f, sgn;
                    if (eu < ev) {
                        sgn = fu < bw / 2 ? -1f : 1f;
                        nx += tux * sgn * k;
                        ny += tuy * sgn * k;
                        nz += tuz * sgn * k;
                    } else {
                        sgn = fv < bh / 2 ? -1f : 1f;
                        nx += tvx * sgn * k;
                        ny += tvy * sgn * k;
                        nz += tvz * sgn * k;
                    }
                    float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    nx /= l;
                    ny /= l;
                    nz /= l;
                }
            }
            if (floor) {
                // Ash over the floor bricks.
                float ash = Noise.value(u * 30f, v * 30f, 41) * 0.6f + Noise.hash((int) (u * 1200), (int) (v * 1200), 43) * 0.4f;
                albedo = mix(albedo, ash > 0.5f ? 0x6E6660 : 0x4A4440, 0.55f + 0.4f * ash);
            } else {
                // Soot climbs the walls, heaviest at the back where the smoke rolls; lighter toward the opening.
                float soot = Math.max(0f, Math.min(1f, (hy - 0.12f) / 0.4f)) * (0.55f + 0.5f * Noise.value(u * 7f, v * 9f, 39))
                        * (0.45f + 0.55f * Math.max(0f, hz) / ZB);
                albedo = scale(albedo, Math.max(0.3f, 1f - soot * 0.8f));
            }
        }
        ao *= cornerAo();
        store(i, albedo, ao, bounce, ambient, fireL, fireR, false, true);
        if (material == M_FLOOR) coals(i);
    }

    /** Corners where two planes meet gather less light. */
    private float cornerAo() {
        float dFloor = hy, dBack = ZB - hz, dTop = TOP0 - SHELF * hz - hy;
        float dSide = Math.min(hx + W0 - SPLAY * hz, -hx + W0 - SPLAY * hz);
        float other = Float.MAX_VALUE;
        if (material != M_FLOOR) other = Math.min(other, dFloor);
        if (material != M_BACK) other = Math.min(other, dBack);
        if (material != M_SHELF) other = Math.min(other, dTop);
        if (material != M_SIDE_L && material != M_SIDE_R) other = Math.min(other, dSide);
        return 0.55f + 0.45f * Math.min(1f, Math.max(0f, other) / 0.08f);
    }

    /** Coal lumps on the floor round the logs: cells of a jittered grid, each glowing on its own, dark cracks between. */
    private void coals(int i) {
        float ex = hx / 0.56f, ez = (hz - 0.20f) / 0.2f;
        float d = ex * ex + ez * ez;
        if (d > 1f) return;
        final float cell = 0.028f;
        int gx = (int) Math.floor(hx / cell), gz = (int) Math.floor(hz / cell);
        float f1 = 1e9f, f2 = 1e9f;
        int best = 0;
        for (int oz = -1; oz <= 1; oz++) {
            for (int ox = -1; ox <= 1; ox++) {
                int cx = gx + ox, cz = gz + oz;
                float px = (cx + Noise.hash(cx, cz, 51)) * cell, pz = (cz + Noise.hash(cx, cz, 53)) * cell;
                float dd = (hx - px) * (hx - px) + (hz - pz) * (hz - pz);
                if (dd < f1) {
                    f2 = f1;
                    f1 = dd;
                    best = cx * 7919 + cz;
                } else if (dd < f2) {
                    f2 = dd;
                }
            }
        }
        float gap = (float) Math.sqrt(f2) - (float) Math.sqrt(f1);
        if (gap < 0.0045f) {
            // A crack between lumps.
            ambient[i] = 0x0A0706;
            fireL[i] = scale(fireL[i], 0.3f);
            fireR[i] = scale(fireR[i], 0.3f);
            return;
        }
        float centre = Math.max(0f, 1f - (float) Math.sqrt(f1) / (cell * 0.7f));
        // Charcoal, lit by the fire; its glow is drawn over it each frame.
        int coal = scale(0x2C2420, 0.8f + 0.5f * centre);
        float r = (coal >> 16) & 255, g = (coal >> 8) & 255, b = coal & 255;
        fireL[i] = rgb(r * lit[0] * EXPOSURE * 1.2f, g * lit[0] * EXPOSURE * 0.6f, b * lit[0] * EXPOSURE * 0.25f);
        fireR[i] = rgb(r * lit[1] * EXPOSURE * 1.2f, g * lit[1] * EXPOSURE * 0.6f, b * lit[1] * EXPOSURE * 0.25f);
        ambient[i] = scale(coal, 0.15f);
        float heat = (1f - d * d) * 0.8f + Noise.hash(best, 1, 55) * 0.5f - 0.12f;
        float e = heat * (0.5f + 0.5f * centre);
        if (e < 0.16f) return;
        emberBack[i] = (byte) Math.min(255, Math.round(e * 255f));
        phaseBack[i] = (byte) (Noise.hash(best, 2, 57) * 255f);
    }

    /** A log: charcoal in an alligator pattern of blocks with glowing seams, or a sawn end with rings and a char rim. */
    /** Shades the log just hit into the background (layer -1) or the middle (0) or front (1) log layer. */
    private void shadeLog(int i, int layer) {
        int seed = hitLog + 1;
        int albedo, ember = 0, ph;
        // How hot this side is: facing the flames above and behind, or the coals below.
        float fx = -hx, fz = 0.26f - hz, fl = (float) Math.sqrt(fx * fx + fz * fz + 1e-4f);
        float toFire = (nx * fx + nz * fz) / fl;
        float heat = Math.max(0f, ny) * 0.7f + Math.max(0f, -ny) * 0.55f + Math.max(0f, toFire) * 0.35f;
        if (hitCap >= 0f) {
            float rd = hitCap;
            if (rd > 0.85f) {
                albedo = 0x1C1512;
                if (Noise.value(hitA * 3f, seed, 61) > 0.5f) ember = 140;
            } else {
                float ring = rd * 9f + Noise.value(hitA * 2f, rd * 4f, seed) * 0.7f;
                albedo = (((int) ring) & 1) == 0 ? 0x6A4C34 : 0x7C5A3E;
                // Charring creeps in from the rim; a check cracks out from the heart.
                albedo = scale(albedo, 0.55f + 0.45f * (1f - rd));
                if (Math.abs(Noise.value(hitA * 1.6f, 3f, seed + 7) - 0.5f) < 0.03f && rd > 0.15f) albedo = 0x2A1E16;
            }
            ph = (int) (Noise.hash((int) (hitA * 20), seed, 63) * 255f);
        } else {
            // Alligator char: irregular polygon blocks (cells of a jittered grid), dark seams between them.
            float cu = hitS / 0.036f, cv = hitA / 0.024f;
            int gu = (int) Math.floor(cu), gv = (int) Math.floor(cv);
            float f1 = 1e9f, f2 = 1e9f;
            int cell = 0;
            for (int ov = -1; ov <= 1; ov++) {
                for (int ou = -1; ou <= 1; ou++) {
                    int pu = gu + ou, pv = gv + ov;
                    float du = cu - (pu + Noise.hash(pu, pv, seed * 31)), dv = cv - (pv + Noise.hash(pu, pv, seed * 37));
                    float dd = du * du + dv * dv;
                    if (dd < f1) {
                        f2 = f1;
                        f1 = dd;
                        cell = pu * 7919 + pv;
                    } else if (dd < f2) {
                        f2 = dd;
                    }
                }
            }
            float edge = ((float) Math.sqrt(f2) - (float) Math.sqrt(f1)) * 0.03f;
            float tone = 0.7f + Noise.hash(cell, 1, seed * 3) * 0.5f;
            float width = 0.0012f + 0.0016f * Noise.value(hitS * 40f, hitA * 40f, seed * 23);
            boolean seam = edge < width;
            float grain = Noise.value(hitS * 60f, hitA * 8f, seed * 29);
            albedo = seam ? 0x0C0806 : scale(0x3A2E26, tone * (0.85f + 0.3f * grain));
            // A light skin of grey ash here and there on the hot side.
            if (!seam && heat > 0.45f && Noise.value(hitS * 12f, hitA * 12f, seed * 5) > 0.6f) albedo = mix(albedo, 0x6E6660, 0.4f);
            float seamHeat = heat * (0.3f + 0.9f * Noise.value(hitS * 14f, hitA * 20f, seed * 7));
            if (seam && seamHeat > 0.5f) ember = Math.min(255, Math.round(seamHeat * 230f));
            // Now and then a whole block glows, on the underside and the flame side.
            if (!seam && heat > 0.5f && Noise.hash(cell, 2, seed * 11) > 0.9f) {
                ember = Math.round(90 + 90 * heat * Math.min(1f, edge / 0.006f));
            }
            ph = (int) (Noise.value(hitS * 6f, hitA * 6f, seed * 13) * 255f);
        }
        if (layer >= 0) {
            store(i, albedo, 1f, BOUNCE * 0.35f, logAmbient[layer], logFire[layer], logFireRight, true, false);
            // A log layer has one fire buffer: fold the right half in.
            logFire[layer][i] = addRgb(logFire[layer][i], logFireRight[i]);
            emberLog[layer][i] = (byte) ember;
            phaseLog[layer][i] = (byte) ph;
        } else {
            store(i, albedo, 1f, BOUNCE * 0.35f, ambient, fireL, fireR, false, false);
            emberBack[i] = (byte) ember;
            phaseBack[i] = (byte) ph;
        }
    }
}

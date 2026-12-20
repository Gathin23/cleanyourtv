package io.github.cleanyourtv.fireplace;

import java.util.Random;

/**
 * The moving parts: three layers of flame tongues at different depths in the fire (tall ones rising off the back
 * logs, more between the logs, short ones licking over the front logs), the glow of the fire leaning gently from side
 * to side, and sparks drifting up. Tongues are placed in metres and projected, so nearer flames are bigger and the
 * layers move with parallax. Everything moves on sums of sines and a scrolling noise tile, so nothing jumps; the
 * tongues also wander and wax and wane over minutes. Deterministic for a seed; step() allocates nothing.
 */
final class Fire {

    static final int LAYERS = 3;
    /**
     * Every layer's field covers screen columns FX..FX+2*FW and rows 0..2*FH; a field cell is 2x2 screen pixels,
     * which the renderer interpolates and dithers per pixel.
     */
    static final int FX = 40, FW = 280, FH = 176;
    static final int MAX_SPARKS = 40;
    private static final int TILE = 128, TILE_MASK = TILE - 1;
    private static final float TWO_PI = 6.2831855f;
    /** How fast the flames rise and lick, relative to a slow fire. */
    private static final float PACE = 1.35f;

    /** Per layer: depth z (m), base height y (m), x from and to (m), tongue count, height and width (m), brightness. */
    private static final float[][] LAYER = {
            {0.33f, 0.13f, -0.31f, 0.31f, 7, 0.68f, 0.06f, 1.0f},
            {0.25f, 0.11f, -0.27f, 0.29f, 6, 0.50f, 0.055f, 1.15f},
            {0.15f, 0.11f, -0.30f, 0.30f, 4, 0.16f, 0.032f, 1.2f},
    };
    static final int MAX_TONGUES = 7;

    /** Flame heat 0..1 per layer, row-major FW x FH; zero outside columns rowStart..rowEnd of each row. */
    final float[][] flame = new float[LAYERS][FW * FH];
    final int[][] rowStart = new int[LAYERS][FH], rowEnd = new int[LAYERS][FH];
    /** Screen row of each layer's base line; nothing burns below it. */
    final int[] baseY = new int[LAYERS];
    final float[] gain = new float[LAYERS];

    final float[] sparkX = new float[MAX_SPARKS], sparkY = new float[MAX_SPARKS];
    final float[] sparkLife = new float[MAX_SPARKS], sparkAge = new float[MAX_SPARKS];
    private final float[] sparkVy = new float[MAX_SPARKS], sparkPhase = new float[MAX_SPARKS];

    private final float[] noise = new float[TILE * TILE];
    private final int[] tongues = new int[LAYERS];
    private final float[] scale = new float[LAYERS];
    private final float[][] tBase = new float[LAYERS][MAX_TONGUES], tWidth = new float[LAYERS][MAX_TONGUES];
    private final float[][] tHeight = new float[LAYERS][MAX_TONGUES], tPhase = new float[LAYERS][MAX_TONGUES];
    private final float[][] tFreq = new float[LAYERS][MAX_TONGUES], tSide = new float[LAYERS][MAX_TONGUES];
    /** Each tongue's own pace, lean (screen px across per px up) and patch of the noise tile. */
    private final float[][] tSpeed = new float[LAYERS][MAX_TONGUES], tLean = new float[LAYERS][MAX_TONGUES];
    private final int[][] tOff = new int[LAYERS][MAX_TONGUES];
    private final int[] scrollA = new int[MAX_TONGUES], scrollB = new int[MAX_TONGUES];
    private final float[] rowCx = new float[MAX_TONGUES * FH], rowInvHw = new float[MAX_TONGUES * FH];
    private final float[] rowHw = new float[MAX_TONGUES * FH], rowAmp = new float[MAX_TONGUES * FH];
    private final float[] phase = new float[8];

    private final Random rng;
    private float time;
    private float glow, lean;
    private float sparkDebt;

    Fire(long seed) {
        rng = new Random(seed);
        int s = (int) seed;
        for (int y = 0; y < TILE; y++) {
            for (int x = 0; x < TILE; x++) {
                noise[y * TILE + x] = 0.55f * Noise.tiled(x / 16f, y / 16f, TILE / 16, s)
                        + 0.30f * Noise.tiled(x / 8f, y / 8f, TILE / 8, s + 1)
                        + 0.15f * Noise.tiled(x / 4f, y / 4f, TILE / 4, s + 2);
            }
        }
        for (int l = 0; l < LAYERS; l++) {
            float[] p = LAYER[l];
            float z = p[0];
            scale[l] = Hearth.pixelsPerMetre(z);
            baseY[l] = Math.round(Hearth.screenY(p[1], z));
            gain[l] = p[7];
            int n = (int) p[4];
            tongues[l] = n;
            for (int i = 0; i < n; i++) {
                float u = (i + 0.5f) / n;
                float x = p[2] + u * (p[3] - p[2]) + (rng.nextFloat() - 0.5f) * 0.05f;
                tBase[l][i] = Hearth.screenX(x, z);
                tSide[l][i] = u * 2f - 1f;
                float mid = 1f - Math.abs(u - 0.5f) * 1.5f;
                tHeight[l][i] = scale[l] * p[5] * (0.55f + 0.45f * mid + rng.nextFloat() * 0.35f);
                // Some tongues burn broad, like flames from a split face of a log; the rest stay slim.
                float broad = rng.nextFloat() < 0.4f ? 1.5f + rng.nextFloat() * 0.4f : 0.85f + rng.nextFloat() * 0.25f;
                tWidth[l][i] = scale[l] * p[6] * (0.85f + 0.3f * mid) * broad;
                tPhase[l][i] = rng.nextFloat() * TWO_PI;
                tFreq[l][i] = 0.5f + rng.nextFloat() * 0.45f;
                tSpeed[l][i] = 0.7f + rng.nextFloat() * 0.8f;
                // Outer tongues lean outward a little, as in a real fire drawing air from the sides.
                tLean[l][i] = tSide[l][i] * 0.18f + (rng.nextFloat() - 0.5f) * 0.2f;
                tOff[l][i] = rng.nextInt(TILE);
            }
        }
        for (int i = 0; i < phase.length; i++) phase[i] = rng.nextFloat() * TWO_PI;
        step(0f);
    }

    /** The fire's light, about 0.8..1.0. */
    float glow() {
        return glow;
    }

    /** The light of the left and right halves of the fire; they lean slowly against each other. */
    float glowLeft() {
        return glow * (1f + lean);
    }

    float glowRight() {
        return glow * (1f - lean);
    }

    float time() {
        return time;
    }

    void step(float dt) {
        time += dt;
        float t = time;
        glow = 0.875f + 0.035f * sin(TWO_PI * t / 70f + phase[0]) + 0.035f * sin(0.83f * t + phase[1])
                + 0.025f * sin(2.1f * t + phase[2]) + 0.015f * sin(4.3f * t + phase[3]) + 0.006f * sin(7.9f * t + phase[4]);
        lean = 0.07f * sin(0.21f * t + phase[5]) + 0.035f * sin(0.53f * t + phase[6]);
        for (int l = 0; l < LAYERS; l++) stepLayer(l, t);
        stepSparks(dt, t);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static final int SIN_N = 1024;
    private static final float[] SIN = new float[SIN_N];

    static {
        for (int i = 0; i < SIN_N; i++) SIN[i] = (float) Math.sin(i * TWO_PI / SIN_N);
    }

    /** Table sine for the per-row work, where Math.sin costs too much on a TV. */
    private static float fastSin(float a) {
        return SIN[(int) (a * (SIN_N / TWO_PI)) & (SIN_N - 1)];
    }

    private void stepLayer(int l, float t) {
        float lift = 0.76f + 0.3f * glow;
        float[] fl = flame[l];
        int[] rs = rowStart[l], re = rowEnd[l];
        int base = baseY[l];
        float px = scale[l];
        for (int row = 0; row < FH; row++) {
            // Clear last frame's span, so the field is zero outside this frame's.
            for (int x = rs[row], o = row * FW; x < re[row]; x++) fl[o + x] = 0f;
            rs[row] = FW;
            re[row] = 0;
        }
        float pt = t * PACE;
        // The noise scrolls up at a speed in proportion to the layer's size, so near flames rise faster on screen.
        float rise = px / 1000f * 2.0f;
        for (int i = 0; i < tongues[l]; i++) {
            float ph = tPhase[l][i], f = tFreq[l][i], sp = tSpeed[l][i];
            float tt = pt * sp;
            scrollA[i] = (int) (tt * 23f * rise) + tOff[l][i];
            scrollB[i] = (int) (tt * 9f * rise) + tOff[l][i] * 3;
            // Minutes-long wander of where each tongue stands and how tall it burns.
            float bx = tBase[l][i] + 0.03f * px * sin(TWO_PI * t / (140f + 17f * i + 31f * l) + ph);
            float h = tHeight[l][i] * lift * (1f + 1.6f * lean * tSide[l][i])
                    * (0.86f + 0.10f * sin(TWO_PI * t / (75f + 11f * i + 7f * l) + ph * 1.3f))
                    * (0.84f + 0.10f * sin(f * tt + ph) + 0.06f * sin(2.3f * f * tt + ph * 1.7f));
            float sway = 0.02f * px * sin(0.6f * f * tt + ph * 2.1f);
            float lean = tLean[l][i];
            float lickAmp = 0.018f * px;
            for (int row = 0; row < FH; row++) {
                int k = i * FH + row;
                float dy = base - (row * 2 + 1f);
                float u = dy / h;
                // Below the base the tongue fades in over a fixed 10 px, behind a log.
                if (dy < -10f || u >= 1f) {
                    rowAmp[k] = 0f;
                    continue;
                }
                float uu = Math.max(0f, u);
                // An S-shaped lick travelling up the tongue, bigger toward the tip.
                float lick = lickAmp * uu * fastSin(uu * 4.2f - tt * 1.7f * f + ph);
                float cx = bx + sway * uu * uu + lick + lean * Math.max(0f, dy) - FX;
                float q = (float) Math.sqrt(1f - uu);
                // (1 - uu)^0.75 without Math.pow, which is slow on 32-bit ARM.
                float hw = tWidth[l][i] * q * (float) Math.sqrt(q) * Math.min(1f, 0.75f + uu * 2.5f);
                // Into field columns, two screen pixels each.
                hw = Math.max(0.8f, hw) * 0.5f;
                cx *= 0.5f;
                rowCx[k] = cx;
                rowInvHw[k] = 1f / hw;
                rowHw[k] = hw;
                rowAmp[k] = (dy < 0f ? 1f + dy / 10f : 1f) * (0.95f - 0.5f * uu);
                int a = Math.max(0, (int) (cx - hw)), b = Math.min(FW, (int) (cx + hw) + 1);
                if (a < rs[row]) rs[row] = a;
                if (b > re[row]) re[row] = b;
            }
        }
        int drift = (int) (6f * sin(t * 0.37f + l));
        for (int row = 0; row < FH; row++) {
            int x0 = rs[row], x1 = re[row];
            if (x0 >= x1) continue;
            float dy = base - (row * 2 + 1f);
            float hgt = Math.max(0f, dy / (0.13f * px));
            float erode = 0.14f + 0.5f * Math.min(1.3f, hgt);
            int o = row * FW;
            // Each tongue is eroded by its own patch of noise rising at its own pace, then they add up.
            for (int i = 0; i < tongues[l]; i++) {
                int k = i * FH + row;
                float a = rowAmp[k];
                if (a == 0f) continue;
                float cx = rowCx[k], inv = rowInvHw[k], hw = rowHw[k];
                int xa = Math.max(x0, (int) (cx - hw)), xb = Math.min(x1, (int) (cx + hw) + 1);
                // Noise sampled at half or quarter screen height, so it carves long upward streaks, not blotches.
                int na = ((row + scrollA[i]) & TILE_MASK) * TILE, nb = (((row >> 1) + scrollB[i]) & TILE_MASK) * TILE;
                int ox = tOff[l][i] + drift;
                for (int x = xa; x < xb; x++) {
                    float d = 1f - Math.abs(x + 0.5f - cx) * inv;
                    if (d <= 0f) continue;
                    float n1 = noise[na + ((x + ox) & TILE_MASK)];
                    float n2 = noise[nb + (((x >> 1) + ox) & TILE_MASK)];
                    float v = d * a * (0.75f + 0.6f * n2) - erode * n1 * (0.5f + n1);
                    if (v > 0f) fl[o + x] += v;
                }
            }
            for (int x = x0; x < x1; x++) if (fl[o + x] > 1f) fl[o + x] = 1f;
        }
    }

    private void stepSparks(float dt, float t) {
        float debt = sparkDebt + dt * 1.4f;
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (sparkLife[i] > 0f) {
                sparkAge[i] += dt;
                sparkY[i] += sparkVy[i] * dt;
                sparkX[i] += 9f * (float) Math.cos(t * 1.3f + sparkPhase[i]) * dt;
                if (sparkAge[i] >= sparkLife[i] || sparkY[i] < 4f || sparkX[i] < 20f || sparkX[i] > Hearth.W - 21) {
                    sparkLife[i] = 0f;
                }
            } else if (debt >= 1f) {
                debt -= 1f;
                sparkX[i] = 160f + rng.nextFloat() * 320f;
                sparkY[i] = baseY[1] - 10f - rng.nextFloat() * 30f;
                sparkVy[i] = -(40f + rng.nextFloat() * 40f);
                sparkLife[i] = 2f + rng.nextFloat() * 2.2f;
                sparkAge[i] = 0f;
                sparkPhase[i] = rng.nextFloat() * TWO_PI;
            }
        }
        // A spark with no free slot is dropped, not saved up for a burst later.
        sparkDebt = Math.min(debt, 1f);
    }
}

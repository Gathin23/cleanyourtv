package io.github.cleanyourtv.fireplace;

/**
 * Composes a 640x360 frame: the hearth's ambient light plus its left and right fire light times their glow,
 * Bayer-dithered to 64 levels a channel; the embers of the coal bed and the back logs; then, from back to front, the
 * back flames, the middle logs, the middle flames, the front logs and the front flames, so the fire has depth; then
 * the sparks.
 * Integer maths in the per-pixel loops; render() allocates nothing.
 */
final class FireRenderer {

    private static final int W = Hearth.W, H = Hearth.H;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    /** Light the flames add, from the faint red edge to the dense core; added over a lit wall the core goes pale gold. */
    private static final int[] FLAME = {0, 0x2A0802, 0x4C1004, 0x7A1E06, 0xA8340A, 0xD04E10, 0xE86A18, 0xF08A26, 0xF4A63C, 0xF6BE5C, 0xF8D488};
    private static final int[] EMBER = {0x3A0E06, 0x7A220A, 0xB43C0E, 0xE0661C, 0xF39A3A};
    private static final int SIN_N = 256;
    private static final float[] SIN = new float[SIN_N];

    static {
        for (int i = 0; i < SIN_N; i++) SIN[i] = (float) Math.sin(i * 2 * Math.PI / SIN_N);
    }

    private final Hearth hearth;
    /** The lit hearth, half its rows recomposed each frame: the glow moves too slowly for that to show. */
    private final int[] bg = new int[W * H];
    private boolean bgReady;
    private int parity;
    /** Pixels the ember passes touch: embers of the background, then the middle and front log layers. */
    private final int[] backIdx, midIdx, frontIdx;

    FireRenderer(Hearth hearth) {
        this.hearth = hearth;
        backIdx = indices(hearth.emberBack, null);
        midIdx = indices(hearth.emberLog[0], hearth.logAmbient[0]);
        frontIdx = indices(hearth.emberLog[1], hearth.logAmbient[1]);
    }

    private static int[] indices(byte[] ember, int[] log) {
        int n = 0;
        for (int i = 0; i < W * H; i++) if (ember[i] != 0 || (log != null && log[i] != 0)) n++;
        int[] idx = new int[n];
        n = 0;
        for (int i = 0; i < W * H; i++) if (ember[i] != 0 || (log != null && log[i] != 0)) idx[n++] = i;
        return idx;
    }

    void render(Fire fire, int[] out) {
        int kl = Math.round(fire.glowLeft() * 256f), kr = Math.round(fire.glowRight() * 256f);
        int k = Math.round(fire.glow() * 256f);
        // Embers breathe on their own phases, about once every seven seconds.
        int tick = (int) (fire.time() * 0.9f * SIN_N / 6.2832f);
        composeLight(kl, kr, bgReady ? parity : -1);
        bgReady = true;
        parity = (parity + 1) % 3;
        System.arraycopy(bg, 0, out, 0, W * H);
        drawEmbers(backIdx, hearth.emberBack, hearth.phaseBack, null, null, k, tick, out);
        drawFlames(fire, 0, out);
        drawEmbers(midIdx, hearth.emberLog[0], hearth.phaseLog[0], hearth.logAmbient[0], hearth.logFire[0], k, tick, out);
        drawFlames(fire, 1, out);
        drawEmbers(frontIdx, hearth.emberLog[1], hearth.phaseLog[1], hearth.logAmbient[1], hearth.logFire[1], k, tick, out);
        drawFlames(fire, 2, out);
        drawSparks(fire, out);
    }

    /** Recomposes every third row, from row parity, into bg, or all rows when parity is -1. The glow moves too slowly per frame for the bands to show. */
    private void composeLight(int kl, int kr, int parity) {
        int[] amb = hearth.ambient, fl = hearth.fireL, fr = hearth.fireR, out = bg;
        for (int y = Math.max(0, parity); y < H; y += parity < 0 ? 1 : 3) {
            int o = y * W, by = (y & 3) << 2;
            for (int x = 0; x < W; x++) {
                int i = o + x;
                int a = amb[i], l = fl[i], r = fr[i];
                int d = BAYER[by | (x & 3)] >> 2;
                int cr = ((a >> 16) & 255) + ((((l >> 16) & 255) * kl + ((r >> 16) & 255) * kr) >> 8) + d;
                int cg = ((a >> 8) & 255) + ((((l >> 8) & 255) * kl + ((r >> 8) & 255) * kr) >> 8) + d;
                int cb = (a & 255) + (((l & 255) * kl + (r & 255) * kr) >> 8) + d;
                if (cr > 255) cr = 255;
                if (cg > 255) cg = 255;
                if (cb > 255) cb = 255;
                out[i] = 0xFF000000 | ((cr & 0xFC) << 16) | ((cg & 0xFC) << 8) | (cb & 0xFC);
            }
        }
    }

    /** Ember layer over the listed pixels; with logAmb set it first paints the front logs, lit by the fire. */
    private void drawEmbers(int[] idx, byte[] em, byte[] ph, int[] logAmb, int[] logFire, int k, int tick, int[] out) {
        for (int i : idx) {
            if (logAmb != null) {
                int a = logAmb[i];
                if (a != 0) {
                    int f = logFire[i];
                    int r = ((a >> 16) & 255) + ((((f >> 16) & 255) * k) >> 8);
                    int g = ((a >> 8) & 255) + ((((f >> 8) & 255) * k) >> 8);
                    int b = (a & 255) + (((f & 255) * k) >> 8);
                    out[i] = 0xFF000000 | (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
                }
            }
            int e = em[i] & 255;
            if (e == 0) continue;
            float pulse = 0.6f + 0.4f * SIN[(tick + (ph[i] & 255)) & (SIN_N - 1)];
            float lvl = e / 255f * pulse * (0.7f + 0.3f * k / 256f);
            int x = i % W, y = i / W;
            int level = (int) (lvl * 5.2f + (BAYER[((y & 3) << 2) | (x & 3)] - 7.5f) / 16f);
            if (level < 0) continue;
            if (level > 4) level = 4;
            out[i] = 0xFF000000 | (level == 0 ? blend(out[i], EMBER[0], 150) : EMBER[level]);
        }
    }

    /** Flames are light, not paint: their colour is added to what is behind, so thin flame stays see-through. */
    private void drawFlames(Fire fire, int layer, int[] out) {
        float[] fl = fire.flame[layer];
        int[] rs = fire.rowStart[layer], re = fire.rowEnd[layer];
        float g = 10.4f * fire.gain[layer];
        for (int y = 0; y < Fire.FH * 2; y++) {
            // A field cell is 2x2 pixels: odd rows and columns take the mean with the next cell (zero off the span).
            int r = y >> 1, r2 = (y & 1) == 0 || r + 1 == Fire.FH ? r : r + 1;
            int c0 = Math.min(rs[r], rs[r2]), c1 = Math.max(re[r], re[r2]);
            if (c0 >= c1) continue;
            int by = (y & 3) << 2, o = y * W + Fire.FX, fa = r * Fire.FW, fb = r2 * Fire.FW;
            for (int c = c0; c < c1; c++) {
                float v0 = (fl[fa + c] + fl[fb + c]) * 0.5f;
                float v1 = c + 1 < Fire.FW ? (fl[fa + c + 1] + fl[fb + c + 1]) * 0.5f : 0f;
                if (v0 <= 0.03f && v1 <= 0.03f) continue;
                int x = c << 1;
                addFlame(out, o + x, v0 * g + (BAYER[by | ((x + Fire.FX) & 3)] - 7.5f) / 16f);
                addFlame(out, o + x + 1, (v0 + v1) * 0.5f * g + (BAYER[by | ((x + 1 + Fire.FX) & 3)] - 7.5f) / 16f);
            }
        }
    }

    private static void addFlame(int[] out, int i, float lv) {
        int level = (int) lv;
        if (level <= 0) return;
        if (level > 10) level = 10;
        int c = FLAME[level], b = out[i];
        int r = ((b >> 16) & 255) + ((c >> 16) & 255), gr = ((b >> 8) & 255) + ((c >> 8) & 255), bl = (b & 255) + (c & 255);
        out[i] = 0xFF000000 | (Math.min(255, r) << 16) | (Math.min(255, gr) << 8) | Math.min(255, bl);
    }

    private void drawSparks(Fire fire, int[] out) {
        for (int i = 0; i < Fire.MAX_SPARKS; i++) {
            float life = fire.sparkLife[i];
            if (life <= 0f) continue;
            float age = fire.sparkAge[i] / life;
            int x = (int) fire.sparkX[i], y = (int) fire.sparkY[i];
            if (x < 0 || x >= W || y < 0 || y >= H - 1) continue;
            int c = age < 0.3f ? 0xF8C676 : age < 0.7f ? 0xEE8A2C : 0xB43C0E;
            int alpha = age < 0.7f ? 255 : (int) ((1f - age) / 0.3f * 255f);
            int i0 = y * W + x;
            out[i0] = 0xFF000000 | blend(out[i0], c, alpha);
            // A faint trail one pixel below.
            out[i0 + W] = 0xFF000000 | blend(out[i0 + W], c, alpha / 3);
        }
    }

    /** Mixes c over base with alpha 0..255; returns 0xRRGGBB. */
    private static int blend(int base, int c, int alpha) {
        int ia = 255 - alpha;
        int r = (((base >> 16) & 255) * ia + ((c >> 16) & 255) * alpha) / 255;
        int g = (((base >> 8) & 255) * ia + ((c >> 8) & 255) * alpha) / 255;
        int b = ((base & 255) * ia + (c & 255) * alpha) / 255;
        return (r << 16) | (g << 8) | b;
    }
}

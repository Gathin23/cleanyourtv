package io.github.cleanyourtv.fireplace;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FireTest {

    private static final float DT = 1 / 30f;

    private static void run(Fire f, float seconds) {
        for (int i = 0, n = Math.round(seconds / DT); i < n; i++) f.step(DT);
    }

    @Test
    public void sameSeedSameFire() {
        Fire a = new Fire(7), b = new Fire(7);
        run(a, 20f);
        run(b, 20f);
        for (int l = 0; l < Fire.LAYERS; l++) assertArrayEquals(a.flame[l], b.flame[l], 0f);
        assertArrayEquals(a.sparkY, b.sparkY, 0f);
        assertEquals(a.glow(), b.glow(), 0f);
    }

    @Test
    public void flamesBurnAboveTheirLogsInEveryLayer() {
        Fire f = new Fire(3);
        for (int s = 0; s < 60; s++) {
            run(f, 0.5f);
            for (int l = 0; l < Fire.LAYERS; l++) {
                float max = 0f;
                for (int row = 0; row < Fire.FH; row++) {
                    assertTrue(f.rowStart[l][row] >= 0 && f.rowEnd[l][row] <= Fire.FW);
                    for (int x = f.rowStart[l][row]; x < f.rowEnd[l][row]; x++) {
                        float v = f.flame[l][row * Fire.FW + x];
                        assertTrue("heat out of range: " + v, v >= 0f && v <= 1f);
                        if (row * 2 >= f.baseY[l] + 10) assertEquals("flame below its base", 0f, v, 0f);
                        max = Math.max(max, v);
                    }
                }
                assertTrue("layer " + l + " went out", max > 0.5f);
            }
        }
        // Nearer layers stand lower on the screen.
        assertTrue(f.baseY[0] < f.baseY[1] && f.baseY[1] < f.baseY[2]);
    }

    @Test
    public void glowBreathesGently() {
        Fire f = new Fire(11);
        float lo = 9f, hi = 0f, prevL = f.glowLeft(), prevR = f.glowRight();
        for (int i = 0; i < 30 * 600; i++) {
            f.step(DT);
            lo = Math.min(lo, Math.min(f.glowLeft(), f.glowRight()));
            hi = Math.max(hi, Math.max(f.glowLeft(), f.glowRight()));
            // No sudden jumps in the light, so the Ambilight edge never flashes.
            assertTrue(Math.abs(f.glowLeft() - prevL) < 0.02f && Math.abs(f.glowRight() - prevR) < 0.02f);
            prevL = f.glowLeft();
            prevR = f.glowRight();
        }
        assertTrue("glow range " + lo + ".." + hi, lo > 0.65f && hi < 1.1f && hi - lo > 0.1f);
    }

    @Test
    public void sparksStayOnScreen() {
        Fire f = new Fire(5);
        int seen = 0;
        for (int i = 0; i < 30 * 120; i++) {
            f.step(DT);
            for (int s = 0; s < Fire.MAX_SPARKS; s++) {
                if (f.sparkLife[s] <= 0f) continue;
                seen++;
                assertTrue(f.sparkX[s] >= 0 && f.sparkX[s] < Hearth.W);
                assertTrue(f.sparkY[s] >= 0 && f.sparkY[s] < Hearth.H);
            }
        }
        assertTrue("no sparks", seen > 0);
    }

    @Test
    public void edgesStayWarmForAmbilight() {
        FireRenderer r = new FireRenderer(new Hearth());
        int[] out = new int[Hearth.W * Hearth.H];
        Fire f = new Fire(1);
        for (int s = 0; s < 10; s++) {
            run(f, 3f);
            r.render(f, out);
            // Ambilight averages zones along the border: each zone of the outer 8% must be warm and never dark,
            // the bottom zones brighter than the top ones.
            int dy = Hearth.H * 8 / 100, dx = Hearth.W * 8 / 100;
            for (int zx = 0; zx < Hearth.W; zx += 80) {
                int[] top = zone(out, zx, 0, 80, dy), bot = zone(out, zx, Hearth.H - dy, 80, dy);
                assertTrue("bottom zone at " + zx + ": " + bot[0] + "," + bot[2], bot[0] > 45 && bot[0] > bot[2] * 2);
                assertTrue("top zone at " + zx + ": " + top[0] + "," + top[2], top[0] > 20 && top[0] > top[2] * 2);
                assertTrue("bottom " + bot[0] + " not above top " + top[0] + " at " + zx, bot[0] > top[0]);
            }
            for (int zy = 0; zy < Hearth.H; zy += 60) {
                int[] left = zone(out, 0, zy, dx, 60), right = zone(out, Hearth.W - dx, zy, dx, 60);
                assertTrue("side zones at " + zy + ": " + left[0] + "," + right[0], left[0] > 25 && right[0] > 25 && left[0] > left[2] * 2);
            }
        }
        for (int c : out) assertEquals(0xFF, c >>> 24);
    }

    @Test
    public void savedHearthRendersTheSame() throws Exception {
        Hearth baked = new Hearth();
        java.io.File f = java.io.File.createTempFile("hearth", ".bin");
        f.deleteOnExit();
        try (java.nio.channels.FileChannel ch = new java.io.RandomAccessFile(f, "rw").getChannel()) {
            baked.write(ch);
        }
        Hearth read;
        try (java.nio.channels.FileChannel ch = new java.io.RandomAccessFile(f, "r").getChannel()) {
            read = Hearth.read(ch);
        }
        int[] a = new int[Hearth.W * Hearth.H], b = new int[Hearth.W * Hearth.H];
        Fire f1 = new Fire(9), f2 = new Fire(9);
        run(f1, 2f);
        run(f2, 2f);
        new FireRenderer(baked).render(f1, a);
        new FireRenderer(read).render(f2, b);
        assertArrayEquals(a, b);
    }

    /** Average red, green and blue of a rectangle. */
    private static int[] zone(int[] px, int x0, int y0, int w, int h) {
        long r = 0, g = 0, b = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                int c = px[y * Hearth.W + x];
                r += red(c);
                g += (c >> 8) & 255;
                b += blue(c);
            }
        }
        int n = w * h;
        return new int[] {(int) (r / n), (int) (g / n), (int) (b / n)};
    }

    private static int red(int c) {
        return (c >> 16) & 255;
    }

    private static int blue(int c) {
        return c & 255;
    }
}

package com.gathin.tvhome;

import java.util.Random;

/**
 * Where in the family of fractals the picture is. One formula, z to mix(z*z, z*z*z, cubic) + c,
 * from c the same everywhere (a Julia set) to c the point itself (a Mandelbrot set): every look is a point in that
 * space, and the way from one to the next is a smooth change of shape. The music moves c, the colours and the view.
 */
final class FractalField {
    static final int SPECTRUM = 24;
    private static final float MORPH_S = 7f;

    /** cubic, unused, mandel, kaleidoscope, its sectors, zoom, centre x and y, how far c is from the edge of the set. */
    private static final float[][] LOOKS = {
            {0, 0, 0, 0, 0, 0.95f, 0, 0, 1.08f},
            {0, 0, 0, 0, 0, 0.5f, 0.35f, 0.2f, 1.07f},
            {0, 0, 0, 0, 0, 0.7f, 0, 0, 1.05f},
            {0, 0, 0, 1, 0, 0.85f, 0, 0, 1.05f},
            {0, 0, 0, 1, 0, 0.7f, 0.12f, 0.08f, 1.06f},
            {1, 0, 0, 0, 0, 0.95f, 0, 0, 1.08f},
            {1, 0, 0, 0, 0, 0.5f, 0.3f, -0.3f, 1.07f},
            {1, 0, 0, 1, 0, 0.85f, 0, 0, 1.08f},
            {1, 0, 0, 1, 0, 0.65f, 0.1f, 0.1f, 1.06f},
            {0, 0, 1, 0, 0, 0.06f, -0.16f, 1.035f, 1f},
            {0, 0, 1, 0, 0, 0.05f, -0.56f, 0.645f, 1f},
            {0, 0, 1, 0, 0, 0.1f, -1.28f, 0.08f, 1f},
    };
    /** Between a square and a cube, or a Julia and a Mandelbrot set, lie plainer shapes: crossed now and then. */
    private static final float STAY_IN_FAMILY = 0.82f;
    private static final int[] SECTORS = {3, 5, 6, 8};
    static final int PARAMS = 9;

    /** The look as it is now, in the order of LOOKS. */
    final float[] now = new float[PARAMS];
    private final float[] from = new float[PARAMS];
    private float[] to;
    private int look;
    private float morph = 1f;
    boolean hurry;
    private float lookFor;
    private float angle;
    private float kick;
    private float kickTo;
    private float swell;
    private float breath;
    /** c of the Julia sets. */
    float cx;
    float cy;
    /** The colours' place on the wheel, how far apart they lie, and the bands' way through the picture. */
    float hue;
    float spread;
    float flow;
    float turn;
    float scale;
    /** How far from a Julia to a Mandelbrot set; never all the way, so the moving c bends that too. */
    float mandel;
    final float[] spectrum = new float[SPECTRUM + 1];
    private final Random random;

    FractalField(Random random) {
        this.random = random;
        restart();
    }

    /** Somewhere else, at once, for when the fractals come up again. */
    void restart() {
        look = random.nextInt(LOOKS.length);
        to = LOOKS[look];
        System.arraycopy(to, 0, now, 0, PARAMS);
        now[4] = SECTORS[random.nextInt(SECTORS.length)];
        morph = 1f;
        lookFor = 14f + random.nextFloat() * 8f;
        angle = random.nextFloat() * 6.28f;
        hue = random.nextFloat();
        spread = 0.2f;
    }

    void update(float dt, float[] bands, float energy, float bass, boolean beat, float strength) {
        if (morph < 1f) {
            morph = Math.min(1f, morph + dt / MORPH_S * (hurry ? Scene.HURRY_MORPH : 1f));
            float t = morph * morph * morph * (morph * (morph * 6 - 15) + 10);
            for (int k = 0; k < PARAMS; k++) if (k != 4) now[k] = from[k] + (to[k] - from[k]) * t;
            // A zoom is only even when its steps are factors.
            now[5] = (float) (from[5] * Math.pow(to[5] / from[5], t));
        } else {
            lookFor -= hurry ? dt * Scene.HURRY : dt;
            if (lookFor <= 0 && (beat || lookFor < -5f)) next();
        }
        // A beat pushes the shape on, and the push dies away: a jump in speed, not in place.
        if (beat) kickTo += 0.10f + 0.16f * strength;
        float moved = (kickTo - kick) * (1f - (float) Math.exp(-dt / 0.35f));
        kick += moved;
        angle += dt * (0.03f + 0.16f * energy) + moved * 0.35f;
        swell += (bass - swell) * (1f - (float) Math.exp(-dt / 0.12f));
        breath += dt * (0.12f + 0.25f * energy);
        hue = (hue + dt * (0.008f + 0.035f * energy) + moved * 0.12f) % 1f;
        spread = 0.17f + 0.09f * (float) Math.sin(breath * 0.6f) + 0.08f * energy;
        flow += dt * (0.1f + 0.9f * energy) + moved * 0.6f;
        if (flow > 1000f) flow -= 1000f;
        turn += dt * (0.02f + 0.07f * energy);
        scale = now[5] * (1f + 0.12f * (float) Math.sin(breath * 0.8f) - 0.07f * swell);

        mandel = now[2] * (1f - 0.008f - 0.012f * swell);

        // The edge of the main body: a cardioid for the square, a nephroid for the cube. c runs along it, just outside.
        float q = now[0];
        float edge = now[8] + 0.02f * (float) Math.sin(breath * 1.3f) + 0.05f * swell * (1f - now[2]);
        double a = angle;
        float ax = (float) (0.5 * Math.cos(a) - 0.25 * Math.cos(2 * a));
        float ay = (float) (0.5 * Math.sin(a) - 0.25 * Math.sin(2 * a));
        float bx = (float) (0.57735 * Math.cos(a) - 0.19245 * Math.cos(3 * a));
        float by = (float) (0.57735 * Math.sin(a) - 0.19245 * Math.sin(3 * a));
        cx = (ax + (bx - ax) * q) * edge;
        cy = (ay + (by - ay) * q) * edge;

        for (int k = 0; k < SPECTRUM; k++) {
            int b = k * bands.length / SPECTRUM;
            float v = (bands[b] + bands[Math.min(bands.length - 1, b + 1)]) / 2;
            v *= v;
            spectrum[k] += (v - spectrum[k]) * (1f - (float) Math.exp(-dt / (v > spectrum[k] ? 0.05f : 0.3f)));
        }
        spectrum[SPECTRUM] = spectrum[0];
    }

    private void next() {
        // A Mandelbrot set is one shape, so one look at it is enough.
        boolean stay = LOOKS[look][2] == 0 && random.nextFloat() < STAY_IN_FAMILY;
        int n = (look + 1) % LOOKS.length;
        if (!hurry) do {
            n = random.nextInt(LOOKS.length);
        } while (n == look || stay && (LOOKS[n][0] != LOOKS[look][0] || LOOKS[n][2] != LOOKS[look][2]));
        look = n;
        // The sectors are whole: another number of them only while they do not show.
        if (now[3] < 0.001f) now[4] = SECTORS[random.nextInt(SECTORS.length)];
        System.arraycopy(now, 0, from, 0, PARAMS);
        to = LOOKS[look];
        morph = 0f;
        lookFor = 12f + random.nextFloat() * 10f;
    }
}

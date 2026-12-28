package io.github.betelheize.soundcheck;

/** The two test sounds: soft struck bells, worked out partial by partial. Each starts at frame 0. */
final class Bell {

    static final float PEAK = .5f;
    /** The rise: quick enough to place in time, curved enough not to click. */
    static final double RISE = .0015;

    private static final double[] PARTIAL = {1, 2, 3.01, 4.17, 5.43, 7.9};
    private static final double[] LOUD = {1, .55, .34, .26, .2, .13};
    private static final double[] LASTS = {.62, .42, .25, .15, .09, .04};

    private Bell() { }

    /** The bell of the falling drop. */
    static float[] drop(int rate) {
        return ring(rate, 784, 1.7);
    }

    /** The bell in the dark: lower, with more of the short high partials the ear finds a side by. */
    static float[] dark(int rate) {
        return ring(rate, 523.25, 1.7);
    }

    private static float[] ring(int rate, double hz, double seconds) {
        int n = (int) (rate * seconds);
        double[] a = new double[n];
        double peak = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) rate, v = 0;
            for (int p = 0; p < PARTIAL.length; p++) {
                v += LOUD[p] * Math.exp(-t / LASTS[p]) * Math.sin(2 * Math.PI * hz * PARTIAL[p] * t);
            }
            double rise = t >= RISE ? 1 : .5 - .5 * Math.cos(Math.PI * t / RISE);
            double end = Math.min(1, (n - 1 - i) / (.25 * rate));
            a[i] = v * rise * end * end;
            peak = Math.max(peak, Math.abs(a[i]));
        }
        float[] out = new float[n];
        for (int i = 0; i < n; i++) out[i] = (float) (PEAK * a[i] / peak);
        return out;
    }
}

package io.github.magicdude4eva.cuckooclock;

import java.util.Random;

/** The call of a cuckoo in the forest, worked out note by note: two notes, and the wood answering. */
final class Voice {

    static final int RATE = 22050;

    private Voice() { }

    static short[] samples() {
        double[] a = new double[(int) (RATE * 1.3)];
        note(a, 0, .17, 668, .045, .08, .004);
        note(a, .27, .30, 540, .05, .16, .006);
        echo(a, .21, .30);
        echo(a, .37, .16);
        double peak = 0;
        for (double v : a) peak = Math.max(peak, Math.abs(v));
        short[] out = new short[a.length];
        for (int i = 0; i < a.length; i++) {
            double end = Math.min(1, (a.length - i) / (.06 * RATE));     // never a click at the end
            out[i] = (short) (10500 * a[i] / peak * end);
        }
        return out;
    }

    private static void note(double[] a, double at, double len, double hz, double rise, double fall, double breath) {
        Random random = new Random(7);
        double phase = 0, air = 0, body = 0;
        int from = (int) (at * RATE), n = (int) (len * RATE);
        for (int i = 0; i < n && from + i < a.length; i++) {
            double t = i / (double) RATE;
            phase += 2 * Math.PI * hz * (1 + .014 * Math.exp(-t * 38) - .008 * t / len) / RATE;
            double env = Math.min(1, t / rise) * Math.min(1, (len - t) / fall);
            env = env * env * (3 - 2 * env);
            air += .35 * (random.nextGaussian() - air);                  // noise with the hiss and the rumble taken off
            body += .06 * (air - body);
            double puff = breath * (.5 + 2.2 * Math.exp(-t * 45));
            a[from + i] += env * (Math.sin(phase) + .05 * Math.sin(2 * phase) + .01 * Math.sin(3 * phase)) + Math.min(1, t / .006) * Math.min(1, (len - t) / fall) * puff * (air - body);
        }
    }

    private static void echo(double[] a, double after, double loud) {
        int d = (int) (after * RATE);
        for (int i = a.length - 1; i >= d; i--) a[i] += loud * a[i - d];
    }
}

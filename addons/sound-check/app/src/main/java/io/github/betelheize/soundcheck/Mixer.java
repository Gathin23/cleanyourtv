package io.github.betelheize.soundcheck;

/** Lays rings into the endless stream, each from its exact frame. Allocates nothing once made. */
final class Mixer {

    private static final int VOICES = 6;
    private static final float KNEE = .8f;

    private final float[][] voice = new float[VOICES][];
    private final long[] from = new long[VOICES];
    private final float[] left = new float[VOICES];
    private final float[] right = new float[VOICES];
    private long done;

    /** False if the frame has been written already, or every voice is busy. */
    synchronized boolean ring(float[] sound, long frame, float l, float r) {
        if (frame < done) return false;
        for (int v = 0; v < VOICES; v++) {
            if (voice[v] != null) continue;
            voice[v] = sound;
            from[v] = frame;
            left[v] = l;
            right[v] = r;
            return true;
        }
        return false;
    }

    /** The first frame no block holds yet. */
    synchronized long done() {
        return done;
    }

    /** Moves a ring to another frame; false if it has begun or the frame has been written already. */
    synchronized boolean move(long frame, long to) {
        if (frame < done || to < done) return false;
        for (int v = 0; v < VOICES; v++) {
            if (voice[v] == null || from[v] != frame) continue;
            from[v] = to;
            return true;
        }
        return false;
    }

    /** Drops the rings that have not begun, if any; the ones sounding go on, since cutting them would click. */
    synchronized boolean forget() {
        boolean any = false;
        for (int v = 0; v < VOICES; v++) {
            if (voice[v] == null || from[v] < done) continue;
            voice[v] = null;
            any = true;
        }
        return any;
    }

    /** Fills the next block of left and right samples. */
    synchronized void next(short[] out) {
        int frames = out.length / 2;
        for (int i = 0; i < frames; i++) {
            float l = 0, r = 0;
            for (int v = 0; v < VOICES; v++) {
                long at = done + i - from[v];
                if (voice[v] == null || at < 0 || at >= voice[v].length) continue;
                float s = voice[v][(int) at];
                l += left[v] * s;
                r += right[v] * s;
            }
            out[2 * i] = sample(l);
            out[2 * i + 1] = sample(r);
        }
        done += frames;
        for (int v = 0; v < VOICES; v++) {
            if (voice[v] != null && done - from[v] >= voice[v].length) voice[v] = null;
        }
    }

    /** Unchanged up to the knee, then bent so that no sum ever reaches full scale. */
    static short sample(float x) {
        float a = Math.abs(x);
        if (a > KNEE) a = KNEE + (1 - KNEE) * (1 - (float) Math.exp((KNEE - a) / (1 - KNEE)));
        return (short) Math.round(Math.copySign(a, x) * 32766);
    }
}

package com.gathin.overhead;

/**
 * One aircraft's trail: its drawn positions in screen (scene) px, oldest first, as x,y pairs in xy[0 .. 2 * len).
 * The burn-in drift is a translate of the whole scene, so the points need no correction for it. Pure Java, so the
 * buffer logic is tested on the JVM.
 *
 * <p>The setting ({@link Config#TRAILS}) picks one of four kinds:
 * <ul>
 * <li>{@link #SHORT}: as before the setting existed: every point, the last 180 (90 s at a point every 0.5 s), in a
 * fixed buffer, faded by index;</li>
 * <li>{@link #SECONDS}: the points no older than {@code limit} seconds;</li>
 * <li>{@link #LENGTH}: the newest points whose path length is at most {@code limit} px (km / Frame.mpp);</li>
 * <li>{@link #FULL}: the whole path since the aircraft was first seen, with a gentle fade on the oldest part.</li>
 * </ul>
 * For all but SHORT a point closer than {@code minStep} px to the last one is skipped (a hovering helicopter does
 * not fill the buffer), aux[i] holds the point's time (SECONDS) or the path length up to it (LENGTH, FULL), which
 * is what the fade is measured in, and the buffer starts at {@link #FIRST} points and doubles up to {@link #CAP}.
 * At the cap the oldest half is thinned to every other point, so the tail stays drawn.
 */
final class Trail {
    static final int SHORT = 0, SECONDS = 1, LENGTH = 2, FULL = 3;
    static final int SHORT_POINTS = 180;
    static final int FIRST = 64;
    static final int CAP = 4096;
    /** FULL: the oldest 30% of the path fades down to 35% of the head's alpha, no lower. */
    static final double FULL_FADE_PART = .3, FULL_FLOOR = .35;

    final int kind;
    /** Seconds (SECONDS) or px of path (LENGTH); unused otherwise. */
    final float limit;
    /** Px: a new point closer than this to the last one is skipped (all kinds but SHORT). */
    final float minStep;
    float[] xy;
    /** Per point: seconds since the first point (SECONDS), or path px since the first point (LENGTH, FULL). */
    float[] aux;
    int len;
    /** The first point's time, monotonic seconds; aux times are relative to it so a float keeps them exact. */
    private double t0 = Double.NaN;

    Trail(int kind, float limit, float minStep) {
        this.kind = kind;
        this.limit = limit;
        this.minStep = minStep;
        if (kind == SHORT) {
            xy = new float[2 * SHORT_POINTS];
        } else {
            xy = new float[2 * FIRST];
            aux = new float[FIRST];
        }
    }

    /**
     * A trail for a settings.txt {@code trail=} value: short, 30s, 60s, 120s, 300s, 2km ... 40km or full; anything
     * else is short. mpp = metres per screen px, step = the minimum distance between points in px.
     */
    static Trail forSetting(String setting, double mpp, float step) {
        int n = Config.trailNumber(setting);
        if ("full".equals(setting)) return new Trail(FULL, 0, step);
        if (n > 0 && setting.endsWith("km")) return new Trail(LENGTH, (float) (n * 1000 / mpp), step);
        if (n > 0 && setting.endsWith("s")) return new Trail(SECONDS, n, step);
        return new Trail(SHORT, 0, 0);
    }

    /** An empty trail of the same kind, for a new aircraft. */
    Trail fresh() {
        return new Trail(kind, limit, minStep);
    }

    /** Adds the position (x, y) at monotonic time t (seconds), then drops what the kind no longer keeps. */
    void add(float x, float y, double t) {
        if (kind == SHORT) {
            if (len == SHORT_POINTS) {
                System.arraycopy(xy, 2, xy, 0, xy.length - 2);
                len--;
            }
            xy[2 * len] = x;
            xy[2 * len + 1] = y;
            len++;
            return;
        }
        if (Double.isNaN(t0)) t0 = t;
        float a = kind == SECONDS ? (float) (t - t0) : 0;
        if (len > 0) {
            float dx = x - xy[2 * len - 2], dy = y - xy[2 * len - 1];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < minStep) {
                trim(t);
                return;
            }
            if (kind != SECONDS) a = aux[len - 1] + d;
        }
        if (len == CAP) thin();
        else if (len == aux.length) grow();
        xy[2 * len] = x;
        xy[2 * len + 1] = y;
        aux[len] = a;
        len++;
        trim(t);
    }

    /** Drops the oldest points beyond the limit: older than limit s, or beyond limit px of path. */
    private void trim(double t) {
        int drop = 0;
        if (kind == SECONDS) {
            float now = (float) (t - t0);
            while (drop < len && now - aux[drop] > limit) drop++;
        } else if (kind == LENGTH) {
            float head = aux[len - 1];
            while (drop < len - 1 && head - aux[drop] > limit) drop++;
        }
        if (drop == 0) return;
        System.arraycopy(xy, 2 * drop, xy, 0, 2 * (len - drop));
        System.arraycopy(aux, drop, aux, 0, len - drop);
        len -= drop;
    }

    /** Full buffer: every other point of the oldest half goes, the newer half stays as it is. */
    private void thin() {
        int half = len / 2, w = 0;
        for (int r = 0; r < len; r++) {
            if (r < half && (r & 1) == 1) continue;
            xy[2 * w] = xy[2 * r];
            xy[2 * w + 1] = xy[2 * r + 1];
            aux[w] = aux[r];
            w++;
        }
        len = w;
    }

    private void grow() {
        int cap = Math.min(CAP, aux.length * 2);
        float[] bxy = new float[2 * cap], baux = new float[cap];
        System.arraycopy(xy, 0, bxy, 0, 2 * len);
        System.arraycopy(aux, 0, baux, 0, len);
        xy = bxy;
        aux = baux;
    }

    /** The fade measure of the current position (x, y) at time now, the point after the last one; 0 for SHORT. */
    float headAux(float x, float y, double now) {
        if (kind == SHORT || len == 0) return 0;
        if (kind == SECONDS) return (float) (now - t0);
        float dx = x - xy[2 * len - 2], dy = y - xy[2 * len - 1];
        return aux[len - 1] + (float) Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * The fade, 0..1 of the head's alpha, of the part from point i to point end of the n = len + 1 points drawn (the
     * current position last, with fade measure head from {@link #headAux}). SHORT fades by index exactly as before,
     * SECONDS and LENGTH the same way along their time or length, FULL only its oldest part and not below the floor.
     */
    double fade(int i, int end, int n, int chunk, float head) {
        if (kind == SHORT) return Math.pow((i + chunk / 2.0) / n, 1.6);
        float lo = aux[0], span = head - lo;
        if (!(span > 0)) return 1;
        double f = ((at(i, head) + at(end, head)) / 2 - lo) / span;
        f = Math.max(0, Math.min(1, f));
        if (kind == FULL) return f >= FULL_FADE_PART ? 1 : FULL_FLOOR + (1 - FULL_FLOOR) * f / FULL_FADE_PART;
        return Math.pow(f, 1.6);
    }

    private float at(int j, float head) {
        return j < len ? aux[j] : head;
    }
}

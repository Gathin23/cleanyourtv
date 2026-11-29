package com.gathin.overhead;

/**
 * Engine helper: Douglas-Peucker line simplification on x0,y0,x1,y1,... (the prototype's dp()). Iterative,
 * because a long coastline would overflow a recursive version on Android's small thread stacks.
 */
final class Simplify {
    private Simplify() {}

    static float[] dp(float[] pts, float eps) {
        int n = pts.length / 2;
        if (n < 3) return pts;
        boolean[] keep = new boolean[n];
        keep[0] = keep[n - 1] = true;
        int[] stack = new int[2 * n];
        int sp = 0;
        stack[sp++] = 0;
        stack[sp++] = n - 1;
        while (sp > 0) {
            int b = stack[--sp], a = stack[--sp];
            if (b - a < 2) continue;
            double ax = pts[2 * a], ay = pts[2 * a + 1], bx = pts[2 * b], by = pts[2 * b + 1];
            double dx = bx - ax, dy = by - ay, len = Math.hypot(dx, dy);
            int imax = -1;
            double dmax = 0;
            for (int i = a + 1; i < b; i++) {
                double px = pts[2 * i], py = pts[2 * i + 1];
                // Distance to the chord; for a closed ring (a == b) the distance to that point.
                double d = len > 1e-6 ? Math.abs(dy * px - dx * py + bx * ay - by * ax) / len : Math.hypot(px - ax, py - ay);
                if (d > dmax) {
                    dmax = d;
                    imax = i;
                }
            }
            if (imax < 0 || dmax <= eps) continue;
            keep[imax] = true;
            stack[sp++] = a;
            stack[sp++] = imax;
            stack[sp++] = imax;
            stack[sp++] = b;
        }
        int m = 0;
        for (boolean k : keep) if (k) m++;
        float[] out = new float[2 * m];
        int j = 0;
        for (int i = 0; i < n; i++) {
            if (!keep[i]) continue;
            out[j++] = pts[2 * i];
            out[j++] = pts[2 * i + 1];
        }
        return out;
    }
}

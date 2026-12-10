package com.gathin.overhead;

import android.graphics.Path;

/** The mockup's plane silhouette and retro triangle, nose up, centred on the origin, in mockup pixels. */
final class Shapes {
    private static final float[] PLANE = {0, -13, 1.7f, -9.5f, 1.9f, -3.2f, 12, 3.2f, 12, 5.4f, 1.9f, 2.2f,
        1.5f, 8.4f, 4.8f, 10.9f, 4.8f, 12.6f, 0, 11.6f, -4.8f, 12.6f, -4.8f, 10.9f, -1.5f, 8.4f, -1.9f, 2.2f,
        -12, 5.4f, -12, 3.2f, -1.9f, -3.2f, -1.7f, -9.5f};
    private static final float[] TRI = {0, -14, 9, 11, 0, 6, -9, 11};

    private Shapes() {}

    static Path plane() {
        return poly(PLANE);
    }

    static Path tri() {
        return poly(TRI);
    }

    private static Path poly(float[] pts) {
        Path p = new Path();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) p.lineTo(pts[i], pts[i + 1]);
        p.close();
        return p;
    }
}

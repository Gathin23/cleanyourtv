package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.List;

/**
 * Unit-size wireframe solids for the ambience visualizer, each exactly {@link #SEGMENTS} line segments
 * (x1, y1, z1, x2, y2, z2), so one morphs into another segment by segment.
 */
final class WireObjects {
    static final int SEGMENTS = 120;
    static final float[][] ALL = {
            polyhedron(new float[][] {{1, 1, 1}, {1, -1, -1}, {-1, 1, -1}, {-1, -1, 1}},
                    new int[][] {{0, 1}, {0, 2}, {0, 3}, {1, 2}, {1, 3}, {2, 3}}, 0.62f),
            polyhedron(cubeVertices(),
                    new int[][] {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4},
                            {0, 4}, {1, 5}, {2, 6}, {3, 7}}, 0.6f),
            polyhedron(new float[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}},
                    new int[][] {{0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {1, 3}, {1, 4}, {1, 5},
                            {2, 4}, {4, 3}, {3, 5}, {5, 2}}, 1f),
            icosahedron(),
            polyhedron(new float[][] {{-1, -0.6f, -1}, {1, -0.6f, -1}, {1, -0.6f, 1}, {-1, -0.6f, 1}, {0, 1, 0}},
                    new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {0, 4}, {1, 4}, {2, 4}, {3, 4}}, 0.8f),
            torus(),
            globe(),
    };

    private WireObjects() {}

    private static float[][] cubeVertices() {
        float[][] v = new float[8][];
        for (int i = 0; i < 8; i++) v[i] = new float[] {(i & 1) == 0 ? -1 : 1, (i & 2) == 0 ? -1 : 1, (i & 4) == 0 ? -1 : 1};
        return v;
    }

    private static float[] polyhedron(float[][] vertices, int[][] edges, float scale) {
        List<float[]> lines = new ArrayList<>();
        for (int[] e : edges) {
            float[] a = vertices[e[0]];
            float[] b = vertices[e[1]];
            lines.add(new float[] {a[0] * scale, a[1] * scale, a[2] * scale, b[0] * scale, b[1] * scale, b[2] * scale});
        }
        return subdivide(lines);
    }

    private static float[] icosahedron() {
        float p = (float) ((1 + Math.sqrt(5)) / 2);
        float[][] v = {{-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0}, {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p},
                {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}};
        List<int[]> edges = new ArrayList<>();
        for (int i = 0; i < v.length; i++) {
            for (int j = i + 1; j < v.length; j++) {
                float dx = v[i][0] - v[j][0];
                float dy = v[i][1] - v[j][1];
                float dz = v[i][2] - v[j][2];
                if (Math.abs(dx * dx + dy * dy + dz * dz - 4f) < 0.01f) edges.add(new int[] {i, j});
            }
        }
        return polyhedron(v, edges.toArray(new int[0][]), 0.55f);
    }

    private static float[] torus() {
        List<float[]> lines = new ArrayList<>();
        int rings = 8;
        int steps = SEGMENTS / rings;
        for (int r = 0; r < rings; r++) {
            double a = 2 * Math.PI * r / rings;
            for (int s = 0; s < steps; s++) {
                lines.add(concat(torusPoint(a, 2 * Math.PI * s / steps), torusPoint(a, 2 * Math.PI * (s + 1) / steps)));
            }
        }
        return flatten(lines);
    }

    private static float[] torusPoint(double major, double minor) {
        double r = 0.75 + 0.3 * Math.cos(minor);
        return new float[] {(float) (r * Math.cos(major)), (float) (0.3 * Math.sin(minor)), (float) (r * Math.sin(major))};
    }

    private static float[] globe() {
        List<float[]> lines = new ArrayList<>();
        int circles = 6;
        int steps = SEGMENTS / circles;
        for (int c = 0; c < circles; c++) {
            for (int s = 0; s < steps; s++) {
                lines.add(concat(globePoint(c, circles, 2 * Math.PI * s / steps),
                        globePoint(c, circles, 2 * Math.PI * (s + 1) / steps)));
            }
        }
        return flatten(lines);
    }

    /** Half the circles are meridians, half parallels. */
    private static float[] globePoint(int circle, int circles, double t) {
        int half = circles / 2;
        if (circle < half) {
            double lon = Math.PI * circle / half;
            return new float[] {(float) (Math.cos(t) * Math.cos(lon)), (float) Math.sin(t), (float) (Math.cos(t) * Math.sin(lon))};
        }
        double lat = Math.PI * ((circle - half) + 1) / (half + 1) - Math.PI / 2;
        return new float[] {(float) (Math.cos(lat) * Math.cos(t)), (float) Math.sin(lat), (float) (Math.cos(lat) * Math.sin(t))};
    }

    /** Splits the edges into exactly SEGMENTS pieces, as evenly as the edge count allows. */
    private static float[] subdivide(List<float[]> edges) {
        List<float[]> out = new ArrayList<>();
        int n = edges.size();
        for (int e = 0; e < n; e++) {
            float[] edge = edges.get(e);
            int pieces = SEGMENTS / n + (e < SEGMENTS % n ? 1 : 0);
            for (int k = 0; k < pieces; k++) {
                float t0 = k / (float) pieces;
                float t1 = (k + 1) / (float) pieces;
                out.add(new float[] {
                        lerp(edge[0], edge[3], t0), lerp(edge[1], edge[4], t0), lerp(edge[2], edge[5], t0),
                        lerp(edge[0], edge[3], t1), lerp(edge[1], edge[4], t1), lerp(edge[2], edge[5], t1)});
            }
        }
        return flatten(out);
    }

    private static float[] concat(float[] a, float[] b) {
        return new float[] {a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    private static float[] flatten(List<float[]> lines) {
        float[] out = new float[SEGMENTS * 6];
        for (int i = 0; i < SEGMENTS; i++) System.arraycopy(lines.get(i), 0, out, i * 6, 6);
        return out;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}

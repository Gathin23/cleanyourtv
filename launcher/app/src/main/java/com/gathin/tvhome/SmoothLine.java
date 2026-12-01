package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * Anti-aliased thick lines for the ambience visualizer. GL lines have hard stair-stepped edges and open joints,
 * so each segment is a quad instead, shaded by its distance to the segment: soft edges, round ends, closed joints.
 * A curve is uploaded once and its kaleidoscope copies differ only in uniforms. On the GL thread.
 */
final class SmoothLine {
    private static final String VS =
            "attribute vec4 aSeg; attribute vec2 aNear; attribute vec2 aCorner; uniform vec2 uCenter; uniform vec2 uRot; uniform vec2 uRes;"
            + "uniform float uHalf; varying highp vec2 vLocal; varying highp float vLen; varying highp vec2 vNear;"
            + "vec2 place(vec2 p) { return uCenter + vec2(p.x * uRot.x - p.y * uRot.y, p.x * uRot.y + p.y * uRot.x); }"
            + "void main() {"
            + "  vec2 a = place(aSeg.xy); vec2 d = place(aSeg.zw) - a; float len = length(d);"
            + "  vec2 dir = len > 0.0001 ? d / len : vec2(1.0, 0.0); float r = uHalf * max(aNear.x, aNear.y) + 1.0; vNear = aNear;"
            + "  float along = aCorner.x > 0.75 ? len + r : aCorner.x > 0.25 ? 0.0 : -r;"
            + "  vec2 p = a + dir * along + vec2(-dir.y, dir.x) * aCorner.y * r;"
            + "  vLocal = vec2(along, aCorner.y * r); vLen = len;"
            + "  gl_Position = vec4(p / uRes * 2.0 - 1.0, 0.0, 1.0);"
            + "}";
    /** A line thinner than a pixel stays a pixel wide and gets fainter. */
    private static final String FS =
            "precision highp float; varying highp vec2 vLocal; varying highp float vLen; varying highp vec2 vNear;"
            + "uniform float uHalf; uniform vec4 uColor;"
            + "void main() {"
            + "  float x = clamp(vLocal.x, 0.0, vLen); float d = length(vec2(vLocal.x - x, vLocal.y));"
            + "  float near = mix(vNear.x, vNear.y, vLen > 0.0 ? x / vLen : 0.0); float own = uHalf * near;"
            + "  float h = max(own, 0.5);"
            + "  float a = clamp(h + 0.5 - d, 0.0, 1.0) * min(1.0, own * 2.0);"
            // What is far off is dim as well as thin.
            + "  gl_FragColor = vec4(uColor.rgb * clamp(0.1 + 0.9 * near, 0.0, 1.0), uColor.a * a);"
            + "}";

    private final int maxSegments;
    private final float[] segments;
    private final FloatBuffer segmentBuffer;
    private final FloatBuffer corners;
    /** All but the first without their round start, which the end of the one before has covered already. */
    private final FloatBuffer joined;
    private boolean strip;
    private final ShortBuffer indices;
    private int count;
    private int program;
    private int posSeg;
    private int posCorner;
    private int posNear;
    private final float[] nears;
    private final FloatBuffer nearBuffer;
    private boolean deep;
    private int uCenter;
    private int uRot;
    private int uRes;
    private int uHalf;
    private int uColor;

    SmoothLine(int maxSegments) {
        this.maxSegments = maxSegments;
        segments = new float[maxSegments * 16];
        nears = new float[maxSegments * 8];
        nearBuffer = ByteBuffer.allocateDirect(nears.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        segmentBuffer = ByteBuffer.allocateDirect(segments.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        corners = ByteBuffer.allocateDirect(maxSegments * 32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        joined = ByteBuffer.allocateDirect(maxSegments * 32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        indices = ByteBuffer.allocateDirect(maxSegments * 12).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int i = 0; i < maxSegments; i++) {
            corners.put(new float[] {0, -1, 0, 1, 1, -1, 1, 1});
            float start = i == 0 ? 0f : 0.5f;
            joined.put(new float[] {start, -1, start, 1, 1, -1, 1, 1});
            int v = i * 4;
            indices.put(new short[] {(short) v, (short) (v + 1), (short) (v + 2),
                    (short) (v + 2), (short) (v + 1), (short) (v + 3)});
        }
        corners.position(0);
        joined.position(0);
        indices.position(0);
    }

    void init() {
        program = AmbienceRenderer.program(VS, FS);
        posSeg = GLES20.glGetAttribLocation(program, "aSeg");
        posNear = GLES20.glGetAttribLocation(program, "aNear");
        posCorner = GLES20.glGetAttribLocation(program, "aCorner");
        uCenter = GLES20.glGetUniformLocation(program, "uCenter");
        uRot = GLES20.glGetUniformLocation(program, "uRot");
        uRes = GLES20.glGetUniformLocation(program, "uRes");
        uHalf = GLES20.glGetUniformLocation(program, "uHalf");
        uColor = GLES20.glGetUniformLocation(program, "uColor");
    }

    void release() {
        GLES20.glDeleteProgram(program);
    }

    /** points x, y pairs as one connected line. */
    void strip(float[] points, int n) {
        strip(points, n, null);
    }

    /** near, if there is one, has for every point how near it is as the first of a pair: 1 for neither near nor far. */
    void strip(float[] points, int n, float[] near) {
        strip = true;
        deep = near != null;
        if (deep) {
            for (int i = 0; i < Math.min(maxSegments, n - 1); i++) {
                for (int v = 0; v < 4; v++) {
                    nears[i * 8 + v * 2] = near[i * 2];
                    nears[i * 8 + v * 2 + 1] = near[i * 2 + 2];
                }
            }
        }
        count = Math.min(maxSegments, n - 1);
        for (int i = 0; i < count; i++) segment(i, points, i * 2);
        upload();
    }

    /** points x, y pairs, every two points a line of their own. */
    void pairs(float[] points, int lines) {
        strip = false;
        deep = false;
        count = Math.min(maxSegments, lines);
        for (int i = 0; i < count; i++) segment(i, points, i * 4);
        upload();
    }

    private void segment(int i, float[] points, int from) {
        for (int v = 0; v < 4; v++) System.arraycopy(points, from, segments, i * 16 + v * 4, 4);
    }

    private void upload() {
        segmentBuffer.position(0);
        segmentBuffer.put(segments, 0, count * 16).position(0);
        if (!deep) return;
        nearBuffer.position(0);
        nearBuffer.put(nears, 0, count * 8).position(0);
    }

    /** Selects the program; draw() may follow any number of times, then end(). */
    void begin(int width, int height) {
        GLES20.glUseProgram(program);
        GLES20.glUniform2f(uRes, width, height);
        GLES20.glEnableVertexAttribArray(posSeg);
        GLES20.glVertexAttribPointer(posSeg, 4, GLES20.GL_FLOAT, false, 0, segmentBuffer);
        if (deep) {
            GLES20.glEnableVertexAttribArray(posNear);
            GLES20.glVertexAttribPointer(posNear, 2, GLES20.GL_FLOAT, false, 0, nearBuffer);
        } else {
            GLES20.glDisableVertexAttribArray(posNear);
            GLES20.glVertexAttrib2f(posNear, 1f, 1f);
        }
        GLES20.glEnableVertexAttribArray(posCorner);
        GLES20.glVertexAttribPointer(posCorner, 2, GLES20.GL_FLOAT, false, 0, strip ? joined : corners);
    }

    /** cos and sin carry the scale as well as the turn. */
    void draw(float cx, float cy, float cos, float sin, float width, float[] rgba) {
        GLES20.glUniform2f(uCenter, cx, cy);
        GLES20.glUniform2f(uRot, cos, sin);
        GLES20.glUniform1f(uHalf, width / 2f);
        GLES20.glUniform4fv(uColor, 1, rgba, 0);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count * 6, GLES20.GL_UNSIGNED_SHORT, indices);
    }

    void end() {
        GLES20.glDisableVertexAttribArray(posSeg);
        GLES20.glDisableVertexAttribArray(posNear);
        GLES20.glDisableVertexAttribArray(posCorner);
    }

    /**
     * Puts steps pieces between every two of the n points, on a curve through all of them. round 1 bends it
     * smoothly (Catmull-Rom), 0 keeps the straight lines, for shapes made of spikes. Returns the points written.
     */
    static int subdivide(float[] in, int n, float round, int steps, float[] out) {
        int o = 0;
        for (int i = 0; i < n - 1; i++) {
            int before = Math.max(0, i - 1) * 2;
            int after = Math.min(n - 1, i + 2) * 2;
            int a = i * 2;
            for (int s = 0; s < steps; s++) {
                float t = s / (float) steps;
                for (int k = 0; k < 2; k++) {
                    float p0 = in[a + k];
                    float p1 = in[a + 2 + k];
                    float straight = p0 + (p1 - p0) * t;
                    float curved = p0 + 0.5f * t * (p1 - in[before + k]
                            + t * (2 * in[before + k] - 5 * p0 + 4 * p1 - in[after + k]
                            + t * (3 * (p0 - p1) + in[after + k] - in[before + k])));
                    out[o++] = straight + (curved - straight) * round;
                }
            }
        }
        out[o++] = in[n * 2 - 2];
        out[o++] = in[n * 2 - 1];
        return o / 2;
    }

    /**
     * Leaves out the points a straight line would miss by next to nothing, so that thick lines are not hundreds of tiny
     * pieces on top of each other. near, if there is one, goes along. In place; returns how many are left.
     */
    static int simplify(float[] points, float[] near, int n, float tolerance) {
        if (n < 3) return n;
        float most = tolerance * tolerance;
        int kept = 1;
        int from = 0;
        float fromX = points[0];
        float fromY = points[1];
        float fromNear = near == null ? 0f : near[0];
        while (from < n - 1) {
            int to = from + 1;
            while (to + 1 < n && to + 1 - from <= LONGEST && straight(points, near, fromX, fromY, fromNear, from, to + 1, most)) to++;
            from = to;
            fromX = points[to * 2];
            fromY = points[to * 2 + 1];
            points[kept * 2] = fromX;
            points[kept * 2 + 1] = fromY;
            if (near != null) {
                fromNear = near[to * 2];
                near[kept * 2] = fromNear;
            }
            kept++;
        }
        return kept;
    }

    private static final int LONGEST = 16;

    private static boolean straight(float[] points, float[] near, float x, float y, float n0, int from, int to, float most) {
        float dx = points[to * 2] - x;
        float dy = points[to * 2 + 1] - y;
        float l = dx * dx + dy * dy;
        if (l < 1e-6f) return false;
        float dn = near == null ? 0f : near[to * 2] - n0;
        float last = 0f;
        for (int k = from + 1; k < to; k++) {
            float px = points[k * 2] - x;
            float py = points[k * 2 + 1] - y;
            float t = (px * dx + py * dy) / l;
            // Never back on itself.
            if (t < last || t > 1f) return false;
            last = t;
            float ex = px - dx * t;
            float ey = py - dy * t;
            if (ex * ex + ey * ey > most) return false;
            if (near != null && Math.abs(near[k * 2] - (n0 + dn * t)) > 0.03f * near[k * 2]) return false;
        }
        return true;
    }
}

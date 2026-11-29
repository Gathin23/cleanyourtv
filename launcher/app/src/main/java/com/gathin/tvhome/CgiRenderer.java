package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Random;

/**
 * A shaded solid drawn into the ambience trails in the curves' own colour, glowing additively so the lines run
 * through it and the feedback sweeps it along with them. Every look is the same grid of points (superellipsoids,
 * supertoroids, knot tubes), so one morphs into the next point by point. Runs on the GL thread.
 */
final class CgiRenderer {
    private static final int U = 40;
    private static final int V = 24;
    private static final int VERTS = (U + 1) * (V + 1);

    /** One look: a surface family and its exponents. */
    static final class Look {
        int kind;
        float e1;
        float e2;
        int knotP;
        int knotQ;
        /** Built on first use: the shape does not change over time, only the mix between two of them. */
        float[] mesh;
        float[] normals;

        static Look random(Random r) {
            Look l = new Look();
            float[][] shapes = {{0, 1, 1}, {0, 0.25f, 0.25f}, {0, 2.5f, 2.5f}, {0, 1, 0.3f}, {0, 0.2f, 1},
                    {1, 1, 1}, {1, 0.3f, 0.3f}, {2, 2, 3}, {2, 3, 5}};
            float[] s = shapes[r.nextInt(shapes.length)];
            l.kind = (int) s[0];
            l.e1 = l.kind == 2 ? 1 : s[1];
            l.e2 = l.kind == 2 ? 1 : s[2];
            l.knotP = l.kind == 2 ? (int) s[1] : 2;
            l.knotQ = l.kind == 2 ? (int) s[2] : 3;
            return l;
        }
    }

    private static final String VS =
            "attribute vec3 aPos; attribute vec3 aNormal;"
            + "uniform mat3 uRot; uniform vec2 uCenter; uniform float uSize; uniform float uAspect;"
            + "varying vec3 vN;"
            + "void main() {"
            + "  vec3 p = uRot * aPos; vN = uRot * aNormal;"
            + "  float persp = 3.0 / (3.0 - p.z);"
            + "  gl_Position = vec4(uCenter + vec2(p.x / uAspect, p.y) * uSize * persp, -p.z * 0.3, 1.0);"
            + "}";
    private static final String FS =
            "precision mediump float; varying vec3 vN;"
            + "uniform vec3 uTint; uniform float uAlpha;"
            + "void main() {"
            + "  vec3 n = normalize(vN); vec3 v = vec3(0.0, 0.0, 1.0);"
            + "  if (dot(n, v) < 0.0) n = -n;"
            + "  float diffuse = max(dot(n, normalize(vec3(-0.45, 0.6, 0.65))), 0.0);"
            + "  float rim = pow(1.0 - max(dot(n, v), 0.0), 2.0);"
            + "  gl_FragColor = vec4(uTint * (0.08 + 0.3 * diffuse + rim), uAlpha);"
            + "}";

    private final float[] position = new float[VERTS * 3];
    private final float[] normal = new float[VERTS * 3];
    private final float[] rotation = new float[9];
    private final FloatBuffer positionBuffer = floats(VERTS * 3);
    private final FloatBuffer normalBuffer = floats(VERTS * 3);
    private final ShortBuffer indices;
    private final int indexCount;

    private int program;
    private int aPos;
    private int aNormal;
    private int uRot;
    private int uCenter;
    private int uSize;
    private int uAspect;
    private int uTint;
    private int uAlpha;
    private float turnX;
    private float turnY;

    CgiRenderer() {
        short[] idx = new short[U * V * 6];
        int k = 0;
        for (int j = 0; j < V; j++) {
            for (int i = 0; i < U; i++) {
                short a = (short) (j * (U + 1) + i);
                short b = (short) (a + 1);
                short c = (short) (a + U + 1);
                short d = (short) (c + 1);
                idx[k++] = a;
                idx[k++] = c;
                idx[k++] = b;
                idx[k++] = b;
                idx[k++] = c;
                idx[k++] = d;
            }
        }
        indexCount = k;
        indices = ByteBuffer.allocateDirect(idx.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        indices.put(idx).position(0);
    }

    /** On the GL thread, with the context current. */
    void init() {
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        uRot = GLES20.glGetUniformLocation(program, "uRot");
        uCenter = GLES20.glGetUniformLocation(program, "uCenter");
        uSize = GLES20.glGetUniformLocation(program, "uSize");
        uAspect = GLES20.glGetUniformLocation(program, "uAspect");
        uTint = GLES20.glGetUniformLocation(program, "uTint");
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha");
    }

    void release() {
        GLES20.glDeleteProgram(program);
    }

    /**
     * Draws the morph from {@code a} to {@code b} at {@code t} into the bound trail buffer, tinted {@code tint}
     * (r, g, b). {@code presence} (0 to 1) grows it from nothing and fades it; center is in clip space.
     */
    void draw(Look a, Look b, float t, float presence, float centerX, float centerY, float aspect, float[] tint,
              float bass, float energy, float motion) {
        prepare(a);
        prepare(b);
        float swell = 1f + bass * 0.12f * energy;
        for (int v = 0; v < VERTS * 3; v++) {
            position[v] = (a.mesh[v] + (b.mesh[v] - a.mesh[v]) * t) * swell;
            normal[v] = a.normals[v] + (b.normals[v] - a.normals[v]) * t;
        }

        turnX += 0.006f * (0.3f + motion);
        turnY += 0.009f * (0.3f + motion);
        rotate(turnX, turnY);
        float grow = presence * presence * (3f - 2f * presence);

        GLES20.glUseProgram(program);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
        GLES20.glUniformMatrix3fv(uRot, 1, false, rotation, 0);
        GLES20.glUniform2f(uCenter, centerX, centerY);
        GLES20.glUniform1f(uSize, 0.5f * grow);
        GLES20.glUniform1f(uAspect, aspect);
        GLES20.glUniform3f(uTint, tint[0], tint[1], tint[2]);
        // The trails keep about 96% of a frame, so a solid that barely moves adds up to some 25 frames' worth.
        GLES20.glUniform1f(uAlpha, 0.035f * grow);
        positionBuffer.put(position).position(0);
        normalBuffer.put(normal).position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, positionBuffer);
        GLES20.glEnableVertexAttribArray(aNormal);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 0, normalBuffer);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indices);
        GLES20.glDisableVertexAttribArray(aNormal);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private static void prepare(Look l) {
        if (l.mesh != null) return;
        l.mesh = new float[VERTS * 3];
        l.normals = new float[VERTS * 3];
        surface(l, l.mesh);
        normals(l.mesh, l.normals);
    }

    private static void surface(Look l, float[] out) {
        for (int j = 0; j <= V; j++) {
            for (int i = 0; i <= U; i++) {
                double u = 2 * Math.PI * i / U;
                int k = (j * (U + 1) + i) * 3;
                if (l.kind == 0) {
                    double v = Math.PI * j / V - Math.PI / 2;
                    out[k] = spow(Math.cos(v), l.e1) * spow(Math.cos(u), l.e2);
                    out[k + 1] = spow(Math.sin(v), l.e1);
                    out[k + 2] = spow(Math.cos(v), l.e1) * spow(Math.sin(u), l.e2);
                } else if (l.kind == 1) {
                    double v = 2 * Math.PI * j / V;
                    float ring = 0.68f + 0.32f * spow(Math.cos(v), l.e1);
                    out[k] = ring * spow(Math.cos(u), l.e2);
                    out[k + 1] = 0.32f * spow(Math.sin(v), l.e1);
                    out[k + 2] = ring * spow(Math.sin(u), l.e2);
                } else {
                    double v = 2 * Math.PI * j / V;
                    knotTube(l.knotP, l.knotQ, u, v, out, k);
                }
            }
        }
    }

    /** A tube of radius 0.17 around a (p, q) torus knot, its frame taken from the tangent and the y axis. */
    private static void knotTube(int p, int q, double u, double v, float[] out, int k) {
        double[] c = knot(p, q, u);
        double[] c2 = knot(p, q, u + 0.01);
        double tx = c2[0] - c[0];
        double ty = c2[1] - c[1];
        double tz = c2[2] - c[2];
        double nx = tz;
        double nz = -tx;
        double nl = Math.sqrt(nx * nx + nz * nz) + 1e-9;
        nx /= nl;
        nz /= nl;
        double bx = ty * nz;
        double by = tz * nx - tx * nz;
        double bz = -ty * nx;
        double bl = Math.sqrt(bx * bx + by * by + bz * bz) + 1e-9;
        double r = 0.17;
        out[k] = (float) (c[0] + r * (Math.cos(v) * nx + Math.sin(v) * bx / bl));
        out[k + 1] = (float) (c[1] + r * Math.sin(v) * by / bl);
        out[k + 2] = (float) (c[2] + r * (Math.cos(v) * nz + Math.sin(v) * bz / bl));
    }

    private static double[] knot(int p, int q, double u) {
        double r = 0.6 + 0.25 * Math.cos(q * u);
        return new double[] {r * Math.cos(p * u), 0.3 * Math.sin(q * u), r * Math.sin(p * u)};
    }

    private static void normals(float[] position, float[] normal) {
        for (int j = 0; j <= V; j++) {
            for (int i = 0; i <= U; i++) {
                int k = (j * (U + 1) + i) * 3;
                int ip = (j * (U + 1) + (i == U ? 1 : i + 1)) * 3;
                int im = (j * (U + 1) + (i == 0 ? U - 1 : i - 1)) * 3;
                int jp = (Math.min(V, j + 1) * (U + 1) + i) * 3;
                int jm = (Math.max(0, j - 1) * (U + 1) + i) * 3;
                float ux = position[ip] - position[im];
                float uy = position[ip + 1] - position[im + 1];
                float uz = position[ip + 2] - position[im + 2];
                float vx = position[jp] - position[jm];
                float vy = position[jp + 1] - position[jm + 1];
                float vz = position[jp + 2] - position[jm + 2];
                float nx = uy * vz - uz * vy;
                float ny = uz * vx - ux * vz;
                float nz = ux * vy - uy * vx;
                float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (length < 1e-6f) {
                    nx = position[k];
                    ny = position[k + 1];
                    nz = position[k + 2];
                    length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
                }
                normal[k] = nx / length;
                normal[k + 1] = ny / length;
                normal[k + 2] = nz / length;
            }
        }
    }

    /** A rotation by the two angles, column-major for glUniformMatrix3fv. */
    private void rotate(float x, float y) {
        float cx = (float) Math.cos(x);
        float sx = (float) Math.sin(x);
        float cy = (float) Math.cos(y);
        float sy = (float) Math.sin(y);
        rotation[0] = cy;
        rotation[1] = sx * sy;
        rotation[2] = -cx * sy;
        rotation[3] = 0;
        rotation[4] = cx;
        rotation[5] = sx;
        rotation[6] = sy;
        rotation[7] = -sx * cy;
        rotation[8] = cx * cy;
    }

    /** sign(x) * |x|^e, the superquadric power that bends a sphere into a cube (e < 1) or a star (e > 1). */
    private static float spow(double x, float e) {
        return (float) (Math.signum(x) * Math.pow(Math.abs(x), e));
    }

    private static FloatBuffer floats(int count) {
        return ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
}

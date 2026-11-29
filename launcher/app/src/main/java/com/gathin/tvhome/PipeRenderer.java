package com.gathin.tvhome;

import android.opengl.GLES20;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Random;

/**
 * visualizer_pipes: a {@link PipeField} as tubes with the look of {@link CgiRenderer}'s solids: see-through, bright at
 * the rim, glowing additively into the trails in the curves' own colour. They swell with the bass, and beats send a
 * glow back along them. Runs on the GL thread.
 */
final class PipeRenderer {
    private static final int SIDES = 14;
    private static final int RINGS = PipeField.SAMPLES + 1;
    private static final int VERTS = RINGS * (SIDES + 1);
    /** Position, normal, light. */
    private static final int STRIDE = 7;
    private static final int PULSES = 4;
    private static final float EYE = 13f;
    private static final float RADIUS = 0.42f;

    private static final String VS =
            "attribute vec3 aPos; attribute vec3 aNormal; attribute float aLight;"
            + "uniform mat4 uView; uniform mat4 uProj; varying vec3 vN; varying vec3 vP; varying float vLight;"
            + "void main() {"
            + "  vec4 p = uView * vec4(aPos, 1.0); vP = p.xyz; vN = mat3(uView) * aNormal; vLight = aLight;"
            + "  gl_Position = uProj * p;"
            + "}";
    private static final String FS =
            "precision mediump float; varying vec3 vN; varying vec3 vP; varying float vLight;"
            + "uniform vec3 uTint; uniform float uAlpha;"
            + "void main() {"
            + "  vec3 n = normalize(vN); vec3 v = normalize(-vP);"
            + "  if (dot(n, v) < 0.0) n = -n;"
            + "  float diffuse = max(dot(n, normalize(vec3(-0.45, 0.6, 0.65))), 0.0);"
            + "  float rim = pow(1.0 - max(dot(n, v), 0.0), 2.0);"
            // Fades before it reaches the eye, and into the distance.
            + "  float fog = smoothstep(1.5, 5.0, -vP.z) * (1.0 - 0.8 * smoothstep(11.0, 23.0, -vP.z));"
            + "  gl_FragColor = vec4(uTint * (0.08 + 0.3 * diffuse + rim), uAlpha * vLight * fog);"
            + "}";

    private final PipeField field;
    private final float[] vertices = new float[VERTS * STRIDE];
    private final FloatBuffer vertexBuffer =
            ByteBuffer.allocateDirect(VERTS * STRIDE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final ShortBuffer indices = ByteBuffer.allocateDirect((RINGS - 1) * SIDES * 12)
            .order(ByteOrder.nativeOrder()).asShortBuffer();
    private final float[] cos = new float[SIDES + 1];
    private final float[] sin = new float[SIDES + 1];
    private final float[] view = new float[16];
    private final float[] proj = new float[16];
    private final float[] pulseAt = new float[PULSES];
    private final float[] pulse = new float[PULSES];
    private int nextPulse;
    private float angle;
    private int program;
    private int aPos;
    private int aNormal;
    private int aLight;
    private int uView;
    private int uProj;
    private int uTint;
    private int uAlpha;

    PipeRenderer(Random random) {
        field = new PipeField(random);
        for (int s = 0; s <= SIDES; s++) {
            cos[s] = (float) Math.cos(2 * Math.PI * s / SIDES);
            sin[s] = (float) Math.sin(2 * Math.PI * s / SIDES);
        }
        int row = SIDES + 1;
        for (int r = 0; r < RINGS - 1; r++) {
            for (int s = 0; s < SIDES; s++) {
                int a = r * row + s;
                indices.put((short) a).put((short) (a + row)).put((short) (a + 1));
                indices.put((short) (a + 1)).put((short) (a + row)).put((short) (a + row + 1));
            }
        }
        indices.position(0);
    }

    void init() {
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        aLight = GLES20.glGetAttribLocation(program, "aLight");
        uView = GLES20.glGetUniformLocation(program, "uView");
        uProj = GLES20.glGetUniformLocation(program, "uProj");
        uTint = GLES20.glGetUniformLocation(program, "uTint");
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha");
    }

    void release() {
        GLES20.glDeleteProgram(program);
    }

    void update(float dt, float[] bands, float energy, boolean beat, float strength) {
        field.update(dt, bands, energy);
        angle += dt * (0.03f + 0.12f * energy);
        if (beat) {
            pulseAt[nextPulse] = 0f;
            pulse[nextPulse] = 0.4f + 0.6f * strength;
            nextPulse = (nextPulse + 1) % PULSES;
        }
        for (int i = 0; i < PULSES; i++) {
            pulseAt[i] += dt * 13f;
            pulse[i] *= (float) Math.exp(-dt / 0.9f);
        }
    }

    /** Into the bound trail buffer. tints is r, g, b for the odd and the even pipes; presence 0 to 1 grows them in. */
    void draw(int w, int h, float presence, float bass, float[] tints) {
        Matrix.perspectiveM(proj, 0, 46f, w / (float) h, 0.5f, 60f);
        Matrix.setLookAtM(view, 0, EYE * (float) Math.sin(angle), 2f * (float) Math.sin(angle * 0.7f),
                EYE * (float) Math.cos(angle), 0, 0, 0, 0, 1, 0);
        GLES20.glUseProgram(program);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
        GLES20.glUniformMatrix4fv(uView, 1, false, view, 0);
        GLES20.glUniformMatrix4fv(uProj, 1, false, proj, 0);
        float grow = presence * presence * (3f - 2f * presence);
        // As for the solids, the trails add up many frames; moving on, a pipe needs a little more of each.
        GLES20.glUniform1f(uAlpha, 0.06f * grow);
        for (int i = 0; i < PipeField.PIPES; i++) {
            PipeField.Pipe p = field.pipes[i];
            if (p.count < 2 || p.visible <= 0f) continue;
            int rings = build(p, RADIUS * (1f + 0.35f * bass) * (0.4f + 0.6f * grow) * p.visible);
            int tint = i % 2 * 3;
            GLES20.glUniform3f(uTint, tints[tint], tints[tint + 1], tints[tint + 2]);
            attribute(aPos, 3, 0);
            attribute(aNormal, 3, 3);
            attribute(aLight, 1, 6);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, (rings - 1) * SIDES * 6, GLES20.GL_UNSIGNED_SHORT, indices);
        }
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aNormal);
        GLES20.glDisableVertexAttribArray(aLight);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private int build(PipeField.Pipe p, float radius) {
        int rings = p.count + 1;
        float length = p.lead() + (p.count - 1) * PipeField.SPACING;
        int o = 0;
        for (int r = 0; r < rings; r++) {
            float[] from = r == 0 ? p.tip : p.samples;
            int f = r == 0 ? 0 : p.offset(r - 1);
            float back = r == 0 ? 0f : p.lead() + (r - 1) * PipeField.SPACING;
            // Round at the tip, long and thin at the tail.
            float nose = Math.min(1f, back / radius);
            float shape = (float) Math.sqrt(nose * (2f - nose)) * Math.min(1f, (length - back) / 5f);
            float glow = 0f;
            for (int k = 0; k < PULSES; k++) {
                float d = (back - pulseAt[k]) * 0.9f;
                glow += pulse[k] * (float) Math.exp(-d * d);
            }
            glow = Math.min(1.2f, glow);
            float thick = radius * shape * (1f + 0.3f * glow);
            float light = 1f + 2f * glow;
            float sx = from[f + 6];
            float sy = from[f + 7];
            float sz = from[f + 8];
            float ux = from[f + 4] * sz - from[f + 5] * sy;
            float uy = from[f + 5] * sx - from[f + 3] * sz;
            float uz = from[f + 3] * sy - from[f + 4] * sx;
            for (int s = 0; s <= SIDES; s++) {
                float nx = sx * cos[s] + ux * sin[s];
                float ny = sy * cos[s] + uy * sin[s];
                float nz = sz * cos[s] + uz * sin[s];
                vertices[o++] = from[f] + nx * thick;
                vertices[o++] = from[f + 1] + ny * thick;
                vertices[o++] = from[f + 2] + nz * thick;
                vertices[o++] = nx;
                vertices[o++] = ny;
                vertices[o++] = nz;
                vertices[o++] = light;
            }
        }
        vertexBuffer.clear();
        vertexBuffer.put(vertices, 0, o);
        return rings;
    }

    private void attribute(int location, int size, int offset) {
        vertexBuffer.position(offset);
        GLES20.glEnableVertexAttribArray(location);
        GLES20.glVertexAttribPointer(location, size, GLES20.GL_FLOAT, false, STRIDE * 4, vertexBuffer);
    }
}

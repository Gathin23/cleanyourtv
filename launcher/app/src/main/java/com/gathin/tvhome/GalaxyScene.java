package com.gathin.tvhome;

import android.opengl.GLES20;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * visualizer_galaxy: thousands of points that form a spiral galaxy, a globe, a knot, a sea or a double helix, each point
 * on its own way from one to the next. Kicks throw them apart and they are drawn back together. Worked out on the GPU.
 */
final class GalaxyScene extends Scene {
    private static final int POINTS = 6000;
    private static final int FORMS = 5;
    private static final int SPECTRUM = 16;
    private static final float MORPH_S = 5f;

    private static final String VS =
            "attribute vec4 aSeed; uniform mat4 uView; uniform mat4 uProj; uniform float uForm; uniform float uNext; uniform float uMix;"
            + "uniform float uTime; uniform float uBurst; uniform float uSize; uniform float uBass;"
            + "uniform float uSpec[" + SPECTRUM + "]; uniform vec3 uColor; uniform vec3 uColor2; varying vec4 vColor;"
            + "vec3 form(float f, vec4 s, float v) {"
            + "  if (f < 0.5) {"
            + "    float r = 0.12 + 1.75 * pow(s.x, 0.65); float arm = floor(s.y * 3.0) * 2.0944;"
            + "    float a = arm + r * 2.3 - uTime * 0.5 / (0.4 + r) + (s.z - 0.5) * (0.25 + 0.5 * s.w * s.w) / (0.35 + r);"
            + "    return vec3(cos(a) * r, (s.w - 0.5) * (0.35 * exp(-r) + 0.06) * (1.0 + 4.0 * v) , sin(a) * r);"
            + "  }"
            + "  if (f < 1.5) {"
            + "    float y = 1.0 - 2.0 * s.x; float a = s.y * 6.2831853 + uTime * 0.2; float r = sqrt(1.0 - y * y);"
            + "    return vec3(cos(a) * r, y, sin(a) * r) * (1.0 + 0.55 * v + 0.05 * s.z);"
            + "  }"
            + "  if (f < 2.5) {"
            + "    float a = s.x * 6.2831853 + uTime * 0.06; float k = 0.95 + 0.38 * cos(3.0 * a);"
            + "    vec3 c = vec3(cos(2.0 * a) * k, 0.42 * sin(3.0 * a), sin(2.0 * a) * k);"
            + "    float u = s.y * 6.2831853; float w = s.z * 6.2831853;"
            + "    return c + vec3(cos(u) * sin(w), cos(w), sin(u) * sin(w)) * (0.06 + 0.2 * s.w * s.w + 0.16 * v);"
            + "  }"
            + "  if (f < 3.5) {"
            + "    vec2 g = (s.xy - 0.5) * 4.2; float d = length(g);"
            + "    float y = 0.14 * sin(g.x * 2.3 + uTime * 1.3) + 0.12 * sin(g.y * 2.9 - uTime) + (0.65 * v) * exp(-d * d * 0.35) * sin(d * 5.0 - uTime * 3.0);"
            + "    return vec3(g.x, y - 0.1, g.y);"
            + "  }"
            + "  float y = (s.x - 0.5) * 3.6; float side = floor(s.y * 2.0); float a = y * 2.4 + side * 3.14159265 + uTime * 0.7;"
            + "  float rung = step(0.78, s.z); float r = 0.62 * mix(1.0, s.w * 2.0 - 1.0, rung) + 0.18 * v;"
            + "  float yy = mix(y, (floor(y * 5.0) + 0.5) / 5.0, rung); float aa = mix(a, yy * 2.4 + uTime * 0.7, rung);"
            + "  return vec3(yy, cos(aa) * r + (s.w - 0.5) * 0.06, sin(aa) * r);"
            + "}"
            + "void main() {"
            + "  int k = int(min(aSeed.y, 0.999) * " + SPECTRUM + ".0); float v = uSpec[k];"
            + "  vec3 p = form(uForm, aSeed, v);"
            + "  if (uMix > 0.0) {"
            + "    float m = clamp(uMix * 1.8 - 0.8 * fract(aSeed.w * 7.3 + aSeed.x * 3.1), 0.0, 1.0); m = m * m * (3.0 - 2.0 * m);"
            + "    vec3 q = form(uNext, aSeed, v); vec3 side = (aSeed.zwx - 0.5) * sin(m * 3.14159265) * 0.9;"
            + "    p = mix(p, q, m) + side;"
            + "  }"
            + "  vec3 away = normalize(p + (aSeed.wzy - 0.5) * 0.6 + 0.0001);"
            + "  p += away * uBurst * (0.12 + 0.75 * aSeed.z * aSeed.z);"
            + "  vec4 e = uView * vec4(p, 1.0); gl_Position = uProj * e;"
            + "  float near = 1.0 / max(0.4, -e.z);"
            + "  gl_PointSize = clamp(uSize * near * (0.5 + 1.3 * aSeed.w * aSeed.w) * (1.0 + 0.8 * v + 0.35 * uBass), 1.5, 60.0);"
            + "  float far = clamp(1.6 - 0.28 * (-e.z), 0.15, 1.2);"
            + "  float t = clamp(length(p.xz) * 0.5 + (aSeed.x - 0.5) * 0.5, 0.0, 1.0);"
            + "  vColor = vec4(mix(uColor, uColor2, t) * far * (0.35 + 0.85 * v + 0.25 * uBass) + 0.10 * far * aSeed.w, 1.0);"
            + "}";
    private static final String FS =
            "precision mediump float; varying vec4 vColor;"
            + "void main() {"
            + "  float d = length(gl_PointCoord - 0.5) * 2.0; float q = max(0.0, 1.0 - d);"
            + "  gl_FragColor = vec4(vColor.rgb * (q * q + 0.6 * smoothstep(0.55, 0.25, d)), 1.0);"
            + "}";

    private final Random random;
    private final FloatBuffer seeds = ByteBuffer.allocateDirect(POINTS * 16).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final float[] spectrum = new float[SPECTRUM];
    private final float[] view = new float[16];
    private final float[] proj = new float[16];
    private final int[] uniforms = new int[13];
    private static final String[] NAMES = {"uView", "uProj", "uForm", "uNext", "uMix", "uTime", "uBurst", "uSize", "uBass", "uSpec",
            "uColor", "uColor2", "uNone"};
    private int program;
    private int aSeed;
    private int form;
    private int next;
    private float morph;
    private float formFor = 16f;
    private float time;
    private float burst;
    private float burstSpeed;
    private final Camera camera;
    private final float[] lean = new float[16];
    private final float[] leaning = new float[16];

    GalaxyScene(Random random) {
        this.random = random;
        camera = new Camera(random, false);
        for (int i = 0; i < POINTS * 4; i++) seeds.put(random.nextFloat());
        seeds.position(0);
    }

    @Override void init(int width, int height) {
        program = AmbienceRenderer.program(VS, FS);
        aSeed = GLES20.glGetAttribLocation(program, "aSeed");
        for (int i = 0; i < NAMES.length; i++) uniforms[i] = GLES20.glGetUniformLocation(program, NAMES[i]);
    }

    @Override void release() {
        GLES20.glDeleteProgram(program);
    }

    @Override void restart() {
        form = next = random.nextInt(FORMS);
        morph = 0;
        formFor = lasting(random, 15f);
    }

    @Override float wipe() {
        return 0.42f;
    }

    @Override void update(Music m, float dt) {
        if (next != form) {
            morph += dt / MORPH_S * (m.hurry ? HURRY_MORPH : 1f);
            if (morph >= 1f) {
                form = next;
                morph = 0;
            }
        } else {
            formFor -= m.hurry ? dt * HURRY : dt;
            if (formFor <= 0 && (m.beat || formFor < -4f)) {
                next = (form + 1 + (m.hurry ? 0 : random.nextInt(FORMS - 1))) % FORMS;
                formFor = lasting(random, 16f);
            }
        }
        time += dt * (0.5f + 1.5f * m.energy);
        camera.update(m, dt);
        // Thrown out by a kick, drawn back like on a spring that hardly overshoots.
        if (m.beat) burstSpeed += 1.5f + 4.5f * m.strength;
        for (int step = 0; step < 4; step++) {
            float d = dt / 4;
            burstSpeed += (-85f * burst - 15f * burstSpeed) * d;
            burst += burstSpeed * d;
        }
        burst = Math.max(-0.15f, Math.min(1.2f, burst));
        for (int k = 0; k < SPECTRUM; k++) {
            float v = m.at((k + 0.5f) / SPECTRUM * 0.92f);
            spectrum[k] += (v - spectrum[k]) * rate(dt, v > spectrum[k] ? 0.04f : 0.25f);
        }
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        Matrix.perspectiveM(proj, 0, 50f, w / (float) h, 0.1f, 30f);
        // Usually a little from above.
        float up = Math.max(-1.2f, Math.min(1.35f, 0.42f + 0.8f * camera.pitch));
        float far = 3.5f * camera.distance;
        float sin = (float) Math.sin(camera.yaw);
        float cos = (float) Math.cos(camera.yaw);
        float flat = far * (float) Math.cos(up);
        // To the side of it, the look goes along.
        float ax = camera.side * cos;
        float az = -camera.side * sin;
        Matrix.setLookAtM(view, 0, flat * sin + ax, far * (float) Math.sin(up), flat * cos + az, ax * 0.6f, 0, az * 0.6f, 0, 1, 0);
        Matrix.setRotateM(lean, 0, (float) Math.toDegrees(camera.roll), 0, 0, 1);
        Matrix.multiplyMM(leaning, 0, lean, 0, view, 0);
        System.arraycopy(leaning, 0, view, 0, 16);
        GLES20.glUseProgram(program);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
        GLES20.glUniformMatrix4fv(uniforms[0], 1, false, view, 0);
        GLES20.glUniformMatrix4fv(uniforms[1], 1, false, proj, 0);
        GLES20.glUniform1f(uniforms[2], form);
        GLES20.glUniform1f(uniforms[3], next);
        GLES20.glUniform1f(uniforms[4], next == form ? 0f : Math.max(0.0001f, morph));
        GLES20.glUniform1f(uniforms[5], time);
        GLES20.glUniform1f(uniforms[6], burst);
        GLES20.glUniform1f(uniforms[7], h * 0.021f);
        GLES20.glUniform1f(uniforms[8], m.bass);
        GLES20.glUniform1fv(uniforms[9], SPECTRUM, spectrum, 0);
        GLES20.glUniform3fv(uniforms[10], 1, m.color, 0);
        GLES20.glUniform3fv(uniforms[11], 1, m.color2, 0);
        GLES20.glEnableVertexAttribArray(aSeed);
        GLES20.glVertexAttribPointer(aSeed, 4, GLES20.GL_FLOAT, false, 0, seeds);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, lite ? POINTS / 2 : POINTS);
        GLES20.glDisableVertexAttribArray(aSeed);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }
}

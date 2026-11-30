package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * visualizer_fractals: a {@link FractalField} drawn per pixel into a buffer of its own, smaller than the screen as it is
 * heavy, in two halves over two frames while the last whole picture shows. Every picture is shifted by part of a pixel
 * and mixed into an earlier one, which smooths the finest filigree.
 * The bands of the fractal glow with the spectrum. On the GL thread.
 */
final class FractalRenderer extends Scene {
    private static final int STEPS = 44;

    private static final String VS = "attribute vec2 aPos; varying highp vec2 vPos;"
            + "void main() { vPos = aPos; gl_Position = vec4(aPos, 0.0, 1.0); }";
    private static final String FS =
            "precision highp float; varying highp vec2 vPos; uniform float uAspect; uniform vec2 uJitter; uniform vec2 uTurn;"
            + "uniform float uScale; uniform vec2 uCenter; uniform vec2 uC; uniform float uCubic;"
            + "uniform float uMandel; uniform float uKal; uniform float uSectors; uniform float uHue; uniform float uSpread;"
            + "uniform float uFlow; uniform float uGlow; uniform float uFresh; uniform float uSteps;"
            + "uniform float uSpec[" + (FractalField.SPECTRUM + 1) + "];"
            + "void main() {"
            + "  vec2 p = vPos + uJitter; p.x *= uAspect;"
            + "  p = vec2(p.x * uTurn.x - p.y * uTurn.y, p.x * uTurn.y + p.y * uTurn.x);"
            + "  if (uKal > 0.0) {"
            + "    float s = 3.14159265 / uSectors; float a = abs(mod(atan(p.y, p.x) + s, 2.0 * s) - s);"
            + "    p = mix(p, length(p) * vec2(cos(a), sin(a)), uKal);"
            + "  }"
            + "  p = p * uScale + uCenter;"
            + "  vec2 c = mix(uC, p, uMandel); vec2 z = p * (1.0 - uMandel);"
            + "  float n = 0.0; float trap = 10.0; float r = dot(z, z); vec2 old = z; float look = 6.0;"
            + "  for (int i = 0; i < " + STEPS + "; i++) {"
            + "    if (float(i) >= uSteps) break;"
            + "    vec2 s = vec2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y);"
            + "    if (uCubic > 0.0) s = mix(s, vec2(s.x * z.x - s.y * z.y, s.x * z.y + s.y * z.x), uCubic);"
            + "    z = s + c; r = dot(z, z);"
            + "    if (r > 64.0) break;"
            + "    trap = min(trap, min(abs(z.x), abs(z.y)) + 0.25 * abs(r - 0.6)); n += 1.0;"
            // Back where it was a few steps ago: it has settled, and never leaves.
            + "    vec2 e = z - old; if (dot(e, e) < 0.00002) break;"
            + "    if (n >= look) { old = z; look = n * 1.6 + 2.0; }"
            + "  }"
            + "  bool out0 = r > 64.0;"
            + "  float m = out0 ? n + 1.0 - log2(max(1.0, 0.5 * log2(r) / 3.0)) / (1.0 + 0.585 * uCubic) : uSteps;"
            + "  m = max(m, 0.0);"
            + "  float at = mod(m * 0.9 + uFlow, " + FractalField.SPECTRUM + ".0); int k = int(at);"
            + "  float beat = mix(uSpec[k], uSpec[k + 1], fract(at));"
            + "  float web = exp(-trap * 9.0);"
            + "  float tone = (out0 ? 0.06 * m : 1.5 * sqrt(trap)) + 0.35 * web + uFlow * 0.05;"
            // Three cosines a little apart: a few neighbouring colours at a time rather than the whole rainbow.
            + "  vec3 col = 0.5 + 0.5 * cos(6.2831853 * (tone * 0.55 + uHue + uSpread * vec3(0.0, 1.0, 2.0)));"
            + "  col *= col;"
            // Dark far outside, so the shape stands in the dark.
            + "  float shade = out0 ? smoothstep(1.5, 11.0, m) : 0.2 + 0.5 * web;"
            + "  shade *= (0.35 + 0.6 * beat) * (0.5 + 0.5 * (0.5 + 0.5 * cos(m * 1.9 - uFlow * 2.0)));"
            + "  col = col * shade + (col * 0.6 + 0.3) * web * (0.25 + 0.55 * uGlow) * (out0 ? smoothstep(2.0, 8.0, m) : 0.8);"
            + "  gl_FragColor = vec4(min(col, 1.0), uFresh);"
            + "}";

    private final FractalField field;
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final int[] textures = new int[2];
    private final int[] buffers = new int[2];
    /** The one that shows; the other is being drawn. */
    private int front;
    private boolean second;
    private static final float LEAST = 0.3f;
    /** Worked out pixel by pixel, so at part of the size. */
    private static final float START_SCALE = 0.67f;
    private int fullW;
    private int fullH;
    private float scale;
    private int w;
    private int h;
    private int fresh;
    private boolean resize;
    private final float[] drawn = new float[FractalField.PARAMS];
    private final float[] moving = new float[9];
    private final float[] spectrum = new float[FractalField.SPECTRUM + 1];
    private int frame;
    private int program;
    private int aPos;
    private final int[] u = new int[17];
    private static final String[] UNIFORMS = {"uAspect", "uJitter", "uTurn", "uScale", "uCenter", "uC", "uCubic",
            "uMandel", "uKal", "uSectors", "uHue", "uSpread", "uFlow", "uGlow", "uFresh", "uSteps", "uSpec"};

    FractalRenderer(Random random) {
        field = new FractalField(random);
        quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
    }

    /** Starts at the scale it was down to the last time round. */
    @Override void init(int width, int height) {
        fullW = width;
        fullH = height;
        if (scale == 0f) scale = START_SCALE;
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        for (int i = 0; i < u.length; i++) u[i] = GLES20.glGetUniformLocation(program, UNIFORMS[i]);
        GLES20.glGenTextures(2, textures, 0);
        GLES20.glGenFramebuffers(2, buffers, 0);
        allocate();
        for (int i = 0; i < 2; i++) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[i]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D,
                    textures[i], 0);
            GLES20.glClearColor(0, 0, 0, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    private void allocate() {
        w = Math.max(1, Math.round(fullW * scale));
        h = Math.max(1, Math.round(fullH * scale));
        for (int i = 0; i < 2; i++) size(i);
        fresh = 2;
        second = false;
    }

    private void size(int i) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i]);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
    }

    /** Fewer pixels, for a GPU that cannot keep up. Returns false when there are no more to spare. */
    @Override boolean smaller() {
        if (scale <= LEAST) return false;
        scale = Math.max(LEAST, scale * 0.9f);
        // The picture that shows stays until the first smaller one is done.
        resize = true;
        return true;
    }

    @Override void release() {
        GLES20.glDeleteFramebuffers(2, buffers, 0);
        GLES20.glDeleteTextures(2, textures, 0);
        GLES20.glDeleteProgram(program);
    }

    @Override void restart() {
        field.restart();
    }

    @Override int texture() {
        return textures[front];
    }

    @Override float wipe() {
        return 0f;
    }

    @Override void update(Music m, float dt) {
        field.hurry = m.hurry;
        field.update(dt, m.bands, m.energy, m.bass, m.beat, m.strength);
    }

    /** Half of the next picture, into its own buffer. */
    @Override void draw(Music m, int ofW, int ofH, boolean lite) {
        float glow = Math.min(1f, 0.6f * m.bass + 0.6f * m.punch);
        int back = 1 - front;
        if (!second) {
            if (resize) {
                w = Math.max(1, Math.round(fullW * scale));
                h = Math.max(1, Math.round(fullH * scale));
                fresh = 2;
                resize = false;
            }
            if (fresh > 0) size(back);
            // Both halves are of one moment.
            System.arraycopy(field.now, 0, drawn, 0, FractalField.PARAMS);
            System.arraycopy(field.spectrum, 0, spectrum, 0, spectrum.length);
            moving[0] = field.turn;
            moving[1] = field.scale;
            moving[2] = field.cx;
            moving[3] = field.cy;
            moving[4] = field.hue;
            moving[5] = field.spread;
            moving[6] = field.flow;
            moving[7] = glow;
            moving[8] = field.mandel;
            frame = (frame + 1) % 4;
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[back]);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
        GLES20.glScissor(0, second ? h / 2 : 0, w, second ? h - h / 2 : h / 2);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(program);
        float jx = (frame < 2 ? -0.25f : 0.25f) * 2f / w;
        float jy = (frame % 4 == 0 || frame == 3 ? -0.25f : 0.25f) * 2f / h;
        GLES20.glUniform1f(u[0], w / (float) h);
        GLES20.glUniform2f(u[1], jx, jy);
        GLES20.glUniform2f(u[2], (float) Math.cos(moving[0]), (float) Math.sin(moving[0]));
        GLES20.glUniform1f(u[3], moving[1]);
        GLES20.glUniform2f(u[4], drawn[6], drawn[7]);
        GLES20.glUniform2f(u[5], moving[2], moving[3]);
        GLES20.glUniform1f(u[6], drawn[0]);
        GLES20.glUniform1f(u[7], moving[8]);
        GLES20.glUniform1f(u[8], drawn[3]);
        GLES20.glUniform1f(u[9], drawn[4]);
        GLES20.glUniform1f(u[10], moving[4]);
        GLES20.glUniform1f(u[11], moving[5]);
        GLES20.glUniform1f(u[12], moving[6]);
        GLES20.glUniform1f(u[13], moving[7]);
        GLES20.glUniform1f(u[14], fresh > 0 ? 1f : 0.68f);
        GLES20.glUniform1f(u[15], lite ? STEPS * 0.6f : STEPS);
        GLES20.glUniform1fv(u[16], FractalField.SPECTRUM + 1, spectrum, 0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
        if (second) {
            front = back;
            if (fresh > 0) fresh--;
        }
        second = !second;
    }
}

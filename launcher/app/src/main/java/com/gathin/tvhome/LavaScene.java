package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * visualizer_lava: the screen as a lava lamp, see {@link Lava}, wax of the one colour in a liquid of the other, lit by the
 * bulb at the foot. How much wax there is and which way its surface looks is worked out on a grid and blended between;
 * a pixel only has to see on which side of the edge it is, and how that is lit. It needs no buffers of its own.
 */
final class LavaScene extends Scene {
    /** How soft the wax joins: the lower, the sooner. */
    private static final String SOFT = "1.4";
    /** A bit is drawn this much larger than it is, and only the inner part of it counts as wax, so that bits close together are smooth. */
    private static final float WIDE = 1.62f;
    private static final String EDGE = "0.5";

    private static final String VS =
            "attribute vec2 aPos; uniform float uAspect; uniform vec4 uBlob[" + (Lava.BLOBS + Lava.BACK + Lava.FAR) + "];"
            + "uniform vec4 uShape[" + Lava.BLOBS + "]; uniform vec2 uUp; uniform vec2 uPool; uniform float uRipple; uniform float uTime;"
            + "varying highp vec4 vWax; varying highp vec4 vBack; varying highp vec4 vRest;"
            + "vec2 half0; float reach;"
            // The pools, with a surface that is never quite still; behind they are a little higher.
            + "void pools(vec2 p, float back, inout float sum, inout vec4 blend) {"
            + "  float along = dot(p - half0, uUp); float across = dot(p - half0, vec2(-uUp.y, uUp.x));"
            + "  for (int k = 0; k < 2; k++) {"
            + "    float side = k == 0 ? 1.0 : -1.0; float level = (k == 0 ? uPool.x : uPool.y) + back * 0.035; float off = reach + along * side;"
            + "    float f = across * (7.0 - 2.0 * back) + float(k) * 2.0 + back * 4.0; float big = 0.016 + 0.03 * uRipple;"
            + "    level += big * (sin(f + uTime * 1.6) + 0.6 * sin(f * 1.9 - uTime * 2.3));"
            + "    float slope = big * 7.0 * (cos(f + uTime * 1.6) + 1.14 * cos(f * 1.9 - uTime * 2.3));"
            + "    float l = min(3.0, (level - off) / 0.12 + " + EDGE + "); float w = exp(" + SOFT + " * l); sum += w;"
            + "    vec2 n = (uUp * side - vec2(-uUp.y, uUp.x) * slope) * 0.8 * exp(-1.1 * max(l - " + EDGE + ", 0.0));"
            + "    blend += w * vec4(n, 0.12, 0.9);"
            + "  }"
            + "}"
            + "void main() {"
            + "  vec2 p = vec2((aPos.x * 0.5 + 0.5) * uAspect, aPos.y * 0.5 + 0.5);"
            + "  half0 = vec2(uAspect, 1.0) * 0.5; reach = dot(abs(uUp), half0); float up = reach + dot(p - half0, uUp);"
            // The surface flows: what is there is looked up a little beside it.
            + "  vec2 at = p; float wave = 0.011 + 0.014 * uRipple;"
            + "  p += wave * vec2(sin(at.y * 11.0 + uTime * 2.1 + 2.0 * sin(at.x * 4.0 - uTime)), sin(at.x * 9.0 - uTime * 1.7 + 2.0 * sin(at.y * 5.0 + uTime * 1.2)));"
            // A soft most-of-them-all: over 0 in the wax, and 1 less the square of how far out in a round bit.
            + "  float sum = 0.0001; vec4 blend = vec4(0.0);"
            + "  for (int i = 0; i < " + Lava.BLOBS + "; i++) {"
            + "    vec4 b = uBlob[i]; vec4 s = uShape[i]; vec2 d = p - b.xy;"
            + "    float a = dot(d, s.xy); float c = dot(d, vec2(-s.y, s.x));"
            + "    d = (s.xy * (a / s.z) + vec2(-s.y, s.x) * (c / s.w)) / b.z;"
            + "    float w = exp(" + SOFT + " * (1.0 - dot(d, d))); sum += w; blend += w * vec4(d, b.z, b.w);"
            + "  }"
            + "  pools(p, 0.0, sum, blend);"
            + "  vWax = vec4(log(sum) / " + SOFT + " - " + EDGE + ", blend.xyz / sum); vRest.x = blend.w / sum;"
            + "  sum = 0.0001; blend = vec4(0.0);"
            + "  for (int i = " + Lava.BLOBS + "; i < " + (Lava.BLOBS + Lava.BACK) + "; i++) {"
            + "    vec4 b = uBlob[i]; vec2 d = (p - b.xy) / b.z;"
            + "    float w = exp(" + SOFT + " * (1.0 - dot(d, d))); sum += w; blend += w * vec4(d, b.z, b.w);"
            + "  }"
            + "  pools(p, 1.0, sum, blend);"
            + "  vBack = vec4(log(sum) / " + SOFT + " - " + EDGE + ", blend.xyz / sum);"
            + "  float others = -3.0;"
            + "  for (int i = " + (Lava.BLOBS + Lava.BACK) + "; i < " + (Lava.BLOBS + Lava.BACK + Lava.FAR) + "; i++) {"
            + "    vec2 d = (p - uBlob[i].xy) / uBlob[i].z; others = max(others, 1.0 - dot(d, d));"
            + "  }"
            + "  vRest.yzw = vec3(others, up, 2.0 * reach);"
            + "  gl_Position = vec4(aPos, 0.0, 1.0);"
            + "}";
    private static final String FS =
            "precision highp float; varying highp vec4 vWax; varying highp vec4 vBack; varying highp vec4 vRest; uniform vec3 uWax;"
            + "uniform vec3 uLiquid; uniform vec2 uUp; uniform float uHeight; uniform float uGlow; uniform float uHot;"
            + "void main() {"
            + "  float l = vWax.x; vec2 n2 = vWax.yz; float bulb = exp(-2.4 * vRest.z / max(0.5, vRest.w));"
            + "  vec3 c = uLiquid * (0.13 + (0.5 + 0.08 * uGlow) * bulb);"
            // What is far off is neither sharp nor bright.
            + "  c = mix(c, uWax * (0.1 + 0.25 * bulb) + c * 0.5, 0.6 * smoothstep(-1.1, 1.1, vRest.y));"
            // Behind, with the liquid between.
            + "  float back = clamp(vBack.x * max(vBack.w, 0.04) * uHeight / (5.0 * max(0.3, length(vBack.yz))) + 0.5, 0.0, 1.0);"
            + "  if (back > 0.0) {"
            + "    float below = 0.5 - 0.5 * dot(normalize(vec3(vBack.yz, sqrt(max(vBack.x, 0.0)) + 0.1)).xy, uUp);"
            + "    vec3 w = uWax * (0.05 + (0.22 + 0.45 * bulb) * below * below) + c * 0.55;"
            + "    c = mix(c, w, back);"
            + "  }"
            // The wax in front keeps the light from what is behind it, and gives some itself, close by.
            + "  c *= 1.0 - 0.22 * smoothstep(-2.2, 0.0, l);"
            + "  c += uWax * (0.14 + 0.06 * uGlow) * exp(3.0 * min(l, 0.0));"
            + "  float edge = clamp(l * max(vWax.w, 0.04) * uHeight / (2.0 * max(0.3, length(n2))) + 0.5, 0.0, 1.0);"
            + "  if (edge > 0.0) {"
            + "    vec3 n = normalize(vec3(n2 * 1.3, sqrt(max(l, 0.0)) * 0.95 + 0.02));"
            + "    float below = 0.5 - 0.5 * dot(n.xy, uUp); float warm = clamp(vRest.x, 0.0, 1.0);"
            // Light from the bulb comes in from below, the far side is in the dark; warm wax shines by itself.
            + "    vec3 w = uWax * (0.3 + (0.4 + 0.5 * bulb) * below * below + (0.28 + 0.1 * uGlow) * warm);"
            // At the edges light comes through it, from the liquid above too.
            + "    float rim = 1.0 - n.z; rim *= rim; w += (uWax * 0.55 * below + uLiquid * 0.35 * (1.0 - below)) * rim;"
            + "    w += (uWax * 0.4 + 0.25) * warm * (0.2 + uHot) * bulb * n.z;"
            // No more than a sheen: wax is not glass.
            + "    float sheen = max(0.0, dot(n, normalize(vec3(uUp * 0.6 + vec2(-0.3, 0.1), 0.7)))); sheen *= sheen; w += uWax * 0.1 * sheen * sheen;"
            + "    c = mix(c, w, edge);"
            + "  }"
            + "  gl_FragColor = vec4(min(c, 1.0), 1.0);"
            + "}";
    private static final String BUBBLE_VS =
            "attribute vec3 aBubble; uniform float uAspect; uniform float uHeight;"
            + "void main() { gl_Position = vec4(aBubble.x / uAspect * 2.0 - 1.0, aBubble.y * 2.0 - 1.0, 0.0, 1.0); gl_PointSize = 2.0 * aBubble.z * uHeight; }";
    private static final String BUBBLE_FS =
            "precision mediump float; uniform vec3 uTint;"
            + "void main() {"
            + "  vec2 d = gl_PointCoord * 2.0 - 1.0; float r = dot(d, d);"
            + "  float a = smoothstep(1.0, 0.7, r) * (0.2 + 0.6 * r) + 0.5 * smoothstep(0.12, 0.0, dot(d + vec2(0.35), d + vec2(0.35)));"
            + "  gl_FragColor = vec4(uTint * a, 1.0);"
            + "}";
    private static final String[] UNIFORMS = {"uAspect", "uBlob", "uShape", "uUp", "uPool", "uRipple", "uTime", "uWax",
            "uLiquid", "uHeight", "uGlow", "uHot"};

    private static final float COLORS_S = 45f;

    private final Random random;
    private final Lava lava;
    private final SlowColor wax = new SlowColor();
    private final SlowColor liquid = new SlowColor();
    private float colorsFor;
    private final float[] wide = new float[(Lava.BLOBS + Lava.BACK + Lava.FAR) * 4];
    private final Grid grid = new Grid(160, 90);
    private final FloatBuffer bubbles = ByteBuffer.allocateDirect(Lava.BUBBLES * 12).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final int[] u = new int[UNIFORMS.length];
    private int program;
    private int aPos;
    private int bubbleProgram;
    private int aBubble;
    private int bubbleAspect;
    private int bubbleHeight;
    private int bubbleTint;
    private float aspect = 16 / 9f;

    LavaScene(Random random) {
        this.random = random;
        lava = new Lava(random);
    }

    @Override void init(int width, int height) {
        aspect = width / (float) height;
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        for (int i = 0; i < u.length; i++) u[i] = GLES20.glGetUniformLocation(program, UNIFORMS[i]);
        bubbleProgram = AmbienceRenderer.program(BUBBLE_VS, BUBBLE_FS);
        aBubble = GLES20.glGetAttribLocation(bubbleProgram, "aBubble");
        bubbleAspect = GLES20.glGetUniformLocation(bubbleProgram, "uAspect");
        bubbleHeight = GLES20.glGetUniformLocation(bubbleProgram, "uHeight");
        bubbleTint = GLES20.glGetUniformLocation(bubbleProgram, "uTint");
    }

    @Override void release() {
        GLES20.glDeleteProgram(program);
        GLES20.glDeleteProgram(bubbleProgram);
    }

    @Override void restart() {
        lava.restart();
        colorsFor = 0f;
    }

    /** All of it is drawn over. */
    @Override float wipe() {
        return 0f;
    }

    @Override void update(Music m, float dt) {
        lava.update(m, dt, aspect);
        float clock = Math.min(0.1f, dt / m.speed);
        colorsFor -= clock;
        if (colorsFor <= 0f) {
            wax.aim(m.color);
            liquid.aim(m.color2);
            colorsFor = lasting(random, COLORS_S);
        }
        // Half way round the circle takes twenty-five seconds.
        wax.update(rate(clock, 6f), clock / 50f);
        liquid.update(rate(clock, 6f), clock / 50f);
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glUniform1f(u[0], aspect);
        System.arraycopy(lava.data, 0, wide, 0, wide.length);
        for (int i = 0; i < Lava.BLOBS + Lava.BACK; i++) wide[i * 4 + 2] *= WIDE;
        GLES20.glUniform4fv(u[1], Lava.BLOBS + Lava.BACK + Lava.FAR, wide, 0);
        GLES20.glUniform4fv(u[2], Lava.BLOBS, lava.shape, 0);
        GLES20.glUniform2f(u[3], lava.upX, lava.upY);
        GLES20.glUniform2f(u[4], lava.pool, lava.pool2);
        GLES20.glUniform1f(u[5], lava.ripple);
        GLES20.glUniform1f(u[6], lava.time);
        GLES20.glUniform3fv(u[7], 1, wax.rgb, 0);
        GLES20.glUniform3fv(u[8], 1, liquid.rgb, 0);
        GLES20.glUniform1f(u[9], h);
        GLES20.glUniform1f(u[10], Math.min(1f, m.bass));
        GLES20.glUniform1f(u[11], lava.erupting);
        grid.draw(aPos);
        int count = 0;
        bubbles.clear();
        for (int i = 0; i < Lava.BUBBLES; i++) {
            if (lava.bubbles[i * 3 + 2] <= 0f) continue;
            bubbles.put(lava.bubbles, i * 3, 3);
            count++;
        }
        bubbles.position(0);
        if (count == 0) return;
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
        GLES20.glUseProgram(bubbleProgram);
        GLES20.glUniform1f(bubbleAspect, aspect);
        GLES20.glUniform1f(bubbleHeight, h);
        GLES20.glUniform3f(bubbleTint, 0.3f * liquid.rgb[0] + 0.1f, 0.3f * liquid.rgb[1] + 0.1f, 0.3f * liquid.rgb[2] + 0.1f);
        GLES20.glEnableVertexAttribArray(aBubble);
        GLES20.glVertexAttribPointer(aBubble, 3, GLES20.GL_FLOAT, false, 0, bubbles);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count);
        GLES20.glDisableVertexAttribArray(aBubble);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }
}

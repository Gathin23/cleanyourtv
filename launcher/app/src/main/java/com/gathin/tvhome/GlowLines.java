package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * Many separate line pieces with soft edges and a glow, each end with a width, a light and a colour of its own. Where
 * pieces overlap the brighter wins, so joints do not show, or they add up like light. On the GL thread.
 */
final class GlowLines {
    private static final int STRIDE = 13;
    private static final int MAX_EXT = 0x8008;
    private static final String VS =
            "attribute vec4 aA; attribute vec4 aB; attribute vec2 aCorner; attribute vec3 aColor; uniform vec2 uRes; uniform float uGlow;"
            + "varying highp vec2 vLocal; varying highp float vLen; varying highp vec4 vEnds; varying vec3 vColor;"
            + "void main() {"
            + "  vec2 d = aB.xy - aA.xy; float len = length(d); vec2 dir = len > 0.0001 ? d / len : vec2(1.0, 0.0);"
            + "  float h = max(max(aA.z, aB.z), 0.5);"
            // Only as far out as the glow comes to half a step of brightness; beyond that it is nothing but work.
            + "  float seen = 1.0 - min(0.9, pow(0.0019 / max(0.0019, 0.4 * uGlow * max(aA.w, aB.w)), 0.3333));"
            + "  float r = max(h + 1.0, (h * (1.0 + 4.0 * uGlow) + 1.0) * seen) + 0.5; float along = mix(-r, len + r, aCorner.x);"
            + "  vec2 p = aA.xy + dir * along + vec2(-dir.y, dir.x) * aCorner.y * r;"
            + "  vLocal = vec2(along, aCorner.y * r); vLen = len; vEnds = vec4(aA.zw, aB.zw); vColor = aColor;"
            + "  gl_Position = vec4(p / uRes * 2.0 - 1.0, 0.0, 1.0);"
            + "}";
    private static final String FS =
            "precision highp float; varying highp vec2 vLocal; varying highp float vLen; varying highp vec4 vEnds;"
            + "varying vec3 vColor; uniform float uGlow;"
            + "void main() {"
            + "  float x = clamp(vLocal.x, 0.0, vLen); float t = vLen > 0.0 ? x / vLen : 0.0;"
            + "  vec2 end = mix(vEnds.xy, vEnds.zw, t); float h = max(end.x, 0.5);"
            + "  float d = length(vec2(vLocal.x - x, vLocal.y));"
            + "  float core = clamp(h + 0.5 - d, 0.0, 1.0) * min(1.0, end.x * 2.0);"
            + "  float q = max(0.0, 1.0 - d / (h * (1.0 + 4.0 * uGlow) + 1.0));"
            + "  vec3 c = vColor * end.y * (core + 0.4 * uGlow * q * q * q);"
            + "  gl_FragColor = vec4(min(c + max(end.y - 1.0, 0.0) * 0.4 * core, 1.0), 1.0);"
            + "}";

    private final int max;
    private final float[] data;
    private final FloatBuffer buffer;
    private final ShortBuffer indices;
    private int count;
    private float width = Float.MAX_VALUE / 4;
    private float height = Float.MAX_VALUE / 4;
    private int program;
    private int aA;
    private int aB;
    private int aCorner;
    private int aColor;
    private int uRes;
    private int uGlow;
    private boolean canMax;

    /** At most 16383 pieces. */
    GlowLines(int max) {
        this.max = max;
        data = new float[max * 4 * STRIDE];
        buffer = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        indices = ByteBuffer.allocateDirect(max * 12).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int i = 0; i < max; i++) {
            int v = i * 4;
            indices.put((short) v).put((short) (v + 1)).put((short) (v + 2));
            indices.put((short) (v + 2)).put((short) (v + 1)).put((short) (v + 3));
        }
        indices.position(0);
    }

    void init() {
        program = AmbienceRenderer.program(VS, FS);
        aA = GLES20.glGetAttribLocation(program, "aA");
        aB = GLES20.glGetAttribLocation(program, "aB");
        aCorner = GLES20.glGetAttribLocation(program, "aCorner");
        aColor = GLES20.glGetAttribLocation(program, "aColor");
        uRes = GLES20.glGetUniformLocation(program, "uRes");
        uGlow = GLES20.glGetUniformLocation(program, "uGlow");
        String extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS);
        canMax = extensions != null && extensions.contains("GL_EXT_blend_minmax");
    }

    void release() {
        GLES20.glDeleteProgram(program);
    }

    void begin() {
        count = 0;
    }

    /** One piece, in pixels from the bottom left. Light over 1 whitens. */
    void add(float x0, float y0, float half0, float light0, float x1, float y1, float half1, float light1,
             float r, float g, float b) {
        if (count >= max || light0 <= 0.004f && light1 <= 0.004f) return;
        // Nothing of it in the picture, its glow included.
        float r5 = Math.max(half0, half1) * 5f + 2f;
        if (Math.max(x0, x1) < -r5 || Math.min(x0, x1) > width + r5 || Math.max(y0, y1) < -r5 || Math.min(y0, y1) > height + r5) return;
        int o = count * 4 * STRIDE;
        for (int corner = 0; corner < 4; corner++) {
            data[o] = x0;
            data[o + 1] = y0;
            data[o + 2] = half0;
            data[o + 3] = light0;
            data[o + 4] = x1;
            data[o + 5] = y1;
            data[o + 6] = half1;
            data[o + 7] = light1;
            data[o + 8] = corner / 2;
            data[o + 9] = corner % 2 == 0 ? -1 : 1;
            data[o + 10] = r;
            data[o + 11] = g;
            data[o + 12] = b;
            o += STRIDE;
        }
        count++;
    }

    /** Everything added since begin(). glow 0 to 1; sum adds overlapping light up. */
    void draw(int w, int h, float glow, boolean sum) {
        // For the next time round.
        width = w;
        height = h;
        if (count == 0) return;
        buffer.clear();
        buffer.put(data, 0, count * 4 * STRIDE);
        GLES20.glUseProgram(program);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
        if (!sum && canMax) GLES20.glBlendEquation(MAX_EXT);
        GLES20.glUniform2f(uRes, w, h);
        GLES20.glUniform1f(uGlow, glow);
        attribute(aA, 4, 0);
        attribute(aB, 4, 4);
        attribute(aCorner, 2, 8);
        attribute(aColor, 3, 10);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count * 6, GLES20.GL_UNSIGNED_SHORT, indices);
        GLES20.glDisableVertexAttribArray(aA);
        GLES20.glDisableVertexAttribArray(aB);
        GLES20.glDisableVertexAttribArray(aCorner);
        GLES20.glDisableVertexAttribArray(aColor);
        GLES20.glBlendEquation(GLES20.GL_FUNC_ADD);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void attribute(int location, int size, int offset) {
        buffer.position(offset);
        GLES20.glEnableVertexAttribArray(location);
        GLES20.glVertexAttribPointer(location, size, GLES20.GL_FLOAT, false, STRIDE * 4, buffer);
    }
}

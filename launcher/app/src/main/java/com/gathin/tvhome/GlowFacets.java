package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Triangles of light that add up where they overlap, each corner with a brightness of its own. On the GL thread. */
final class GlowFacets {
    private static final int STRIDE = 5;
    private static final String VS = "attribute vec2 aPos; attribute vec3 aColor; uniform vec2 uRes; varying vec3 vColor;"
            + "void main() { vColor = aColor; gl_Position = vec4(aPos / uRes * 2.0 - 1.0, 0.0, 1.0); }";
    private static final String FS = "precision mediump float; varying vec3 vColor; void main() { gl_FragColor = vec4(vColor, 1.0); }";

    private final float[] data;
    private final FloatBuffer buffer;
    private int floats;
    private int program;
    private int aPos;
    private int aColor;
    private int uRes;

    GlowFacets(int max) {
        data = new float[max * 3 * STRIDE];
        buffer = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    void init() {
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        aColor = GLES20.glGetAttribLocation(program, "aColor");
        uRes = GLES20.glGetUniformLocation(program, "uRes");
    }

    void release() {
        GLES20.glDeleteProgram(program);
    }

    void begin() {
        floats = 0;
    }

    /** Room for another triangle. */
    boolean room() {
        return floats + 3 * STRIDE <= data.length;
    }

    /** One of a triangle's corners; three in a row make one. */
    void corner(float x, float y, float r, float g, float b) {
        data[floats++] = x;
        data[floats++] = y;
        data[floats++] = r;
        data[floats++] = g;
        data[floats++] = b;
    }

    void draw(int w, int h) {
        if (floats == 0) return;
        buffer.clear();
        buffer.put(data, 0, floats);
        GLES20.glUseProgram(program);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
        GLES20.glUniform2f(uRes, w, h);
        buffer.position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, STRIDE * 4, buffer);
        buffer.position(2);
        GLES20.glEnableVertexAttribArray(aColor);
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, STRIDE * 4, buffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, floats / STRIDE);
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aColor);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
    }
}

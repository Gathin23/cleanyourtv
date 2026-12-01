package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * The whole screen in small squares, for what changes so little from pixel to pixel that working it out at their corners
 * does, instead of for every pixel. On the GL thread.
 */
final class Grid {
    private final FloatBuffer corners;
    private final ShortBuffer indices;
    private final int count;

    /** At most 32767 corners. */
    Grid(int columns, int rows) {
        corners = ByteBuffer.allocateDirect((columns + 1) * (rows + 1) * 8).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int y = 0; y <= rows; y++) {
            for (int x = 0; x <= columns; x++) corners.put(x * 2f / columns - 1f).put(y * 2f / rows - 1f);
        }
        corners.position(0);
        count = columns * rows * 6;
        indices = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < columns; x++) {
                int a = y * (columns + 1) + x;
                int b = a + columns + 1;
                indices.put((short) a).put((short) (a + 1)).put((short) b);
                indices.put((short) b).put((short) (a + 1)).put((short) (b + 1));
            }
        }
        indices.position(0);
    }

    void draw(int pos) {
        GLES20.glEnableVertexAttribArray(pos);
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, corners);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count, GLES20.GL_UNSIGNED_SHORT, indices);
        GLES20.glDisableVertexAttribArray(pos);
    }
}

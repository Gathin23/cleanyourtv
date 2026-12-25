package io.github.magicdude4eva.nighttrain;

import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.os.Build;

/** Keeps a wide drawing on the graphics chip, in pieces, so that the TV need not draw every house in every frame. */
final class Strip {
    interface Drawing {
        void on(Canvas c);
    }

    private static final int WIDTH = 720, TOP = 60, HEIGHT = 800, KEPT = 4;

    private final Object[] pieces = new Object[KEPT];
    private final long[] numbers = new long[KEPT], looks = new long[KEPT];

    /** Draws what lies between two edges; a piece is drawn anew when it comes into view or its look changes. */
    void draw(Canvas c, long look, float left, float right, Drawing drawing) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !c.isHardwareAccelerated()) drawing.on(c);
        else pieces(c, look, left, right, drawing);
    }

    @TargetApi(Build.VERSION_CODES.Q)
    private void pieces(Canvas c, long look, float left, float right, Drawing drawing) {
        for (int n = (int) Math.floor(left / WIDTH); n * WIDTH < right; n++) {
            int slot = Math.floorMod(n, KEPT);
            RenderNode piece = (RenderNode) pieces[slot];
            if (piece == null) {
                pieces[slot] = piece = new RenderNode("strip");
                piece.setUseCompositingLayer(true, null);
            }
            if (!piece.hasDisplayList() || numbers[slot] != n || looks[slot] != look) {
                piece.setPosition(n * WIDTH, TOP, n * WIDTH + WIDTH + 2, TOP + HEIGHT);    // 2 px over the next one: no seam
                RecordingCanvas r = piece.beginRecording();
                r.translate(-n * WIDTH, -TOP);
                drawing.on(r);
                piece.endRecording();
                numbers[slot] = n;
                looks[slot] = look;
            }
            c.drawRenderNode(piece);
        }
    }
}

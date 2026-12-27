package io.github.magicdude4eva.marbleclock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

/** Runs a {@link Scene} at about 30 frames a second, fitted to the screen. */
final class SceneView extends View {

    private static final long FRAME_MS = 33L;

    private final Scene scene;
    private final long startMs = System.currentTimeMillis();
    private long ahead;
    private boolean running;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            invalidate();
            postDelayed(this, FRAME_MS);
        }
    };

    SceneView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        setBackgroundColor(Color.BLACK);
    }

    void start() {
        if (running) return;
        running = true;
        scene.started();
        post(frame);
    }

    void stop() {
        if (!running) return;
        running = false;
        removeCallbacks(frame);
        scene.stopped();
    }

    void skip() {
        ahead += scene.skip(System.currentTimeMillis() + ahead);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w == 0 || h == 0) return;
        scene.px = Math.max(w / Scene.W, h / Scene.H);
        scene.resized();
    }

    @Override
    protected void onDraw(Canvas c) {
        // Skipping ahead moves the clock only: the drift and everything that swings carry on without a jump.
        long real = System.currentTimeMillis(), now = real + ahead;
        float t = (real - startMs) / 1000f;
        // The picture is a little larger than the screen and wanders a few pixels, so nothing burns in.
        float s = scene.px * 1.012f;
        float dx = (float) Math.sin(t / 97) * 8 * scene.px, dy = (float) Math.cos(t / 71) * 5 * scene.px;
        c.save();
        c.translate(getWidth() / 2f + dx, getHeight() / 2f + dy);
        c.scale(s, s);
        c.translate(-Scene.W / 2, -Scene.H / 2);
        scene.draw(c, now, t);
        c.restore();
    }
}

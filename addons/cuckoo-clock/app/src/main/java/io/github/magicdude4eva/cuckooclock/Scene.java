package io.github.magicdude4eva.cuckooclock;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.Locale;

/** What a screensaver draws, on a stage of 1920 x 1080 that {@link SceneView} fits to the TV. */
abstract class Scene {

    static final float W = 1920f, H = 1080f;

    /** Pixels per stage unit: still parts are painted once into bitmaps of the TV's own resolution. */
    float px = 1f;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint copy = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();

    interface Painter {
        void paint(Canvas c);
    }

    Scene() {
        p.setFilterBitmap(true);
    }

    /** Draws one frame: the wall clock in ms, and the seconds since the scene started. */
    abstract void draw(Canvas c, long now, float t);

    /** For the preview: how many ms to jump ahead to the next thing worth seeing. */
    abstract long skip(long now);

    /** The stage has a new resolution: drop cached bitmaps. */
    void resized() { }

    void started() { }

    void stopped() { }

    Bitmap still(float w, float h, Painter painter) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(w * px)), Math.max(1, Math.round(h * px)),
                Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(px, px);
        painter.paint(c);
        return b;
    }

    void put(Canvas c, Bitmap b, float x, float y) {
        box.set(x, y, x + b.getWidth() / px, y + b.getHeight() / px);
        c.drawBitmap(b, null, box, copy);
    }

    // --- small helpers ------------------------------------------------------------------------------------

    Paint fill(int colour) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(colour);
        return p;
    }

    Paint stroke(int colour, float width) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(colour);
        return p;
    }

    void text(Canvas c, String s, float x, float y, float size, int colour, Paint.Align align, String face, float spacing) {
        fill(colour);
        p.setTypeface(Typeface.create(face, Typeface.NORMAL));
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setLetterSpacing(spacing);
        c.drawText(s, x, y, p);
        p.setLetterSpacing(0f);
    }

    static Path poly(float... v) {
        Path path = new Path();
        path.moveTo(v[0], v[1]);
        for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
        path.close();
        return path;
    }

    static int mix(int a, int b, float t) {
        t = clamp(t);
        int r = 0;
        for (int s = 0; s <= 24; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            r |= Math.round(x + (y - x) * t) << s;
        }
        return r;
    }

    static int alpha(int colour, float a) {
        return colour & 0xFFFFFF | Math.round(clamp(a) * 255) << 24;
    }

    static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    static float smooth(float v) {
        v = clamp(v);
        return v * v * (3 - 2 * v);
    }

    /** A steady random number from 0 to 1 for a place and a purpose: the same every time it is asked. */
    static float rnd(long n, int salt) {
        long x = n * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        x = (x ^ x >>> 30) * 0xBF58476D1CE4E5B9L;
        x = (x ^ x >>> 27) * 0x94D049BB133111EBL;
        x ^= x >>> 31;
        return (x >>> 40) / (float) (1 << 24);
    }

    static String local(String english, String german, String portuguese) {
        String language = Locale.getDefault().getLanguage();
        return "de".equals(language) ? german : "pt".equals(language) ? portuguese : english;
    }
}

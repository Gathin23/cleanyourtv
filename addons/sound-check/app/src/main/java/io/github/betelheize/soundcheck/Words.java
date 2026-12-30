package io.github.betelheize.soundcheck;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;

/** Draws a page as ink, 0 to 255 a pixel, for the shader to light. */
final class Words {

    final Bitmap ink;
    private final Canvas canvas;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);

    Words(int width, int height) {
        ink = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8);
        canvas = new Canvas(ink);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void draw(Page page) {
        canvas.drawColor(0, PorterDuff.Mode.CLEAR);
        float unit = ink.getHeight() / 1080f;
        for (int i = 0; i < page.lines; i++) {
            boolean big = page.size[i] >= 60;
            paint.setTypeface(big ? light : Typeface.SANS_SERIF);
            paint.setLetterSpacing(big ? .01f : .02f);
            paint.setTextSize(page.size[i] * unit);
            paint.setAlpha(Math.round(255 * page.ink[i]));
            float wide = paint.measureText(page.text[i]), most = page.widest[i] * unit;
            if (wide > most) {
                paint.setTextSize(paint.getTextSize() * most / wide);
                wide = most;
            }
            float x = ink.getWidth() / 2f + page.x[i] * unit, y = page.y[i] * unit;
            canvas.drawText(page.text[i], x, y, paint);
            if (i == page.marked) canvas.drawRect(x - wide / 2, y + 20 * unit, x + wide / 2, y + 23 * unit, paint);
        }
    }
}

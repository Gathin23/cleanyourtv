package io.github.kondus00.tonal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.View;

/**
 * The equaliser drawn over the live spectrum: neutral bars of what plays now behind one amber curve of what the
 * effect does. Focus it and press OK to edit: Left and Right pick a band, Up and Down change it by 1 dB, and Back or
 * OK finishes. Until then the arrows move on to the rest of the screen as usual.
 */
final class EqView extends View implements Spectrum.Listener {

    interface OnBandChange { void onBand(int band, int gain); }

    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG),
            bar = new Paint(Paint.ANTI_ALIAS_FLAG), curve = new Paint(Paint.ANTI_ALIAS_FLAG),
            knob = new Paint(Paint.ANTI_ALIAS_FLAG), value = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int[] gains = new int[SoundEngine.BANDS];
    private float[] spectrum = new float[Spectrum.BANDS];
    private int selected = 3;
    private boolean editing, backDown;
    private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean live = true;
    private OnBandChange listener;
    private final float d;

    EqView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        setFocusable(true);
        grid.setColor(Ui.HAIRLINE);
        grid.setStrokeWidth(d);
        label.setColor(Ui.MUTED);
        label.setTypeface(Ui.MONO);
        label.setTextSize(11 * d);
        bar.setColor(0xFF2E2E31);
        curve.setStyle(Paint.Style.STROKE);
        curve.setStrokeWidth(2.5f * d);
        curve.setStrokeCap(Paint.Cap.ROUND);
        curve.setStrokeJoin(Paint.Join.ROUND);
        value.setTypeface(Ui.MONO);
        value.setTextSize(14 * d);
        value.setColor(Ui.TEXT);
        value.setTextAlign(Paint.Align.CENTER);
        hint.setColor(Ui.TEXT2);
        hint.setTextSize(13 * d);
        hint.setTextAlign(Paint.Align.RIGHT);
    }

    void setListener(OnBandChange l) { listener = l; }

    void setGains(int[] g, boolean on) {
        gains = g.clone();
        live = on;
        invalidate();
    }

    @Override public void onBands(float[] bands) {
        spectrum = bands;
        invalidate();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        if (!editing) {
            if (!ok) return super.onKeyDown(code, e);
            editing = true;
            invalidate();
            return true;
        }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (selected > 0) { selected--; invalidate(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (selected < SoundEngine.BANDS - 1) { selected++; invalidate(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                return change(1);
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return change(-1);
            case KeyEvent.KEYCODE_BACK:
                backDown = true;
                editing = false;
                invalidate();
                return true;
            default:
                if (ok) { editing = false; invalidate(); return true; }
                return true;   // everything else stays inside while editing
        }
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        // The Back that ended editing must not also close the screen.
        if (code == KeyEvent.KEYCODE_BACK && backDown) { backDown = false; return true; }
        return super.onKeyUp(code, e);
    }

    private boolean change(int step) {
        int g = Math.max(SoundEngine.MIN_DB, Math.min(SoundEngine.MAX_DB, gains[selected] + step));
        if (g == gains[selected]) return true;
        gains[selected] = g;
        invalidate();
        if (listener != null) listener.onBand(selected, g);
        return true;
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        if (!focused) editing = false;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float left = getPaddingLeft() + 40 * d, right = getWidth() - getPaddingRight() - 12 * d;
        float top = getPaddingTop() + 28 * d, bottom = getHeight() - getPaddingBottom() - 28 * d;
        float labelY = getHeight() - getPaddingBottom() - 8 * d;
        float w = right - left, h = bottom - top;

        // dB grid with engraved-style labels.
        label.setTextAlign(Paint.Align.RIGHT);
        for (int db = SoundEngine.MAX_DB; db >= SoundEngine.MIN_DB; db -= 6) {
            float y = yFor(db, top, h);
            c.drawLine(left, y, right, y, grid);
            c.drawText((db > 0 ? "+" : "") + db, left - 8 * d, y + 4 * d, label);
        }

        // Live spectrum behind the curve.
        float slot = w / spectrum.length, gap = 3 * d;
        for (int i = 0; i < spectrum.length; i++) {
            float bh = spectrum[i] * h;
            if (bh < d) continue;
            rect.set(left + i * slot + gap / 2, bottom - bh, left + (i + 1) * slot - gap / 2, bottom);
            c.drawRoundRect(rect, 2 * d, 2 * d, bar);
        }

        // Frequency labels.
        label.setTextAlign(Paint.Align.CENTER);
        float step = w / SoundEngine.BANDS;
        for (int i = 0; i < SoundEngine.BANDS; i++) {
            int f = SoundEngine.CENTRES[i];
            String s = f >= 1000 ? (f / 1000) + "k" : String.valueOf(f);
            label.setColor(editing && i == selected ? Ui.TEXT : Ui.MUTED);
            c.drawText(s, left + step * (i + 0.5f), labelY, label);
        }
        label.setColor(Ui.MUTED);

        // The curve: a smooth line through the ten band points.
        int ink = live ? Ui.AMBER : Ui.MUTED;
        curve.setColor(ink);
        path.reset();
        float px = 0, py = 0;
        for (int i = 0; i < SoundEngine.BANDS; i++) {
            float x = left + step * (i + 0.5f), y = yFor(gains[i], top, h);
            if (i == 0) path.moveTo(x, y);
            else {
                float mx = (px + x) / 2;
                path.cubicTo(mx, py, mx, y, x, y);
            }
            px = x; py = y;
        }
        c.drawPath(path, curve);

        for (int i = 0; i < SoundEngine.BANDS; i++) {
            float x = left + step * (i + 0.5f), y = yFor(gains[i], top, h);
            boolean sel = editing && i == selected;
            knob.setColor(sel ? Ui.TEXT : ink);
            c.drawCircle(x, y, (sel ? 7 : 4) * d, knob);
            if (sel) {
                knob.setColor(Ui.BG);
                c.drawCircle(x, y, 3.5f * d, knob);
                String v = (gains[i] > 0 ? "+" : "") + gains[i] + " dB";
                float ty = y - 14 * d < top ? y + 26 * d : y - 14 * d;
                c.drawText(v, x, ty, value);
            }
        }
        drawHint(c);
    }

    /** Drawn last, top right: how to get in or out of editing. */
    private void drawHint(Canvas c) {
        if (!isFocused()) return;
        String s = getContext().getString(editing ? R.string.eq_hint_editing : R.string.eq_hint);
        c.drawText(s, getWidth() - getPaddingRight() - 12 * d, getPaddingTop() + 14 * d, hint);
    }

    private static float yFor(int db, float top, float h) {
        return top + (SoundEngine.MAX_DB - db) / (float) (SoundEngine.MAX_DB - SoundEngine.MIN_DB) * h;
    }
}

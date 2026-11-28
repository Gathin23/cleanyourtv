package io.github.kondus00.tonal;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/**
 * The look, in one place. Direction: the front panel of a hi-fi amplifier in a dim living room. Graphite neutrals,
 * one amber accent (the meter backlight) kept for what is actually playing; the remote's focus is a light ring.
 */
final class Ui {

    static final int BG = 0xFF141415, CARD = 0xFF19191B, RAISED = 0xFF232325, DEEP = 0xFF0F0F10;
    static final int TEXT = 0xFFEDEDED, TEXT2 = 0xFFA1A1A6, MUTED = 0xFF85858B;
    static final int HAIRLINE = 0x14EDEDED, FOCUS = 0xCCEDEDED;
    static final int AMBER = 0xFFF2A541;

    static final Typeface SANS = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface SANS_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface MONO = Typeface.MONOSPACE;

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView text(Context c, String s, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face == null ? SANS : face);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Rest: the given fill with a hairline. Focused: one step up with a light ring, readable from the sofa. */
    static StateListDrawable surface(Context c, int rest, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(c, RAISED, FOCUS, 2, radius));
        s.addState(new int[]{}, rounded(c, rest, HAIRLINE, 1, radius));
        return s;
    }

    static GradientDrawable rounded(Context c, int fill, int stroke, int strokeDp, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radius));
        if (stroke != Color.TRANSPARENT) d.setStroke(dp(c, strokeDp), stroke);
        return d;
    }

    /** A focusable control: a row or a pill. */
    static TextView control(Context c, String s, float sp, int rest, float radius) {
        TextView t = text(c, s, sp, TEXT, SANS);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackground(surface(c, rest, radius));
        return t;
    }
}

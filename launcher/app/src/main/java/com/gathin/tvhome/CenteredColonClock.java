package com.gathin.tvhome;

import android.content.Context;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.util.AttributeSet;
import android.widget.TextClock;

/**
 * The Home clock with its colon centred on the digits instead of sitting on the baseline.
 *
 * Outfit has no case-sensitive forms ("case") and no raised colon, so "12:30" sets the colon low: its dots span
 * -10..391 font units while the digits span -10..686 (1000 units per em), which puts the colon's middle 0.148 em
 * below the digits' middle. Every time TextClock sets the time, each ':' is shifted up by that much of the current
 * text size. Only the drawing moves: the line height and the clock's width stay the same.
 */
public class CenteredColonClock extends TextClock {
    /** (digit middle - colon middle) / em for Outfit: ((-10 + 686) - (-10 + 391)) / 2 / 1000. */
    private static final float COLON_RAISE_EM = 0.148f;

    public CenteredColonClock(Context context) {
        super(context);
    }

    public CenteredColonClock(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public CenteredColonClock(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public void setText(CharSequence text, BufferType type) {
        if (text != null && text.length() > 0 && indexOfColon(text) >= 0) {
            SpannableString s = new SpannableString(text);
            for (int i = 0; i < s.length(); i++) {
                if (s.charAt(i) == ':') s.setSpan(new RaiseSpan(), i, i + 1, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            text = s;
            if (type == BufferType.NORMAL) type = BufferType.SPANNABLE;
        }
        super.setText(text, type);
    }

    private static int indexOfColon(CharSequence text) {
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == ':') return i;
        return -1;
    }

    /** Moves the glyph up by COLON_RAISE_EM of the paint's text size; a negative baseline shift is up. */
    private static final class RaiseSpan extends MetricAffectingSpan {
        @Override
        public void updateDrawState(TextPaint tp) {
            tp.baselineShift -= Math.round(tp.getTextSize() * COLON_RAISE_EM);
        }

        @Override
        public void updateMeasureState(TextPaint tp) {
            // Width and line metrics stay those of the plain colon.
        }
    }
}

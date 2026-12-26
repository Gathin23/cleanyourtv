package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** A verse or hadith at the largest size whose every line fits the view. It never ellipsizes. */
public class FitText extends TextView {
    private float max = 34, min = 14;
    /** False when even the smallest size is too tall: the text would be cut (checked for every bundled text). */
    boolean fits = true;

    /** Layout's constants, not LineBreaker's: the same values, and LineBreaker only exists from Android 10. */
    @SuppressLint("WrongConstant")
    public FitText(Context context, AttributeSet attrs) {
        super(context, attrs);
        setGravity(Gravity.CENTER);
        setIncludeFontPadding(true);
        int room = Math.round(4 * getResources().getDisplayMetrics().density);
        setPadding(room, room, room, room);   // for marks that reach outside the first or last line
        setTextColor(0xFFFFFFFF);
        setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);
        setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
    }

    void show(Verses.Verse verse, float maxDp, float minDp) {
        max = maxDp;
        min = minDp;
        Typeface face = getResources().getFont(verse.quran ? R.font.amiri_quran : R.font.plex_medium);
        setTypeface(face);
        // The Quran font's own line height already leaves room for the marks above and below.
        setLineSpacing(0, verse.quran ? 1f : 1.12f);
        setText(verse.shown());
        fit(getWidth(), getHeight());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        fit(w, h);
        // The size changed inside a layout pass, which would drop the request setTextSize makes.
        post(this::requestLayout);
    }

    private void fit(int w, int h) {
        int width = w - getPaddingLeft() - getPaddingRight(), height = h - getPaddingTop() - getPaddingBottom();
        if (width <= 0 || height <= 0) return;
        float density = getResources().getDisplayMetrics().density, size = max;
        while (size > min && !fits(size * density, width, height)) size -= 0.5f;
        fits = fits(size * density, width, height);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * density);
    }

    @SuppressLint("WrongConstant")
    private boolean fits(float px, int width, int height) {
        TextPaint p = new TextPaint(getPaint());
        p.setTextSize(px);
        CharSequence t = getText();
        StaticLayout l = StaticLayout.Builder.obtain(t, 0, t.length(), p, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(getLineSpacingExtra(), getLineSpacingMultiplier())
                .setIncludePad(getIncludeFontPadding()).setBreakStrategy(getBreakStrategy()).build();
        return l.getHeight() <= height;
    }
}

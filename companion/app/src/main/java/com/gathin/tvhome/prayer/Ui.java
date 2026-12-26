package com.gathin.tvhome.prayer;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.TextView;

/** The home screen's look: dark glass, the green of the next prayer, Plex Arabic. */
final class Ui {
    static final int GREEN = 0xFF14704A, GREEN_EDGE = 0xFF5FD3A0, GLASS = 0xE60A121C, EDGE = 0x33FFFFFF;
    static final int WHITE = 0xFFFFFFFF, SOFT = 0xFFD5DEE6, AMBER = 0xFFFFD27A;

    private Ui() {
    }

    static int px(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float size, int font, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTypeface(c.getResources().getFont(font));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        // Marks under the last letter reach below the line.
        t.setPadding(0, px(c, 1), 0, px(c, 3));
        t.setTextDirection(android.view.View.TEXT_DIRECTION_RTL);
        return t;
    }

    static GradientDrawable box(Context c, int fill, int edge, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(px(c, 0.75f), edge);
        d.setCornerRadius(px(c, radius));
        return d;
    }
}

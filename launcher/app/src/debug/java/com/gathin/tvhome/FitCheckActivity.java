package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;

/** Measures every bundled text in the home card and in the screensaver, and logs any that would be cut. */
public class FitCheckActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        HomePanel panel = new HomePanel(this, null);
        View saver = getLayoutInflater().inflate(R.layout.dream_clock, root, false);
        root.addView(saver);
        root.addView(panel);
        setContentView(root);
        root.postDelayed(() -> {
            check("home", panel.verseView(), 38f, 18f);
            check("saver", saver.findViewById(R.id.saverVerse), 44f, 18f);
        }, 1500);
    }

    private void check(String where, FitText view, float max, float min) {
        float density = getResources().getDisplayMetrics().density, smallest = 999;
        int cut = 0;
        String at = "";
        for (Verses.Verse v : Verses.all(this)) {
            view.show(v, max, min);
            float dp = view.getTextSize() / density;
            if (!view.fits) cut++;
            if (dp < smallest) {
                smallest = dp;
                at = v.source;
            }
            Log.i("FitCheck", where + " " + dp + " " + view.fits + " " + v.source);
        }
        Log.i("FitCheck", where + " RESULT texts=" + Verses.all(this).size() + " cut=" + cut + " smallest=" + smallest + "dp " + at);
    }
}

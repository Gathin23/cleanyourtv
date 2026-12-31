package io.github.abhaymhatre.marathipanchang;

import android.graphics.drawable.ColorDrawable;
import android.service.dreams.DreamService;

/** The Warli screensaver. Android starts it only when the owner has selected it. */
public final class PanchangDream extends DreamService {
    private WarliView view;
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        view = new WarliView(this, City.cityNamed(getSharedPreferences(PanchangActivity.PREFS, MODE_PRIVATE)
                .getString(PanchangActivity.KEY_CITY, Marathi.defaultCity().name)), null);
        getWindow().setBackgroundDrawable(new ColorDrawable(0xff1a100e));
        setContentView(view);
    }
    @Override public void onDreamingStarted() { super.onDreamingStarted(); view.start(); }
    @Override public void onDreamingStopped() { if (view != null) view.stop(); super.onDreamingStopped(); }
    @Override public void onDetachedFromWindow() { if (view != null) view.stop(); super.onDetachedFromWindow(); }
}

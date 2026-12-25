package com.gathin.villagesanctuary;

import android.service.dreams.DreamService;

/** Android TV screensaver service running the zero-allocation Village Sanctuary pixel world. */
public final class SanctuaryDream extends DreamService {

    private SanctuaryView view;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        view = new SanctuaryView(this, false);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (view != null) {
            view.start();
        }
    }

    @Override
    public void onDreamingStopped() {
        if (view != null) {
            view.stop();
        }
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (view != null) {
            view.destroy();
            view = null;
        }
        super.onDetachedFromWindow();
    }
}

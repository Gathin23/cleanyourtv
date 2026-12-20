package io.github.cleanyourtv.fireplace;

import android.service.dreams.DreamService;

/** The screensaver: the fireplace without the hint, until any key wakes the TV. */
public class FireDream extends DreamService {

    private FireView view;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        view = new FireView(this);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        view.start();
    }

    @Override
    public void onDreamingStopped() {
        view.stop();
        super.onDreamingStopped();
    }
}

package com.gathin.overhead;

import android.service.dreams.DreamService;

/**
 * The system screensaver: the live picture, not interactive, so any key wakes the TV back to where it was.
 * The view starts its network threads when it is attached and visible and stops them when it goes.
 */
public class OverheadDream extends DreamService {

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        setContentView(new OverheadView(this, Config.load(getFilesDir())));
    }
}

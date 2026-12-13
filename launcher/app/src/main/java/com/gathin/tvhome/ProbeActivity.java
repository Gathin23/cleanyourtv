package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * An opaque activity that closes after a short delay. HomeKeyService opens it once at boot
 * (stock_home_redirect probeAtBoot): the opaque window hides the stock launcher so Android sends a
 * TYPE_WINDOW_STATE_CHANGED when it resumes on close, letting the service distinguish it from an
 * HDMI input. A translucent probe never hides the stock launcher, so its resume sends no event and
 * the boot redirect never fires on some firmware (TCL G10, Google TV 12, #1546).
 * The 600 ms delay gives Android time to fully hide the stock launcher before the probe closes.
 */
public class ProbeActivity extends Activity {
    private static final int CLOSE_DELAY_MS = 600;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        new Handler(Looper.getMainLooper()).postDelayed(this::close, CLOSE_DELAY_MS);
    }

    @SuppressWarnings("deprecation")
    private void close() {
        finish();
        overridePendingTransition(0, 0);
    }
}

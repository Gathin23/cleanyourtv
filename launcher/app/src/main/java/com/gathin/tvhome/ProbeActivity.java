package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;

/**
 * An invisible activity that closes right away. HomeKeyService opens it once at boot (stock_home_redirect):
 * whatever was on screen comes back to the front when it closes and sends a window event, so the service can
 * tell the stock home from an HDMI input without reading the screen (#1116).
 *
 * At boot it can also open sooner and stay, in Home's background colour. Android starts the service's process about
 * two seconds before the boot animation ends, but binds it only when the system gets round to it, up to five seconds
 * later, and HomeCover cannot be shown before that. An activity can, so the stock home is hidden from the start.
 */
public class ProbeActivity extends Activity {
    private static final String COLOR = "color";
    private static final String HOME = "home";
    /** For HomeCover's first frame, as this one makes way for it. */
    private static final long HANDOVER_MS = 300L;
    /** Set from the covering start until its close. */
    private static boolean covering;
    /** This cover has started Home, so nothing is left to probe for. */
    private static boolean openedHome;
    private static ProbeActivity cover;

    /**
     * Opens it as a cover that stays until {@link #handOver}, or for as long as HomeCover may stay. With
     * {@code home} it starts Home on top of itself, and goes once Home is there.
     */
    static void cover(Context context, int color, boolean home) {
        context.startActivity(flags(new Intent(context, ProbeActivity.class)
                .putExtra(COLOR, color | 0xFF000000).putExtra(HOME, home)));
        covering = true;
    }

    /** The service is bound and HomeCover is up. False when there is no cover here, so a probe has to be opened. */
    static boolean handOver() {
        if (openedHome) return true;
        if (!covering) return false;
        covering = false;
        if (cover != null) cover.closeIn(HANDOVER_MS);
        return true;
    }

    static Intent flags(Intent open) {
        return open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!getIntent().hasExtra(COLOR)) {
            getWindow().getDecorView().post(this::close);
            return;
        }
        getWindow().setBackgroundDrawable(new ColorDrawable(getIntent().getIntExtra(COLOR, 0)));
        cover = this;
        if (getIntent().getBooleanExtra(HOME, false)) {
            openedHome = true;
            // Once this one has drawn, so that Home's own start never uncovers what is behind.
            View screen = getWindow().getDecorView();
            screen.postOnAnimation(() -> screen.post(() -> startActivity(HomeKeyService.homeOverStock(this))));
        }
        closeIn(covering ? HomeKeyService.COVER_BOOT_MS : HANDOVER_MS);
    }

    @Override
    protected void onDestroy() {
        if (cover == this) {
            cover = null;
            covering = false;
        }
        super.onDestroy();
    }

    private void closeIn(long delayMs) {
        getWindow().getDecorView().postDelayed(this::close, delayMs);
    }

    @SuppressWarnings("deprecation")
    private void close() {
        finish();
        overridePendingTransition(0, 0);
    }
}

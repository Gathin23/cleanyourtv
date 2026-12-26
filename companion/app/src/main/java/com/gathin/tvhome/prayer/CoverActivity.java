package com.gathin.tvhome.prayer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

/**
 * An empty screen behind the adhan. Live TV and HDMI cannot be paused and go on sounding under a window, but they fall
 * silent once another screen replaces them, and come back when it closes.
 */
public class CoverActivity extends Activity {
    private static CoverActivity open;
    private static boolean wanted;

    static void show(Context ctx) {
        wanted = true;
        try {
            ctx.startActivity(new Intent(ctx, CoverActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (RuntimeException e) {
            Log.w("Prayer.Cover", "not shown: " + e);
        }
    }

    static void hide() {
        wanted = false;
        if (open != null) open.finishAndRemoveTask();
    }

    static boolean shown() {
        return wanted && open != null;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        open = this;
        // The adhan ended while this was opening, or Android brought back an old one.
        if (!wanted) finishAndRemoveTask();
    }

    @Override
    protected void onDestroy() {
        if (open == this) open = null;
        super.onDestroy();
    }
}

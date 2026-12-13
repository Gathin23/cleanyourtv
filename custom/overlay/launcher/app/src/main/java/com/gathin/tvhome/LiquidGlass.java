package com.gathin.tvhome;

import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;

/**
 * The same light frost as the home dock, for the app library and the other panels.
 * It does not recolor or replace the wallpaper. The picture stays whatever is playing.
 */
final class LiquidGlass {
    private LiquidGlass() {}

    static void apply(View view) {
        float density = view.getResources().getDisplayMetrics().density;
        view.setBackgroundResource(R.drawable.glass_frost);
        view.setClipToOutline(true);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 28f * density);
            }
        });
    }
}

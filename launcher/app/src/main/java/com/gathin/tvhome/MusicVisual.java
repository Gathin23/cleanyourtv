package com.gathin.tvhome;

import android.content.Context;
import android.view.View;

/** A visualizer for what the TV plays, picked by the theme's visualizer_style: "bars" or "ambience". */
interface MusicVisual {
    void start();

    void stop();

    View view();

    static MusicVisual create(Context ctx, boolean fullscreen) {
        int color = Config.visualizerColor(ctx);
        int color2 = Config.visualizerColor2(ctx);
        return "ambience".equals(Config.visualizerStyle(ctx))
                ? new AmbienceView(ctx, fullscreen, color, color2)
                : new VisualizerView(ctx, fullscreen, color, color2);
    }
}

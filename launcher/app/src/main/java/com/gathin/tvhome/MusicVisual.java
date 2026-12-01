package com.gathin.tvhome;

import android.content.Context;
import android.view.View;

/** A visualizer for what the TV plays, picked by the theme's visualizer_style: "bars" or "ambience". */
interface MusicVisual {
    void start();

    void stop();

    View view();

    /** Called on the main thread with true when the visualizer starts drawing music, false when it stops. */
    void setOnPlayingChanged(java.util.function.Consumer<Boolean> listener);

    static MusicVisual create(Context ctx, boolean fullscreen) {
        return create(ctx, fullscreen, Config.visualizerStyle(ctx));
    }

    static MusicVisual create(Context ctx, boolean fullscreen, String style) {
        int color = Config.visualizerColor(ctx);
        int color2 = Config.visualizerColor2(ctx);
        return "ambience".equals(style)
                ? new AmbienceView(ctx, fullscreen, color, color2)
                : new VisualizerView(ctx, fullscreen, color, color2);
    }
}

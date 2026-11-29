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
        int color = Config.visualizerColor(ctx);
        int color2 = Config.visualizerColor2(ctx);
        return "ambience".equals(Config.visualizerStyle(ctx))
                ? new AmbienceView(ctx, fullscreen, color, color2, Config.visualizerResolution(ctx),
                        Config.visualizerSmoothLines(ctx),
                        Config.visualizerStrongReaction(ctx),
                        Config.visualizerPipes(ctx), Config.visualizerNumbers(ctx), Config.visualizerFractals(ctx),
                        Config.visualizerNegative(ctx))
                : new VisualizerView(ctx, fullscreen, color, color2);
    }
}

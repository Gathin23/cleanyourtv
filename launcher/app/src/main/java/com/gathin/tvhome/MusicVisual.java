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

    /** Every effect in its turn. */
    int PREVIEW_OFF = -1;
    /** The shapes only, as the settings page shows them. */
    int PREVIEW_MAIN = 0;
    int PREVIEW_PIPES = 1;
    /** A scene of SceneShow, with its number added. */
    int PREVIEW_SCENE = 10;
    /** A shape, with its number added. */
    int PREVIEW_SHAPE = 100;

    /** Other settings, without starting over; only those VisualizerOptions.needsRestart() is fine with. */
    default void options(VisualizerOptions options) {}

    default void preview(int effect) {}

    /** On to the next effect. */
    default void skip() {}

    static MusicVisual create(Context ctx, boolean fullscreen) {
        return create(ctx, fullscreen, Config.visualizerOptions(ctx));
    }

    static MusicVisual create(Context ctx, boolean fullscreen, VisualizerOptions options) {
        return options.get(VisualizerOptions.STYLE) == VisualizerOptions.AMBIENCE
                ? new AmbienceView(ctx, fullscreen, options)
                : new VisualizerView(ctx, fullscreen, options.color, options.color2);
    }
}

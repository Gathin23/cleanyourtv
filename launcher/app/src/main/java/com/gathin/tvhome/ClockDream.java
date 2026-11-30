package com.gathin.tvhome;

import android.service.dreams.DreamService;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * Screensaver: the launcher's thin clock and date on black, over a slow ambient glow (ClockScene), or the visualizer
 * while music plays. Any key wakes the TV, but with the visualizer a colour key opens its settings over it.
 * No network, no images: cheap enough for a 1 GB TV.
 */
public class ClockDream extends DreamService implements VisualizerPanel.Host {

    private ClockScene scene;
    private MusicVisual visualizer;
    private VisualizerPanel panel;
    private boolean dreaming;
    /** A colour key was pressed for the panel, so its release is not for anyone else either. */
    private int swallow = KeyEvent.KEYCODE_UNKNOWN;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // the theme's locale, as ClockActivity
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        // With the visualizer the keys come here first, see dispatchKeyEvent; otherwise any key wakes the TV.
        setInteractive(Config.visualizer(this));
        setFullscreen(true);
        setScreenBright(false);
        setContentView(R.layout.dream_clock);
        ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
        restartVisual(Config.visualizerOptions(this));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (!isInteractive()) return super.dispatchKeyEvent(event);
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (!down && code == swallow) {
            swallow = KeyEvent.KEYCODE_UNKNOWN;
            return true;
        }
        if (isColour(code)) {
            if (down && event.getRepeatCount() == 0) {
                swallow = code;
                if (panelOpen()) closePanel();
                else openPanel();
            }
            return true;
        }
        if (panelOpen()) {
            if (code != KeyEvent.KEYCODE_BACK) return getWindow().superDispatchKeyEvent(event);
            if (down && event.getRepeatCount() == 0) {
                swallow = code;
                if (!panel.back()) closePanel();
            }
            return true;
        }
        // Volume and the music's own keys do not end it.
        if (isSound(code)) {
            return getWindow().superDispatchKeyEvent(event);
        }
        wakeUp();
        return true;
    }

    private static boolean isColour(int code) {
        return code == KeyEvent.KEYCODE_PROG_RED || code == KeyEvent.KEYCODE_PROG_GREEN
                || code == KeyEvent.KEYCODE_PROG_YELLOW || code == KeyEvent.KEYCODE_PROG_BLUE;
    }

    private static boolean isSound(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PAUSE: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP: case KeyEvent.KEYCODE_MEDIA_NEXT: case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_MEDIA_REWIND: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                return true;
            default:
                return false;
        }
    }

    private boolean panelOpen() {
        return panel != null && panel.getVisibility() == View.VISIBLE;
    }

    private void openPanel() {
        if (panel == null) {
            // What is on stays on beside the settings, except on the row of an effect of its own.
            panel = new VisualizerPanel(this, this, MusicVisual.PREVIEW_OFF, 0xD90B0E13);
            root().addView(panel, new FrameLayout.LayoutParams(
                    Math.round(VisualizerPanel.WIDTH_DP * getResources().getDisplayMetrics().density),
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START | Gravity.TOP));
        }
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(0f);
        panel.animate().alpha(1f).setDuration(250).start();
        panel.open();
    }

    private void closePanel() {
        panel.close();
        panel.setVisibility(View.GONE);
    }

    private ViewGroup root() {
        return (ViewGroup) findViewById(R.id.dreamContent).getParent();
    }

    @Override
    public MusicVisual visual() {
        return visualizer;
    }

    @Override
    public void restartVisual(VisualizerOptions options) {
        ViewGroup root = root();
        if (visualizer != null) {
            visualizer.stop();
            root.removeView(visualizer.view());
            visualizer = null;
            scene.setShown(true);
        }
        if (!options.is(VisualizerOptions.ENABLED)) return;
        visualizer = MusicVisual.create(this, true, options);
        visualizer.setOnPlayingChanged(playing -> scene.setShown(!playing));
        if (panelOpen()) visualizer.preview(panel.preview());
        root.addView(visualizer.view(), root.indexOfChild(findViewById(R.id.dreamContent)), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        if (dreaming) visualizer.start();
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        dreaming = true;
        scene.start();
        if (visualizer != null) visualizer.start();
    }

    @Override
    public void onDreamingStopped() {
        dreaming = false;
        if (panelOpen()) closePanel();
        scene.stop();
        if (visualizer != null) visualizer.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (scene != null) scene.stop();
        super.onDetachedFromWindow();
    }
}

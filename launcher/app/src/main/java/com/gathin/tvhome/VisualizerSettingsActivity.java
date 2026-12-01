package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** The Visualizer page: its settings with the visualizer itself beside them. */
public final class VisualizerSettingsActivity extends Activity implements VisualizerPanel.Host {
    private FrameLayout root;
    private VisualizerPanel panel;
    private MusicVisual visual;
    private boolean resumed;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        panel = new VisualizerPanel(this, this, MusicVisual.PREVIEW_MAIN, 0xFF0B0E13);
        root.addView(panel, new FrameLayout.LayoutParams(width(), ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START | Gravity.TOP));
        setContentView(root);
        panel.open();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        restartVisual(panel.options());
    }

    @Override
    protected void onPause() {
        resumed = false;
        removeVisual();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (!panel.back()) super.onBackPressed();
    }

    @Override
    public MusicVisual visual() {
        return visual;
    }

    @Override
    public void restartVisual(VisualizerOptions options) {
        removeVisual();
        if (!resumed || !options.is(VisualizerOptions.ENABLED)) return;
        visual = MusicVisual.create(this, true, options);
        visual.preview(panel.preview());
        FrameLayout.LayoutParams beside = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        beside.setMarginStart(width());
        root.addView(visual.view(), 0, beside);
        visual.start();
    }

    private void removeVisual() {
        if (visual == null) return;
        visual.stop();
        root.removeView(visual.view());
        visual = null;
    }

    private int width() {
        return Math.round(VisualizerPanel.WIDTH_DP * getResources().getDisplayMetrics().density);
    }
}

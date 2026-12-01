package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * The clock screensaver shown by Home itself after home_idle_clock_minutes without input. Some TVs' own
 * screens (CVTE's live TV) do not keep the screen on, so the system screensaver would cut into programmes;
 * this one only ever starts from Home. Any key returns to Home. Opened from the Visualizer tile (the
 * VisualizerTile alias) it always runs the music visualizer, Ambience when Launcher settings has it off.
 */
public class ClockActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }


    private ClockScene scene;
    private MusicVisual visualizer;
    /** The press that opened this screen ends here; only a key pressed on this screen closes it. */
    private boolean keyDown;

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dream_clock);
        ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
        boolean tile = getComponentName().getClassName().endsWith(".VisualizerTile");
        if (tile || Config.visualizer(this)) {
            String style = Config.visualizer(this) ? Config.visualizerStyle(this) : "ambience";
            View content = findViewById(R.id.dreamContent);
            ViewGroup root = (ViewGroup) content.getParent();
            visualizer = MusicVisual.create(this, true, style);
            visualizer.setOnPlayingChanged(playing -> scene.setShown(!playing));
            root.addView(visualizer.view(), root.indexOfChild(content), new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        scene.start();
        if (visualizer != null) visualizer.start();
    }

    @Override
    protected void onPause() {
        scene.stop();
        if (visualizer != null) visualizer.stop();
        super.onPause();
        finish();   // never left behind in the back stack
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // The key that wakes the clock should not also act on Home, so it is consumed here.
        if (event.getAction() == KeyEvent.ACTION_DOWN) keyDown = true;
        else if (event.getAction() == KeyEvent.ACTION_UP && keyDown) finish();
        return true;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        finish();
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}

package com.gathin.villagesanctuary;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Interactive fullscreen Leanback activity for Village Sanctuary.
 * Supports OK (wind gust burst), Left/Right (temporary preview presets),
 * Up/Down (HUD toggle), and Back (exit Preview Mode or leave activity).
 */
public final class SanctuaryActivity extends Activity {

    private SanctuaryView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUi();

        view = new SanctuaryView(this, true);
        applyIntentOptions(getIntent());
        setContentView(view);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIntentOptions(intent);
    }

    private void applyIntentOptions(Intent intent) {
        if (intent == null || view == null) return;
        if (intent.hasExtra("preview")) {
            int preset = intent.getIntExtra("preview", -1);
            if (preset >= 0) {
                view.setPreviewPreset(preset);
            }
        }
        if (intent.hasExtra("hud")) {
            view.setHudVisible(intent.getBooleanExtra("hud", true));
        }
        if (intent.getBooleanExtra("gust", false)) {
            view.triggerGust();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (view != null) {
            view.start();
        }
    }

    @Override
    protected void onPause() {
        if (view != null) {
            view.stop();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (view != null) {
            view.destroy();
            view = null;
        }
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (view != null) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                case KeyEvent.KEYCODE_BUTTON_A:
                    if (event.getRepeatCount() == 0) view.triggerGust();
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (event.getRepeatCount() == 0) view.cyclePreview(-1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (event.getRepeatCount() == 0) view.cyclePreview(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (event.getRepeatCount() == 0) view.toggleHud();
                    return true;
                case KeyEvent.KEYCODE_BACK:
                    if (view.exitPreviewIfActive()) {
                        return true;
                    }
                    break;
                default:
                    break;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }
}

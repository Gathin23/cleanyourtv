package com.gathin.overhead;

import android.app.Activity;
import android.content.Intent;
import android.view.KeyEvent;

/**
 * The module card on cleanyourtv's Home and the launcher entry: the screensaver's picture at once. Left and Right
 * change the style (saved, so the screensaver uses it too), OK opens the settings, Back leaves.
 */
public class OverheadActivity extends Activity {

    private OverheadView view;
    private Config config;

    @Override
    protected void onStart() {
        super.onStart();
        // Built again on every start, so what the settings changed shows at once.
        config = Config.load(getFilesDir());
        view = new OverheadView(this, config);
        setContentView(view);
    }

    @Override
    protected void onStop() {
        // A fresh view next time; the old one stops its threads as it leaves the window.
        setContentView(new android.view.View(this));
        view = null;
        super.onStop();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down && event.getRepeatCount() == 0 && view != null) {
                    String next = Config.stepStyle(config.style, key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    view.setStyle(next);
                    Config.save(getFilesDir(), config);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (down && event.getRepeatCount() == 0) startActivity(new Intent(this, SettingsActivity.class));
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (down) finish();
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }
}

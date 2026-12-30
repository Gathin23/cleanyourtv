package io.github.maxhayim.startupbranding;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Undo: turn the welcome screen off, put every setting back to its default, or delete the pictures. The last
 * two take OK twice, so one stray press doesn't undo an evening's work.
 */
public class ResetActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private Page page;
    /** The row waiting for its second OK, or -1. */
    private int armed = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        page = new Page(this, getString(R.string.restore_defaults), false);
        page.subtitle.setText(R.string.reset_subtitle);
        build(0);
    }

    @Override
    protected void onPause() {
        main.removeCallbacksAndMessages(null);
        armed = -1;
        super.onPause();
    }

    private void build(int focus) {
        page.rows.removeAllViews();
        Look l = Prefs.load(this);
        int pictures = Images.list(this).size();
        page.add(getString(R.string.turn_off), getString(R.string.turn_off_detail), () -> {
            Look x = Prefs.load(this);
            x.mode = Look.Mode.OFF;
            Prefs.save(this, x);
            done(R.string.turned_off, 0);
        }).setValue(l.mode == Look.Mode.OFF ? getString(R.string.mode_off) : "");
        page.add(getString(R.string.restore_defaults), getString(R.string.restore_all_detail),
                () -> twice(1, () -> {
                    Prefs.clear(this);
                    done(R.string.restored, 1);
                })).setValue(armed == 1 ? getString(R.string.ok_again) : "");
        page.add(getString(R.string.delete_pictures), pictures == 0 ? getString(R.string.no_pictures)
                        : getResources().getQuantityString(R.plurals.delete_pictures_detail, pictures, pictures),
                pictures == 0 ? null : () -> twice(2, () -> {
                    boolean ok = Images.deleteAll(this);
                    Look x = Prefs.load(this);
                    x.image = "";
                    Prefs.save(this, x);
                    done(ok ? R.string.pictures_deleted : R.string.pictures_not_deleted, 2);
                })).setValue(armed == 2 ? getString(R.string.ok_again) : "");
        page.focus(focus);
    }

    private void twice(int row, Runnable action) {
        if (armed != row) {
            armed = row;
            build(row);
            main.removeCallbacksAndMessages(null);
            main.postDelayed(() -> {
                armed = -1;
                build(page.focused());
            }, 5000);
            return;
        }
        armed = -1;
        main.removeCallbacksAndMessages(null);
        action.run();
    }

    private void done(int message, int focus) {
        page.subtitle.setText(message);
        build(focus);
    }
}

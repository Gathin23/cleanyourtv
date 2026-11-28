package io.github.kondus00.tonal;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * For a remote button: moves to the next preset and shows its name for a moment over whatever plays, then closes.
 * Pressing again while it is up moves on again. With the effects off, a press turns them back on at the preset they
 * had. PowerActivity, for the same button held, switches the effects off and on.
 */
public class CycleActivity extends Activity {

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView label, name;
    private final Runnable close = this::finish;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackground(Ui.rounded(this, 0xF219191B, Ui.HAIRLINE, 1, 16));
        card.setPadding(Ui.dp(this, 32), Ui.dp(this, 16), Ui.dp(this, 32), Ui.dp(this, 16));
        label = Ui.text(this, "", 13, Ui.MUTED, Ui.SANS);
        card.addView(label);
        name = Ui.text(this, "", 24, Ui.TEXT, Ui.SANS);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(name);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = Ui.dp(this, 64);
        root.addView(card, p);
        setContentView(root);
        next();
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        next();
    }

    /** What this press does, as the overlay's two lines: a label and the new state. */
    protected String[] step(SoundEngine e) {
        if (!e.enabled()) {
            e.setEnabled(true);
            return new String[]{getString(R.string.effects_on), SoundEngine.name(this, e.manual())};
        }
        return new String[]{getString(R.string.cycle_label), SoundEngine.name(this, e.cycle())};
    }

    private void next() {
        String[] t = step(SoundEngine.get(this));
        label.setText(t[0]);
        name.setText(t[1]);
        main.removeCallbacks(close);
        main.postDelayed(close, 1600);
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(close);
        super.onDestroy();
    }
}

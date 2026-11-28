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
 * Pressing again while it is up moves on again.
 */
public class CycleActivity extends Activity {

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView name;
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
        card.addView(Ui.text(this, getString(R.string.cycle_label), 13, Ui.MUTED, Ui.SANS));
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

    private void next() {
        name.setText(SoundEngine.name(this, SoundEngine.get(this).cycle()));
        main.removeCallbacks(close);
        main.postDelayed(close, 1600);
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(close);
        super.onDestroy();
    }
}

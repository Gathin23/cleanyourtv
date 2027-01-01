package home.phoneremote;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shows the pairing code. Codes exist only while this screen is in front. */
public final class PairActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView title, steps, code, count;
    private Button forget;
    private int before;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        App.self.startRemote();
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackgroundColor(getColor(R.color.night));
        v.setPadding(80, 60, 80, 60);
        title = text(v, 34, 0xFFFFFFFF);
        title.setText(R.string.pair_title);
        steps = text(v, 20, getColor(R.color.soft));
        code = text(v, 84, 0xFFFFFFFF);
        code.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        code.setLetterSpacing(0.12f);
        code.setTextDirection(android.view.View.TEXT_DIRECTION_LTR);
        count = text(v, 18, getColor(R.color.soft));
        forget = new Button(this);
        forget.setText(R.string.forget_all);
        forget.setAllCaps(false);
        forget.setTextSize(18);
        forget.setOnClickListener(x -> { App.self.pairing.forgetAll(); before = 0; refresh(); });
        v.addView(forget, new LinearLayout.LayoutParams(-2, -2));
        setContentView(v);
    }

    private TextView text(LinearLayout parent, int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 12, 0, 12);
        parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        before = App.self.pairing.count();
        refresh();
    }

    @Override protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        App.self.pairing.close();
        super.onPause();
    }

    /** Only on a change, so the screen rests between seconds. */
    private static void set(TextView v, String s) {
        if (!s.contentEquals(v.getText())) v.setText(s);
    }

    private void refresh() {
        handler.removeCallbacksAndMessages(null);
        Pairing p = App.self.pairing;
        int n = p.count();
        set(count, getString(R.string.paired_count, n));
        forget.setVisibility(n > 0 ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
        if (!Tls.ready(this)) {
            set(steps, getString(R.string.pair_no_cert));
            set(code, "");
        } else if (n > before) {
            set(title, getString(R.string.pair_done));
            set(steps, "");
            set(code, "✓");
            p.close();
            handler.postDelayed(this::finish, 2500);
            return;
        } else {
            String c = p.open(SystemClock.elapsedRealtime());
            set(steps, getString(c == null ? R.string.pair_locked : R.string.pair_steps));
            set(code, c == null ? "" : c.substring(0, 3) + " " + c.substring(3));
        }
        handler.postDelayed(this::refresh, 1000);
    }
}

package io.github.kondus00.tonal;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Control from a phone on the same network: the QR code carries the address with the access code, and the phones
 * connected now are listed under it. A new code ends every open page, which then says so.
 */
public class PhoneActivity extends Activity {

    private final Handler main = new Handler(Looper.getMainLooper());
    private SoundEngine engine;
    private ImageView qr;
    private TextView url, toggle;
    private LinearLayout list;
    private String shown = null;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            showClients();
            main.postDelayed(this, 1500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        engine = SoundEngine.get(this);
        if (!engine.prefs.contains("web")) engine.prefs.edit().putBoolean("web", true).apply();

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(64), dp(40), dp(64), dp(40));

        qr = new ImageView(this);
        qr.setBackground(Ui.rounded(this, Color.WHITE, Color.TRANSPARENT, 0, 16));
        qr.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.addView(qr, new LinearLayout.LayoutParams(dp(248), dp(248)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cl.leftMargin = dp(48);
        root.addView(col, cl);

        col.addView(Ui.text(this, getString(R.string.phone_title), 28, Ui.TEXT, Ui.SANS));
        TextView how = Ui.text(this, getString(R.string.phone_how), 16, Ui.TEXT2, Ui.SANS);
        how.setLineSpacing(0, 1.3f);
        how.setPadding(0, dp(12), 0, dp(16));
        col.addView(how);
        url = Ui.text(this, "", 14, Ui.MUTED, Ui.MONO);
        url.setPadding(0, 0, 0, dp(24));
        col.addView(url);

        LinearLayout buttons = new LinearLayout(this);
        toggle = Ui.control(this, "", 15, Ui.CARD, 10);
        toggle.setGravity(Gravity.CENTER);
        toggle.setOnClickListener(v -> {
            engine.prefs.edit().putBoolean("web", !engine.prefs.getBoolean("web", false)).apply();
            refresh();
        });
        buttons.addView(toggle, new LinearLayout.LayoutParams(dp(208), dp(44)));
        TextView rotate = Ui.control(this, getString(R.string.new_code), 15, Ui.CARD, 10);
        rotate.setGravity(Gravity.CENTER);
        rotate.setOnClickListener(v -> { WebServer.get(this).newToken(); refresh(); });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(152), dp(44));
        rl.leftMargin = dp(12);
        buttons.addView(rotate, rl);
        col.addView(buttons);

        TextView head = Ui.text(this, getString(R.string.connected_title), 13, Ui.MUTED, Ui.SANS);
        head.setPadding(dp(4), dp(32), 0, dp(8));
        col.addView(head);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list);

        setContentView(root);
        refresh();
        toggle.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); main.post(poll); }
    @Override protected void onPause() { main.removeCallbacks(poll); super.onPause(); }

    private void refresh() {
        boolean on = engine.prefs.getBoolean("web", false);
        // The service runs the server; start it here too in case the service is off.
        if (on) WebServer.get(this).start(); else WebServer.get(this).stop();
        toggle.setText(getString(on ? R.string.page_on : R.string.page_off));
        toggle.setTextColor(on ? Ui.AMBER : Ui.TEXT2);
        shown = null;
        showClients();
        String ip = WebServer.address();
        if (ip == null || !on) {
            url.setText(getString(ip == null ? R.string.no_network : R.string.turn_on_hint));
            qr.setImageBitmap(null);
            qr.setAlpha(0.15f);
            return;
        }
        String link = "http://" + ip + ":" + WebServer.PORT + "/?k=" + WebServer.token(engine);
        String fp = Tls.fingerprint();
        url.setText(fp.isEmpty() ? link : link + "\nHTTPS " + fp);
        qr.setAlpha(1f);
        qr.setImageBitmap(code(link, dp(216)));
    }

    /** Rebuilds the list only when it changed, so the remote's focus is not disturbed every poll. */
    private void showClients() {
        List<WebServer.Client> clients = engine.prefs.getBoolean("web", false)
                ? WebServer.get(this).connected() : java.util.Collections.emptyList();
        StringBuilder key = new StringBuilder();
        for (WebServer.Client c : clients) key.append(c.id).append(c.device).append(';');
        if (key.toString().equals(shown)) return;
        shown = key.toString();
        list.removeAllViews();
        if (clients.isEmpty()) {
            TextView none = Ui.text(this, getString(R.string.connected_none), 15, Ui.TEXT2, Ui.SANS);
            none.setPadding(dp(4), dp(4), 0, 0);
            list.addView(none);
            return;
        }
        for (WebServer.Client c : clients) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), 0, dp(16), 0);
            row.setBackground(Ui.rounded(this, Ui.CARD, Ui.HAIRLINE, 1, 10));
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(Ui.AMBER);
            android.view.View d = new android.view.View(this);
            d.setBackground(dot);
            row.addView(d, new LinearLayout.LayoutParams(dp(8), dp(8)));
            TextView name = Ui.text(this, c.device, 15, Ui.TEXT, Ui.SANS);
            name.setPadding(dp(12), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            String since = getString(R.string.connected_since, DateFormat.getTimeFormat(this).format(c.since));
            row.addView(Ui.text(this, c.ip + "   " + since, 13, Ui.MUTED, Ui.MONO));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
            p.bottomMargin = dp(4);
            list.addView(row, p);
        }
    }

    private static Bitmap code(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 0);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int[] px = new int[size * size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) px[y * size + x] = m.get(x, y) ? 0xFF141415 : Color.WHITE;
            return Bitmap.createBitmap(px, size, size, Bitmap.Config.RGB_565);
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(float v) { return Ui.dp(this, v); }
}

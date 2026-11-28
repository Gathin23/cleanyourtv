package io.github.kondus00.tonal;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One screen for the remote, 960x540 dp: presets on the left, the equaliser over the live spectrum on the right,
 * three switches under it. Every change goes straight to the effect.
 */
public class FxActivity extends Activity {

    private SoundEngine engine;
    private TextView status, power, phone, levelT, nightT, roomT, loudT, compareT, voiceT, punchT;
    private final String[] ids = SoundEngine.allIds();
    private final TextView[] rows = new TextView[ids.length];
    private EqView eq;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        engine = SoundEngine.get(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(dp(40), dp(32), dp(40), dp(32));

        // Header: name and what plays now on the left, power and phone on the right.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(Ui.text(this, getString(R.string.app_name), 24, Ui.TEXT, Ui.SANS));
        status = Ui.text(this, "", 13, Ui.TEXT2, Ui.SANS);
        status.setPadding(0, dp(8), 0, dp(2));
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(status);
        header.addView(titles, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        power = pill("");
        power.setOnClickListener(v -> { engine.setEnabled(!engine.enabled()); refresh(); });
        header.addView(power, new LinearLayout.LayoutParams(dp(152), dp(40)));
        compareT = pill("");
        compareT.setOnClickListener(v -> { engine.setBypass(!engine.bypass()); refresh(); });
        LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(dp(152), dp(40));
        cpl.leftMargin = dp(12);
        cpl.rightMargin = dp(12);
        header.addView(compareT, cpl);
        phone = pill(getString(R.string.phone));
        phone.setOnClickListener(v -> startActivity(new Intent(this, PhoneActivity.class)));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(112), dp(40));
        pl.leftMargin = dp(12);
        header.addView(phone, pl);
        root.addView(header, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        bl.topMargin = dp(24);
        root.addView(body, bl);

        // Presets.
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        TextView tl = Ui.text(this, getString(R.string.mode_label), 13, Ui.MUTED, Ui.SANS);
        tl.setPadding(dp(4), 0, 0, dp(4));
        list.addView(tl);
        TextView hold = Ui.text(this, getString(R.string.cycle_hint), 11, Ui.MUTED, Ui.SANS);
        hold.setPadding(dp(4), 0, 0, dp(8));
        list.addView(hold);
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            TextView r = Ui.control(this, SoundEngine.name(this, id), 16, Ui.BG, 10);
            r.setPadding(dp(16), 0, dp(16), 0);
            r.setOnClickListener(v -> { engine.setManual(id); refresh(); });
            r.setOnLongClickListener(v -> { engine.setInCycle(id, !engine.inCycle(id)); refresh(); return true; });
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
            if (i > 0) rl.topMargin = dp(4);
            list.addView(r, rl);
            rows[i] = r;
        }
        body.addView(list, new LinearLayout.LayoutParams(dp(232), LinearLayout.LayoutParams.MATCH_PARENT));

        // Equaliser card and the switches under it.
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rlp.leftMargin = dp(24);
        body.addView(right, rlp);

        FrameLayout card = new FrameLayout(this);
        eq = new EqView(this);
        eq.setBackground(Ui.surface(this, Ui.CARD, 16));
        eq.setPadding(dp(12), dp(12), dp(12), dp(8));
        eq.setListener((band, gain) -> { engine.setBand(band, gain); refresh(); });
        card.addView(eq, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        right.addView(card, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout toggles = new LinearLayout(this);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        tlp.topMargin = dp(12);
        right.addView(toggles, tlp);
        levelT = toggle(toggles, false, v -> { engine.setLeveling(!engine.leveling()); refresh(); });
        loudT = toggle(toggles, true, v -> { engine.setLoudness(!engine.loudness()); refresh(); });
        loudT.setOnLongClickListener(v -> { engine.nextLoudnessLevel(); refresh(); return true; });
        nightT = toggle(toggles, true, v -> { engine.setNightSchedule(!engine.nightSchedule()); refresh(); });
        LinearLayout fx = new LinearLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        flp.topMargin = dp(8);
        right.addView(fx, flp);
        voiceT = toggle(fx, false, v -> { engine.setVoice(!engine.voice()); refresh(); });
        punchT = toggle(fx, true, v -> { engine.setPunch(!engine.punch()); refresh(); });
        roomT = toggle(fx, true, v -> {
            if (engine.hasRoom()) { engine.setRoomOn(!engine.roomOn()); refresh(); }
            else startActivity(new Intent(this, PhoneActivity.class));
        });


        setContentView(root);
        refresh();
        int cur = indexOf(engine.manual());
        TextView first = rows[cur >= 0 ? cur : 0];
        root.post(first::requestFocus);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Spectrum.get().add(eq);
        }
    }

    @Override protected void onPause() {
        Spectrum.get().remove(eq);
        super.onPause();
    }

    private void refresh() {
        boolean on = engine.enabled();
        String[] eff = engine.effective();
        String manual = engine.manual();
        power.setText(getString(on ? R.string.effects_on : R.string.effects_off));
        power.setTextColor(on ? Ui.AMBER : Ui.TEXT2);
        for (int i = 0; i < ids.length; i++) {
            boolean picked = ids[i].equals(manual), playing = on && ids[i].equals(eff[0]);
            rows[i].setBackground(Ui.surface(this, picked ? Ui.RAISED : Ui.BG, 10));
            rows[i].setTextColor(picked || playing ? Ui.TEXT : Ui.TEXT2);
            rows[i].setCompoundDrawablesRelativeWithIntrinsicBounds(engine.inCycle(ids[i]) ? ring() : blank(), null,
                    playing ? dot() : null, null);
            rows[i].setCompoundDrawablePadding(dp(10));
        }
        eq.setGains(engine.gains(eff[0]), on);
        status.setText(statusLine(on, eff) + "  ·  " + outputName(this, engine.output()));
        setToggle(levelT, getString(R.string.toggle_level), engine.leveling());
        setToggle(nightT, getString(R.string.toggle_night, engine.nightFrom(), engine.nightTo()), engine.nightSchedule());
        if (engine.loudness()) {
            int[] lv = {0, R.string.loud_light, R.string.loud_medium, R.string.loud_strong};
            setToggleState(loudT, getString(R.string.toggle_loudness), getString(lv[engine.loudnessLevel()]), true);
        } else setToggle(loudT, getString(R.string.toggle_loudness), false);
        setToggle(voiceT, getString(R.string.toggle_voice), engine.voice());
        setToggle(punchT, getString(R.string.toggle_punch), engine.punch());
        compareT.setText(getString(engine.bypass() ? R.string.compare_on : R.string.compare));
        compareT.setTextColor(engine.bypass() ? Ui.TEXT : Ui.TEXT2);
        if (engine.hasRoom()) setToggle(roomT, getString(R.string.toggle_room), engine.roomOn());
        else { roomT.setText(getString(R.string.toggle_room_measure)); roomT.setTextColor(Ui.TEXT2); }
    }

    private String statusLine(boolean on, String[] eff) {
        if (!serviceEnabled()) return getString(R.string.status_service_off);
        if (!on) return getString(R.string.status_off);
        String name = SoundEngine.name(this, eff[0]);
        if ("night".equals(eff[1])) return getString(R.string.status_night, name, engine.nightTo());
        return name;
    }

    static String outputName(android.content.Context c, String type) {
        switch (type) {
            case "arc": return c.getString(R.string.output_arc);
            case "bt": return c.getString(R.string.output_bt);
            case "spdif": return c.getString(R.string.output_spdif);
            case "wired": return c.getString(R.string.output_wired);
            case "usb": return c.getString(R.string.output_usb);
            default: return c.getString(R.string.output_tv);
        }
    }

    private String appName(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private boolean serviceEnabled() {
        String list = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return list != null && list.contains(getPackageName() + "/");
    }

    private int indexOf(String id) {
        for (int i = 0; i < ids.length; i++) if (ids[i].equals(id)) return i;
        return -1;
    }

    private TextView pill(String s) {
        TextView t = Ui.control(this, s, 15, Ui.CARD, 10);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView toggle(LinearLayout row, boolean gap, View.OnClickListener click) {
        TextView t = Ui.control(this, "", 13, Ui.CARD, 10);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(8), 0, dp(8), 0);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        if (gap) p.leftMargin = dp(12);
        row.addView(t, p);
        return t;
    }

    private void setToggle(TextView t, String label, boolean on) {
        setToggleState(t, label, getString(on ? R.string.state_on : R.string.state_off), on);
    }

    /** The label in primary text, the state after it: light when on, muted when off. Amber stays for what plays. */
    private void setToggleState(TextView t, String label, String state, boolean on) {
        SpannableString s = new SpannableString(label + "   " + state);
        s.setSpan(new ForegroundColorSpan(on ? Ui.TEXT : Ui.MUTED), s.length() - state.length(), s.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(s);
    }

    /** Marks a preset on the remote button's list: a small hollow ring, quiet next to the amber "playing" dot. */
    private GradientDrawable ring() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(dp(1.5f), Ui.MUTED);
        g.setSize(dp(8), dp(8));
        return g;
    }

    /** Keeps the names aligned whether or not a row has the ring. */
    private GradientDrawable blank() {
        GradientDrawable g = new GradientDrawable();
        g.setSize(dp(8), dp(8));
        return g;
    }

    private GradientDrawable dot() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Ui.AMBER);
        g.setSize(dp(6), dp(6));
        return g;
    }

    private int dp(float v) { return Ui.dp(this, v); }
}

package com.gathin.overhead;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * The settings, for the remote's D-pad: OK on a setting steps to its next choice and saves it; the centre is two
 * text fields and a Save button. Reached from the TV's screensaver settings and from the card (OK).
 * When the screensaver starts is the TV's own setting (or setup.sh's IDLE_MINUTES).
 */
public class SettingsActivity extends Activity {

    private static final int ASK_LOCATION = 1;
    private File dir;
    private Button styleButton, radiusButton, unitsButton, hudButton, centreMarkButton, trailButton;
    private Button clockSizeButton, cardSizeButton, labelSizeButton, runwayInfoButton;
    private Button busyPlacesButton, locationButton;
    private EditText lat, lon;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dir = getFilesDir();
        int pad = dp(48);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(pad * 2, pad, pad * 2, pad);

        TextView title = new TextView(this);
        title.setText(R.string.settings_title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setPadding(0, 0, 0, dp(16));
        list.addView(title);

        styleButton = button(list, v -> change(c -> c.style = Config.stepStyle(c.style, 1)));
        radiusButton = button(list, v -> change(c -> c.radiusKm = Config.nextRadius(c.radiusKm)));
        unitsButton = button(list, v -> change(c -> c.units = Config.nextUnits(c.units)));
        hudButton = button(list, v -> change(c -> c.hud = Config.nextHud(c.hud)));
        centreMarkButton = button(list, v -> change(c -> c.centreMark = Config.nextCentreMark(c.centreMark)));
        trailButton = button(list, v -> change(c -> c.trail = Config.nextTrail(c.trail)));
        clockSizeButton = button(list, v -> change(c -> c.clockSize = Config.nextSize(c.clockSize)));
        cardSizeButton = button(list, v -> change(c -> c.cardSize = Config.nextSize(c.cardSize)));
        labelSizeButton = button(list, v -> change(c -> c.labelSize = Config.nextSize(c.labelSize)));
        // Which airport (runway_airport) is set with setup.sh only; auto takes the one nearest the centre.
        runwayInfoButton = button(list, v -> change(c -> c.runwayInfo = Config.nextRunwayInfo(c.runwayInfo)));
        busyPlacesButton = button(list, v -> change(c -> c.busyPlaces = Config.nextBusyPlaces(c.busyPlaces)));

        locationButton = button(list, v -> toggleLocation());

        TextView heading = new TextView(this);
        heading.setText(R.string.centre_heading);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        heading.setPadding(dp(8), dp(24), 0, dp(4));
        list.addView(heading);
        lat = field(list, R.string.lat_hint);
        lon = field(list, R.string.lon_hint);
        lon.setImeOptions(EditorInfo.IME_ACTION_DONE);
        lon.setOnEditorActionListener((v, action, event) -> {
            saveCentre();
            return true;
        });
        Button save = new Button(this);
        save.setText(R.string.save_centre);
        save.setOnClickListener(v -> saveCentre());
        list.addView(save, wrap(dp(8)));

        TextView info = new TextView(this);
        info.setText(R.string.settings_info);
        info.setPadding(dp(8), dp(24), 0, dp(8));
        list.addView(info);

        Button preview = new Button(this);
        preview.setText(R.string.preview);
        preview.setOnClickListener(v -> startActivity(new Intent(this, OverheadActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)));
        list.addView(preview, wrap(dp(16)));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        setContentView(scroll);
        styleButton.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        show(Config.load(dir));   // setup.sh may have changed them meanwhile
    }

    private interface Edit {
        void apply(Config c);
    }

    private void change(Edit edit) {
        Config c = Config.load(dir);
        edit.apply(c);
        Config.save(dir, c);
        show(Config.load(dir));
    }

    private void show(Config c) {
        styleButton.setText(getString(R.string.setting_style, getString(styleName(c.style))));
        radiusButton.setText(getString(R.string.setting_radius, c.radiusKm));
        unitsButton.setText(getString(R.string.setting_units,
                getString(c.metric() ? R.string.units_metric : R.string.units_aviation)));
        hudButton.setText(getString(R.string.setting_hud,
                getString(Config.HUDS[1].equals(c.hud) ? R.string.hud_diagonal : R.string.hud_rotate)));
        centreMarkButton.setText(getString(R.string.setting_centre_mark, getString(
                "on".equals(c.centreMark) ? R.string.centre_mark_on
                        : "off".equals(c.centreMark) ? R.string.centre_mark_off : R.string.centre_mark_auto)));
        trailButton.setText(getString(R.string.setting_trail, trailName(c.trail)));
        clockSizeButton.setText(getString(R.string.setting_clock_size, c.clockSize));
        cardSizeButton.setText(getString(R.string.setting_card_size, c.cardSize));
        labelSizeButton.setText(getString(R.string.setting_label_size, c.labelSize));
        runwayInfoButton.setText(getString(R.string.setting_runway_info, c.runwayInfoOn()
                ? getString(R.string.runway_info_on, Config.AUTO_AIRPORT.equals(c.runwayAirport)
                        ? getString(R.string.runway_airport_auto) : c.runwayAirport)
                : getString(R.string.runway_info_off)));
        busyPlacesButton.setText(getString(R.string.setting_busy_places,
                getString(c.busyPlacesOn() ? R.string.busy_places_on : R.string.busy_places_off)));
        locationButton.setText(getString(R.string.setting_auto_location, getString(
                c.autoLocation && TvLocation.permitted(this) ? R.string.centre_mark_on : R.string.centre_mark_off)));
        if (!lat.hasFocus() && !lon.hasFocus()) {
            lat.setText(Config.degrees(c.lat));
            lon.setText(Config.degrees(c.lon));
        }
    }

    private void toggleLocation() {
        if (Config.load(dir).autoLocation && TvLocation.permitted(this)) {
            change(c -> c.autoLocation = false);
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(R.string.location_explanation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (TvLocation.permitted(this)) change(c -> c.autoLocation = true);
                    else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, ASK_LOCATION);
                }).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != ASK_LOCATION) return;
        boolean granted = TvLocation.permitted(this);
        change(c -> c.autoLocation = granted);
        if (!granted) Toast.makeText(this, R.string.location_denied, Toast.LENGTH_LONG).show();
    }

    private void saveCentre() {
        Double la = Config.coordinate(lat.getText().toString(), Config.MAX_LAT);
        Double lo = Config.coordinate(lon.getText().toString(), 180);
        if (la == null || lo == null) {
            Toast.makeText(this, R.string.centre_invalid, Toast.LENGTH_LONG).show();
            return;
        }
        change(c -> {
            c.lat = la;
            c.lon = lo;
        });
        lat.setText(Config.degrees(la));
        lon.setText(Config.degrees(lo));
        Toast.makeText(this, R.string.centre_saved, Toast.LENGTH_SHORT).show();
    }

    /** "Short (about 90 s)", "60 s", "5 km" or "Whole path". */
    private String trailName(String trail) {
        int n = Config.trailNumber(trail);
        if ("full".equals(trail)) return getString(R.string.trail_full);
        if (n > 0 && trail.endsWith("km")) return getString(R.string.trail_km, n);
        if (n > 0) return getString(R.string.trail_seconds, n);
        return getString(R.string.trail_short);
    }

    static int styleName(String id) {
        switch (id) {
            case "minimal": return R.string.style_minimal;
            case "dusk": return R.string.style_dusk;
            case "retro": return R.string.style_retro;
            case "chart": return R.string.style_chart;
            case "aurora": return R.string.style_aurora;
            default: return R.string.style_radar;
        }
    }

    private Button button(LinearLayout list, android.view.View.OnClickListener click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        list.addView(b, wrap(0));
        return b;
    }

    private EditText field(LinearLayout list, int hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(360), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        list.addView(e, lp);
        return e;
    }

    private LinearLayout.LayoutParams wrap(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        return lp;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

package io.github.maxhayim.brightness;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The tile and module card open this: one list, the first row the master switch, so normal screen is a single OK
 * away. Left and Right change a value and the layer follows at once, over this screen too, as a preview.
 * No text fields and nothing to type.
 */
public class MainActivity extends Activity {
    private Dimming.Settings s;
    private LinearLayout rows;
    private TextView status;
    private Row permissionRow, onRow, brightnessRow, nightRow, nightBrightnessRow, warmthRow, startRow, endRow;
    private TvPicture tv;
    private boolean tvAvailable;
    /** The TV's "allow" prompt while this app may not change the picture yet; null once allowed. */
    private volatile PendingIntent tvAsk;
    private Row tvRow, tvBacklightRow, tvContrastRow, tvBrightnessRow, tvDynamicRow, tvTakeRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF0D1117);
        page.setPadding(px(48), px(32), px(48), px(24));
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(28);
        title.setTextColor(0xFFFFFFFF);
        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(0xFF8B949E);
        status.setPadding(0, 0, 0, px(16));
        page.addView(title);
        page.addView(status);

        ScrollView scroll = new ScrollView(this);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView hint = new TextView(this);
        hint.setText(R.string.hint);
        hint.setTextSize(13);
        hint.setTextColor(0xFF8B949E);
        hint.setPadding(px(16), px(12), 0, 0);
        page.addView(hint);
        setContentView(page);
        tv = new TvPicture(this);
        tvAvailable = tv.available();
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The overlay permission may have been granted in Settings or over ADB meanwhile.
        s = Prefs.load(this);
        boolean allowed = DimService.canDraw(this);
        if ((permissionRow == null) == !allowed) build();
        refresh();
        DimService.start(this);
        if (tvAvailable) {
            // A binder call into the TV's settings app, which may have to start: off the main thread.
            new Thread(() -> {
                PendingIntent ask = tv.permissionRequest();
                runOnUiThread(() -> {
                    boolean changed = (ask == null) != (tvAsk == null);
                    tvAsk = ask;
                    if (changed && !isFinishing()) build();
                });
            }).start();
        }
    }

    private void build() {
        s = Prefs.load(this);
        rows.removeAllViews();
        permissionRow = null;
        if (!DimService.canDraw(this)) {
            permissionRow = add(new Row(this, getString(R.string.permission_title),
                    getString(R.string.permission_detail), false, this::askPermission, null));
            permissionRow.setValue(getString(R.string.not_allowed));
        }
        onRow = add(new Row(this, getString(R.string.dimming_title),
                getString(R.string.dimming_detail), false, () -> {
                    s.on = !s.on;
                    changed();
                }, d -> {
                    s.on = d > 0;
                    changed();
                }));
        brightnessRow = add(new Row(this, getString(R.string.brightness_title),
                getString(R.string.brightness_detail), true, null,
                d -> {
                    s.brightness = Dimming.stepBrightness(s.brightness, d);
                    changed();
                }));
        nightRow = add(new Row(this, getString(R.string.night_mode_title), null, false, () -> stepNight(1), this::stepNight));
        nightBrightnessRow = add(new Row(this, getString(R.string.night_brightness_title),
                getString(R.string.night_brightness_detail), true, null, d -> {
                    s.nightBrightness = Dimming.stepBrightness(s.nightBrightness, d);
                    changed();
                }));
        warmthRow = add(new Row(this, getString(R.string.warmth_title),
                getString(R.string.warmth_detail), true, null, d -> {
            s.warmth += d * Dimming.WARMTH_STEP;
            changed();
        }));
        startRow = add(new Row(this, getString(R.string.night_start_title),
                getString(R.string.night_start_detail), false, null,
                d -> {
                    s.nightStart += d * Dimming.TIME_STEP;
                    changed();
                }));
        endRow = add(new Row(this, getString(R.string.night_end_title),
                getString(R.string.night_end_detail), false, null, d -> {
            s.nightEnd += d * Dimming.TIME_STEP;
            changed();
        }));
        if (tvAvailable) buildTvRows();
        (permissionRow != null ? permissionRow : onRow).requestFocus();
    }

    /** The TV's own picture, on TVs whose picture menu allows it: the light the dimming layer can't take away. */
    private void buildTvRows() {
        tvRow = add(new Row(this, getString(R.string.tv_picture_title),
                getString(R.string.tv_picture_detail), false, () -> {
                    s.tvPicture = !s.tvPicture;
                    changed();
                }, d -> {
                    s.tvPicture = d > 0;
                    changed();
                }));
        if (tvAsk != null) {
            Row ask = add(new Row(this, getString(R.string.tv_allow_title),
                    getString(R.string.tv_allow_detail), false, () -> {
                        try {
                            tvAsk.send();
                        } catch (PendingIntent.CanceledException ignored) {
                            // Asked again on the next open.
                        }
                    }, null));
            ask.setValue(getString(R.string.not_allowed));
        }
        tvBacklightRow = add(new Row(this, getString(R.string.tv_backlight_title),
                getString(R.string.tv_backlight_detail),
                true, null, d -> {
                    s.tvNight = s.tvNight.withBacklight(Dimming.stepPercent(s.tvNight.backlight, d));
                    changed();
                }));
        tvContrastRow = add(new Row(this, getString(R.string.tv_contrast_title),
                getString(R.string.tv_contrast_detail), true, null,
                d -> {
                    s.tvNight = s.tvNight.withContrast(Dimming.stepPercent(s.tvNight.contrast, d));
                    changed();
                }));
        tvBrightnessRow = add(new Row(this, getString(R.string.tv_brightness_title),
                getString(R.string.tv_brightness_detail),
                true, null, d -> {
                    s.tvNight = s.tvNight.withBrightness(Dimming.stepPercent(s.tvNight.brightness, d));
                    changed();
                }));
        tvDynamicRow = add(new Row(this, getString(R.string.tv_dynamic_title),
                getString(R.string.tv_dynamic_detail),
                false, () -> {
                    s.tvNight = s.tvNight.withDynamicBacklight(!s.tvNight.dynamicBacklight);
                    changed();
                }, null));
        tvTakeRow = add(new Row(this, getString(R.string.tv_take_title),
                getString(R.string.tv_take_detail), false, this::takeTvPicture, null));
    }

    private void takeTvPicture() {
        tvTakeRow.setValue(getString(R.string.tv_reading));
        new Thread(() -> {
            Dimming.Picture now = tv.read();
            runOnUiThread(() -> {
                if (now == null) {
                    tvTakeRow.setValue(getString(R.string.not_allowed));
                    return;
                }
                s.tvNight = now;
                changed();
                tvTakeRow.setValue(getString(R.string.tv_taken));
            });
        }).start();
    }

    private Row add(Row r) {
        rows.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    /** Night mode picked here; it replaces whatever the one-press toggle remembered. */
    private void stepNight(int d) {
        s.night = Dimming.Night.values()[(s.night.ordinal() + d + 3) % 3];
        Prefs.setNightBeforeToggle(this, null);
        changed();
    }

    /** Saves, which the running service sees at once; starts it when the new settings need it. */
    private void changed() {
        Prefs.save(this, s);
        refresh();
        DimService.start(this);
    }

    private void refresh() {
        boolean h24 = DateFormat.is24HourFormat(this);
        int minute = DimService.minuteNow();
        onRow.setValue(getString(s.on ? R.string.value_on : R.string.value_off));
        brightnessRow.setValue(percent(s.brightness));
        brightnessRow.setBar(fraction(s.brightness));
        nightRow.setValue(getString(s.night == Dimming.Night.OFF ? R.string.value_off
                : s.night == Dimming.Night.ON ? R.string.value_on : R.string.value_scheduled));
        nightRow.setDetail(getString(s.night == Dimming.Night.SCHEDULED
                ? R.string.night_scheduled_detail
                : s.night == Dimming.Night.ON ? R.string.night_on_detail : R.string.night_off_detail));
        nightBrightnessRow.setValue(percent(s.nightBrightness));
        nightBrightnessRow.setBar(fraction(s.nightBrightness));
        warmthRow.setValue(percent(s.warmth));
        warmthRow.setBar(s.warmth / 100f);
        startRow.setValue(Dimming.clock(s.nightStart, h24));
        endRow.setValue(Dimming.clock(s.nightEnd, h24));
        boolean scheduled = s.night == Dimming.Night.SCHEDULED;
        startRow.setAlpha(scheduled ? 1f : 0.5f);
        endRow.setAlpha(scheduled ? 1f : 0.5f);

        if (tvAvailable && tvRow != null) {
            tvRow.setValue(getString(s.tvPicture ? R.string.value_on_feminine : R.string.value_off_feminine));
            tvBacklightRow.setValue(percent(s.tvNight.backlight));
            tvBacklightRow.setBar(s.tvNight.backlight / 100f);
            tvContrastRow.setValue(percent(s.tvNight.contrast));
            tvContrastRow.setBar(s.tvNight.contrast / 100f);
            tvBrightnessRow.setValue(percent(s.tvNight.brightness));
            tvBrightnessRow.setBar(s.tvNight.brightness / 100f);
            tvDynamicRow.setValue(getString(s.tvNight.dynamicBacklight
                    ? R.string.value_on_feminine : R.string.value_off_feminine));
            float a = s.tvPicture ? 1f : 0.5f;
            tvBacklightRow.setAlpha(a);
            tvContrastRow.setAlpha(a);
            tvBrightnessRow.setAlpha(a);
            tvDynamicRow.setAlpha(a);
        }

        Dimming.Level l = Dimming.level(s, minute);
        String text;
        if (!s.on) text = getString(R.string.status_off);
        else if (permissionRow != null) text = getString(R.string.status_no_permission);
        else if (l.night) text = scheduled
                ? getString(R.string.status_night_until, l.brightness, l.warmth, Dimming.clock(s.nightEnd, h24))
                : getString(R.string.status_night, l.brightness, l.warmth);
        else text = scheduled && s.nightStart != s.nightEnd
                ? getString(R.string.status_day_night_from, l.brightness, Dimming.clock(s.nightStart, h24))
                : getString(R.string.status_day, l.brightness);
        status.setText(text);
    }

    private void askPermission() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException | SecurityException e) {
            // Many TVs hide this setting; the ADB shell can still grant it.
            permissionRow.setDetail(getString(R.string.permission_adb, getPackageName()));
        }
    }

    private String percent(int value) {
        return getString(R.string.value_percent, value);
    }

    private static float fraction(int brightness) {
        return (brightness - Dimming.MIN_BRIGHTNESS) / (float) (Dimming.MAX_BRIGHTNESS - Dimming.MIN_BRIGHTNESS);
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

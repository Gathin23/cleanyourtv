package io.github.abhaymhatre.marathipanchang;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** The Warli screen as an app: Left and Right change the day, OK opens the menu. */
public final class PanchangActivity extends Activity {
    static final String PREFS = "panchang";
    static final String KEY_CITY = "city";
    private static final int REQUEST_MONTH = 1;
    /** With the screensaver over this screen, Back would land here first: close, so it lands on Home. */
    private final BroadcastReceiver dreaming = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { finishAndRemoveTask(); }
    };
    private WarliView view;
    private boolean preview;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        registerReceiver(dreaming, new IntentFilter(Intent.ACTION_DREAMING_STARTED));
        String moment = getIntent().getStringExtra("preview");
        if (moment != null) {
            City city = Marathi.defaultCity();
            try {
                view = new WarliView(this, city, LocalDateTime.parse(moment).atZone(city.zone));
                preview = true;
            } catch (DateTimeParseException ignored) { /* Open normally. */ }
        }
        if (view == null) {
            view = new WarliView(this, City.cityNamed(prefs().getString(KEY_CITY, Marathi.defaultCity().name)), null);
            view.showHint();
        }
        setContentView(view);
    }

    private SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    private void openMenu() {
        // Google TV has no screensaver picker for other apps' dreams: offer it only where one exists.
        Intent dreams = new Intent(Settings.ACTION_DREAM_SETTINGS);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(getString(R.string.today));
        actions.add(() -> view.showDay(0));
        labels.add(getString(R.string.month));
        actions.add(this::openMonth);
        labels.add(getString(R.string.city));
        actions.add(this::chooseCity);
        if (dreams.resolveActivity(getPackageManager()) != null) {
            labels.add(getString(R.string.screensaver));
            actions.add(() -> {
                try { startActivity(dreams); }
                catch (ActivityNotFoundException | SecurityException e) {
                    Toast.makeText(this, R.string.screensaver_missing, Toast.LENGTH_LONG).show();
                }
            });
        }
        new AlertDialog.Builder(this)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .show();
    }

    private void openMonth() {
        startActivityForResult(new Intent(this, MonthActivity.class)
                .putExtra(MonthActivity.EXTRA_CITY, view.city().name)
                .putExtra(MonthActivity.EXTRA_DATE, view.date().toString()), REQUEST_MONTH);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQUEST_MONTH && result == RESULT_OK && data != null) {
            LocalDate day = LocalDate.parse(data.getStringExtra(MonthActivity.EXTRA_DATE));
            view.showDay((int) ChronoUnit.DAYS.between(LocalDate.now(view.city().zone), day));
        }
    }

    private void chooseCity() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.city)
                .setSingleChoiceItems(Marathi.CITY, City.indexOf(view.city().name), (dialog, which) -> {
                    view.setCity(City.ALL[which]);
                    prefs().edit().putString(KEY_CITY, City.ALL[which].name).apply();
                    dialog.dismiss();
                })
                .show();
    }

    @Override public boolean onKeyDown(int code, KeyEvent event) {
        if (preview) return super.onKeyDown(code, event);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_PAGE_UP: case KeyEvent.KEYCODE_MEDIA_REWIND:
                view.showDay(view.day() - 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_PAGE_DOWN: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                view.showDay(view.day() + 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: case KeyEvent.KEYCODE_MENU:
                if (event.getRepeatCount() == 0) openMenu();
                return true;
            default:
                return super.onKeyDown(code, event);
        }
    }

    @Override protected void onResume() { super.onResume(); view.start(); }
    @Override protected void onPause() { view.stop(); super.onPause(); }
    @Override protected void onDestroy() { unregisterReceiver(dreaming); super.onDestroy(); }
}

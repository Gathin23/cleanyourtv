package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The panel the remote's Settings button opens when {@code settings_key_panel} is on (HomeKeyService):
 * a few glass rows under the Settings pill, over Home or whatever app is playing. Translucent and in a
 * task of its own, so the app behind keeps running and Back returns to it. Pressing Settings again
 * closes the panel.
 */
public final class QuickSettingsActivity extends Activity {
    private static final int DISPLAY = 0, SOUND = 1, BLUETOOTH = 2, APPS = 3, APPS_HINT = 4;
    static final String SOUND_BLUETOOTH = "settings_sound_bluetooth";

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quick_settings);
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            View panel = findViewById(R.id.panel);
            android.widget.FrameLayout.LayoutParams position =
                    (android.widget.FrameLayout.LayoutParams) panel.getLayoutParams();
            position.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            int inset = position.getMarginEnd();
            position.setMarginEnd(0);
            position.setMargins(inset, position.topMargin, 0, position.bottomMargin);
            panel.setLayoutParams(position);
        }
        findViewById(R.id.scrim).setOnClickListener(v -> finish());
        LinearLayout rows = findViewById(R.id.rows);
        // Group the panel-only labels to save a resource table entry per label per language.
        // Network is also used outside this panel and stays a separate resource.
        String[] labels = getString(R.string.quick_labels).split("\n");
        boolean extra = getIntent().getBooleanExtra(SOUND_BLUETOOTH, false);
        addRow(rows, R.drawable.ic_settings, getString(R.string.tv_settings), null,
                SystemSettings.intent(this, Settings.ACTION_SETTINGS));
        addRow(rows, R.drawable.ic_picture, labels[DISPLAY], null, SystemSettings.displayIntent(this));
        if (extra) addShortcut(rows, R.drawable.ic_sound, labels[SOUND],
                "com.android.tv.action.VIEW_SOUND_SETTINGS", Settings.ACTION_SOUND_SETTINGS);
        addRow(rows, R.drawable.ic_wifi, getString(R.string.quick_network), null,
                SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS));
        if (extra) addShortcut(rows, R.drawable.ic_bluetooth, labels[BLUETOOTH],
                "com.android.tv.settings.CONNECTED_DEVICES", Settings.ACTION_BLUETOOTH_SETTINGS);
        addRow(rows, R.drawable.ic_apps, labels[APPS], labels[APPS_HINT],
                SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        // Through Home, so it rebuilds with the new choices when Launcher settings closes.
        addRow(rows, R.drawable.ic_home_settings, getString(R.string.launcher_settings), null,
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));
        // Keep the panel above the dock, even with both shortcuts. Leave the shared Inputs layout alone.
        if (rows.getChildCount() == 7) {
            int height = Math.round(36 * getResources().getDisplayMetrics().density);
            for (int i = 0; i < rows.getChildCount(); i++) rows.getChildAt(i).getLayoutParams().height = height;
        }
        rows.getChildAt(0).requestFocus();
    }

    private void addShortcut(LinearLayout rows, int icon, String title, String tvAction, String standardAction) {
        Intent target = SystemSettings.shortcut(this, tvAction, standardAction);
        if (target != null) addRow(rows, icon, title, null, target);
    }

    /** Settings pressed again while the panel is up. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    /** Anything else taking the screen (Home, an app, a screensaver) closes the panel. */
    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    private void addRow(LinearLayout rows, int icon, String title, String status, Intent target) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        row.findViewById(R.id.dot).setVisibility(View.GONE);
        TextView hint = row.findViewById(R.id.status);
        if (status != null) hint.setText(status);
        else hint.setVisibility(View.GONE);
        row.setOnClickListener(v -> {
            try {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
            }
            finish();
        });
        rows.addView(row);
    }
}

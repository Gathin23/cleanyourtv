package com.gathin.hindipanchang;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen TV Activity for Hindi Panchang (विक्रम संवत).
 * Handles:
 * - Back navigation from Detail Views back to the Centered Calendar Home View
 * - Offline City Picker Dialog (India Cities, US Cities, Other World Cities, Search, Manual Lat/Lon)
 * - Remote shortcut keys (CH+/CH- for month navigation, MENU/INFO for city picker).
 */
public final class PanchangActivity extends Activity {
    private PanchangPanel panel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        panel = new PanchangPanel(this, false);
        panel.setHostCallbacks(new PanchangPanel.HostCallbacks() {
            @Override public void onPickCityRequested() {
                showCityPickerMenu(false);
            }

            @Override public void onOpenSettingsRequested() {
                showSettingsMenu();
            }
        });
        setContentView(panel);
        if (!LocationStore.hasSavedPlace(this)) {
            panel.post(this::showFirstLaunchCityPrompt);
        }
    }

    private void showFirstLaunchCityPrompt() {
        LocationStore.Place suggested = LocationStore.load(this);
        String langLabel = langName(LocationStore.getLang(this));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.setup_title)
                .setMessage(getString(R.string.setup_message,
                        suggested.timezone, suggested.displayLabel(), langLabel))
                .setPositiveButton(R.string.setup_choose_city, (d, w) -> showCityPickerMenu(false))
                .setNeutralButton(getString(R.string.setup_language, langLabel), (d, w) -> {
                    LocationStore.cycleLang(this);
                    panel.reloadSettings();
                    showFirstLaunchCityPrompt();
                })
                .setNegativeButton(R.string.setup_use_approx, (d, w) -> LocationStore.save(this, suggested))
                .show();
    }

    private String langName(int lang) {
        if (lang == LocationStore.LANG_HINDI) return getString(R.string.lang_hindi);
        if (lang == LocationStore.LANG_ENGLISH) return getString(R.string.lang_english);
        return getString(R.string.lang_both);
    }

    private void showSettingsMenu() {
        showSettingsMenu(0);
    }

    private void showSettingsMenu(int focusRow) {
        List<String> rows = new ArrayList<>();
        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(18 * d);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xF214121A);
        cardBg.setCornerRadius(18f * d);
        cardBg.setStroke(Math.round(1.2f * d), 0x55FFFBEB);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad, pad, pad);
        container.setBackground(cardBg);

        TextView titleView = new TextView(this);
        titleView.setText(R.string.settings_title);
        titleView.setTextColor(0xFFFDE68A);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setPadding(Math.round(8 * d), 0, Math.round(8 * d), Math.round(10 * d));
        container.addView(titleView);

        final float[] curScale = {LocationStore.textScaleForLevel(LocationStore.getTextSizeLevel(this))};
        Runnable refreshRows = () -> {
            LocationStore.Place cur = LocationStore.load(this);
            String langLabel = langName(LocationStore.getLang(this));
            int tLvl = LocationStore.getTextSizeLevel(this);
            curScale[0] = LocationStore.textScaleForLevel(tLvl);
            titleView.setTextSize(19f * curScale[0]);
            String[] sizeNames = getResources().getStringArray(R.array.size_names);
            String sizeLabel = getString(R.string.size_level, tLvl + 1, sizeNames[tLvl]);
            String bgLabel = LocationStore.getBackdropStyle(this) == LocationStore.BACKDROP_PUNCHY
                    ? getString(R.string.bg_punchy)
                    : getString(R.string.bg_art);
            rows.clear();
            rows.add(getString(R.string.row_city, cur.name, cur.timezone));
            rows.add(getString(R.string.row_language, langLabel));
            rows.add(getString(R.string.row_text_size, sizeLabel));
            rows.add(getString(R.string.row_background, bgLabel));
        };
        refreshRows.run();

        ListView lv = new ListView(this);
        lv.setSelector(new ColorDrawable(0x44F59E0B));
        lv.setDivider(new ColorDrawable(0x28FFFBEB));
        lv.setDividerHeight(Math.max(1, Math.round(d)));
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(0xFFFFFBF2);
                tv.setTextSize(16f * curScale[0]);
                tv.setPadding(Math.round(12 * d), Math.round(10 * d), Math.round(12 * d), Math.round(10 * d));
                return tv;
            }
        };
        lv.setAdapter(adapter);
        container.addView(lv);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(container)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        lv.setOnItemClickListener((parent, view, which, id) -> {
            if (which == 0) {
                dialog.dismiss();
                showCityPickerMenu(true);
            } else if (which == 1) {
                LocationStore.cycleLang(this);
                panel.reloadSettings();
                refreshRows.run();
                adapter.notifyDataSetChanged();
                lv.setSelection(1);
            } else if (which == 2) {
                LocationStore.cycleTextSizeLevel(this);
                panel.reloadSettings();
                refreshRows.run();
                adapter.notifyDataSetChanged();
                lv.setSelection(2);
            } else if (which == 3) {
                LocationStore.toggleBackdropStyle(this);
                panel.reloadSettings();
                refreshRows.run();
                adapter.notifyDataSetChanged();
                lv.setSelection(3);
            }
        });

        dialog.show();
        lv.post(() -> {
            lv.requestFocus();
            lv.setSelection(focusRow);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        panel.start();
    }

    @Override
    protected void onStop() {
        panel.stop();
        super.onStop();
    }

    @Override
    public void onBackPressed() {
        if (panel != null && panel.handleBackPress()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (panel != null && panel.handleBackPress()) {
                return true;
            }
        } else if (keyCode == KeyEvent.KEYCODE_CHANNEL_UP || keyCode == KeyEvent.KEYCODE_PAGE_UP) {
            panel.shiftMonth(1);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN || keyCode == KeyEvent.KEYCODE_PAGE_DOWN) {
            panel.shiftMonth(-1);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            showSettingsMenu();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showCityPickerMenu(boolean returnToSettings) {
        CharSequence[] categories = new CharSequence[]{
                getString(R.string.cat_india, LocationStore.INDIA_PRESETS.length),
                getString(R.string.cat_us, LocationStore.US_PRESETS.length),
                getString(R.string.cat_world),
                getString(R.string.cat_search),
                getString(R.string.cat_custom)
        };

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.city_picker_title)
                .setItems(categories, (d, which) -> {
                    if (which == 0) {
                        showPlaceList(getString(R.string.list_india), LocationStore.INDIA_PRESETS, returnToSettings);
                    } else if (which == 1) {
                        showPlaceList(getString(R.string.list_us), LocationStore.US_PRESETS, returnToSettings);
                    } else if (which == 2) {
                        showPlaceList(getString(R.string.list_world), LocationStore.OTHER_PRESETS, returnToSettings);
                    } else if (which == 3) {
                        showSearchCityInput(returnToSettings);
                    } else {
                        showManualCoordinatesInput(returnToSettings);
                    }
                })
                .setOnCancelListener(d -> { if (returnToSettings) showSettingsMenu(); })
                .show();
    }

    private void showPlaceList(String title, LocationStore.Place[] places, boolean returnToSettings) {
        CharSequence[] items = new CharSequence[places.length];
        for (int i = 0; i < places.length; i++) {
            items[i] = "📍 " + places[i].name + " — " + places[i].detail;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title)
                .setItems(items, (d, which) -> {
                    LocationStore.Place chosen = places[which];
                    LocationStore.save(this, chosen);
                    panel.updatePlace(chosen);
                    Toast.makeText(this, getString(R.string.location_set, chosen.displayLabel()), Toast.LENGTH_SHORT).show();
                    if (returnToSettings) showSettingsMenu();
                })
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .show();
    }

    private void showSearchCityInput(boolean returnToSettings) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.search_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.search_title)
                .setView(box)
                .setPositiveButton(R.string.search_button, (d, w) -> runOfflineCitySearch(input.getText().toString(), returnToSettings))
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .create();

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEARCH) return false;
            dialog.dismiss();
            runOfflineCitySearch(input.getText().toString(), returnToSettings);
            return true;
        });
        dialog.show();
        input.requestFocus();
    }

    private void runOfflineCitySearch(String query, boolean returnToSettings) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            showCityPickerMenu(returnToSettings);
            return;
        }
        List<LocationStore.Place> results = LocationStore.searchOffline(q);
        if (results.isEmpty()) {
            Toast.makeText(this, getString(R.string.search_none, q), Toast.LENGTH_LONG).show();
            showCityPickerMenu(returnToSettings);
            return;
        }
        CharSequence[] rows = new CharSequence[results.size()];
        for (int i = 0; i < rows.length; i++) {
            LocationStore.Place p = results.get(i);
            rows[i] = p.displayLabel() + " (" + p.timezone + ")";
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.match_title)
                .setItems(rows, (d, which) -> {
                    LocationStore.Place p = results.get(which);
                    LocationStore.save(this, p);
                    panel.updatePlace(p);
                    Toast.makeText(this, getString(R.string.location_set, p.displayLabel()), Toast.LENGTH_SHORT).show();
                    if (returnToSettings) showSettingsMenu();
                })
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .show();
    }

    private void showManualCoordinatesInput(boolean returnToSettings) {
        LocationStore.Place current = LocationStore.load(this);

        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setHint(R.string.custom_name_hint);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        EditText latInput = new EditText(this);
        latInput.setSingleLine(true);
        latInput.setHint(R.string.lat_hint);
        latInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        latInput.setText(String.format(Locale.US, "%.4f", current.latitude));

        EditText lonInput = new EditText(this);
        lonInput.setSingleLine(true);
        lonInput.setHint(R.string.lon_hint);
        lonInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        lonInput.setText(String.format(Locale.US, "%.4f", current.longitude));

        final String[] selectedTz = { current.timezone != null && !current.timezone.isEmpty()
                ? current.timezone : ZoneId.systemDefault().getId() };
        Button tzBtn = new Button(this);
        tzBtn.setAllCaps(false);
        tzBtn.setText(getString(R.string.timezone_button, selectedTz[0]));
        tzBtn.setOnClickListener(v -> showTimezoneRegionPicker(tzId -> {
            selectedTz[0] = tzId;
            tzBtn.setText(getString(R.string.timezone_button, tzId));
        }));

        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        box.addView(nameInput, lp);
        box.addView(latInput, lp);
        box.addView(lonInput, lp);
        box.addView(tzBtn, lp);

        AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.custom_title)
                .setView(box)
                .setPositiveButton(R.string.custom_save, null)
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double lat;
            double lon;
            try {
                lat = Double.parseDouble(latInput.getText().toString().trim());
                lon = Double.parseDouble(lonInput.getText().toString().trim());
            } catch (NumberFormatException e) {
                Toast.makeText(this, R.string.bad_number, Toast.LENGTH_LONG).show();
                return;
            }
            if (Double.isNaN(lat) || Double.isNaN(lon)
                    || lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
                Toast.makeText(this, R.string.out_of_range, Toast.LENGTH_LONG).show();
                return;
            }
            String customName = nameInput.getText().toString().trim();
            if (customName.isEmpty()) {
                customName = String.format(Locale.US, "%.2f°, %.2f°", lat, lon);
            }
            String tz = selectedTz[0];
            LocationStore.Place custom = new LocationStore.Place(
                    customName,
                    String.format(Locale.US, "%.4f, %.4f", lat, lon),
                    lat,
                    lon,
                    tz
            );
            LocationStore.save(this, custom);
            panel.updatePlace(custom);
            Toast.makeText(this, getString(R.string.location_set, custom.displayLabel()), Toast.LENGTH_SHORT).show();
            dlg.dismiss();
            if (returnToSettings) showSettingsMenu();
        });
        nameInput.requestFocus();
    }

    private interface TzSelectedCallback {
        void onSelected(String tzId);
    }

    private void showTimezoneRegionPicker(TzSelectedCallback onSelected) {
        List<String> regions = LocationStore.timezoneRegions();
        CharSequence[] items = new CharSequence[regions.size() + 1];
        items[0] = getString(R.string.tz_search_all);
        for (int i = 0; i < regions.size(); i++) {
            items[i + 1] = "🌍 " + regions.get(i);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.tz_region_title)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        showTimezoneSearchInput(onSelected);
                    } else {
                        String region = regions.get(which - 1);
                        List<String> zones = LocationStore.timezonesInRegion(region);
                        showTimezoneListDialog(region, zones, onSelected);
                    }
                })
                .show();
    }

    private void showTimezoneSearchInput(TzSelectedCallback onSelected) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.tz_search_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT);

        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.tz_search_title)
                .setView(box)
                .setPositiveButton(R.string.tz_search_button, (d, w) -> {
                    List<String> matches = LocationStore.searchTimezones(input.getText().toString());
                    if (matches.isEmpty()) {
                        Toast.makeText(this, R.string.tz_none, Toast.LENGTH_SHORT).show();
                        showTimezoneRegionPicker(onSelected);
                    } else {
                        showTimezoneListDialog(getString(R.string.tz_results), matches, onSelected);
                    }
                })
                .setOnCancelListener(d -> showTimezoneRegionPicker(onSelected))
                .show();
        input.requestFocus();
    }

    private void showTimezoneListDialog(String title, List<String> zones, TzSelectedCallback onSelected) {
        CharSequence[] items = zones.toArray(new CharSequence[0]);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("🌐 " + title)
                .setItems(items, (d, which) -> onSelected.onSelected(zones.get(which)))
                .setOnCancelListener(d -> showTimezoneRegionPicker(onSelected))
                .show();
    }
}

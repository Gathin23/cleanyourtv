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
                .setTitle("स्वागत है · Setup Location & Language")
                .setMessage("Sunrise, Sunset, and Muhurat timings depend on your exact city and timezone.\n\n"
                        + "Suggested by timezone (" + suggested.timezone + "):\n"
                        + suggested.displayLabel()
                        + "\nLanguage: " + langLabel)
                .setPositiveButton("शहर चुनें (Choose City)", (d, w) -> showCityPickerMenu(false))
                .setNeutralButton("Language: " + langLabel, (d, w) -> {
                    LocationStore.cycleLang(this);
                    panel.reloadSettings();
                    showFirstLaunchCityPrompt();
                })
                .setNegativeButton("सुझाव रखें (Use Suggestion)", (d, w) -> LocationStore.save(this, suggested))
                .show();
    }

    private static String langName(int lang) {
        if (lang == LocationStore.LANG_HINDI) return "हिन्दी (Hindi)";
        if (lang == LocationStore.LANG_ENGLISH) return "English";
        return "हिन्दी + English";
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
        titleView.setText("Settings · सेटिंग्स");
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
            String[] sizeNames = {"Very Small", "Small", "Medium", "Large", "Extra Large"};
            String sizeLabel = "Level " + (tLvl + 1) + "/5 (" + sizeNames[tLvl] + ")";
            String bgLabel = LocationStore.getBackdropStyle(this) == LocationStore.BACKDROP_PUNCHY
                    ? "Punchy Minimal"
                    : "Sacred Art (12 Pics)";
            rows.clear();
            rows.add("City & Timezone: " + cur.name + " (" + cur.timezone + ")");
            rows.add("Language: " + langLabel);
            rows.add("Text Size: " + sizeLabel);
            rows.add("Background: " + bgLabel);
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
                "🇮🇳 भारत के शहर (India — " + LocationStore.INDIA_PRESETS.length + " Cities)",
                "🇺🇸 अमेरिका के शहर (United States — " + LocationStore.US_PRESETS.length + " Cities)",
                "🌍 अन्य अंतर्राष्ट्रीय शहर (Other World Cities)",
                "🔍 शहर खोजें (Search All Bundled Cities...)",
                "🧭 अन्य स्थान: अक्षांश / देशांतर दर्ज करें (Custom City Label + Lat/Lon...)"
        };

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("शहर / स्थान चुनें (Select City for Accurate Sunrise & Muhurat)")
                .setItems(categories, (d, which) -> {
                    if (which == 0) {
                        showPlaceList("🇮🇳 भारत के शहर (India)", LocationStore.INDIA_PRESETS, returnToSettings);
                    } else if (which == 1) {
                        showPlaceList("🇺🇸 अमेरिका के शहर (United States)", LocationStore.US_PRESETS, returnToSettings);
                    } else if (which == 2) {
                        showPlaceList("🌍 अन्य अंतर्राष्ट्रीय शहर (World)", LocationStore.OTHER_PRESETS, returnToSettings);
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
                    Toast.makeText(this, "स्थान सेट किया गया: " + chosen.displayLabel(), Toast.LENGTH_SHORT).show();
                    if (returnToSettings) showSettingsMenu();
                })
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .show();
    }

    private void showSearchCityInput(boolean returnToSettings) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("शहर या राज्य लिखें (e.g. Varanasi, Chicago, Texas, London)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("🔍 शहर खोजें (Filter Bundled Cities)")
                .setView(box)
                .setPositiveButton("खोजें (Filter)", (d, w) -> runOfflineCitySearch(input.getText().toString(), returnToSettings))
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
            Toast.makeText(this, "सूची में नहीं मिला: " + q + " — अक्षांश/देशांतर का उपयोग करें", Toast.LENGTH_LONG).show();
            showCityPickerMenu(returnToSettings);
            return;
        }
        CharSequence[] rows = new CharSequence[results.size()];
        for (int i = 0; i < rows.length; i++) {
            LocationStore.Place p = results.get(i);
            rows[i] = p.displayLabel() + " (" + p.timezone + ")";
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("शहर चुनें (Select Match)")
                .setItems(rows, (d, which) -> {
                    LocationStore.Place p = results.get(which);
                    LocationStore.save(this, p);
                    panel.updatePlace(p);
                    Toast.makeText(this, "स्थान सेट किया गया: " + p.displayLabel(), Toast.LENGTH_SHORT).show();
                    if (returnToSettings) showSettingsMenu();
                })
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .show();
    }

    private void showManualCoordinatesInput(boolean returnToSettings) {
        LocationStore.Place current = LocationStore.load(this);

        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setHint("शहर / स्थान का नाम (Custom City Label, e.g. My City)");
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        EditText latInput = new EditText(this);
        latInput.setSingleLine(true);
        latInput.setHint("अक्षांश / Latitude (-90 to 90, e.g. 25.3176)");
        latInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        latInput.setText(String.format(Locale.US, "%.4f", current.latitude));

        EditText lonInput = new EditText(this);
        lonInput.setSingleLine(true);
        lonInput.setHint("देशांतर / Longitude (-180 to 180, e.g. 82.9739)");
        lonInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        lonInput.setText(String.format(Locale.US, "%.4f", current.longitude));

        final String[] selectedTz = { current.timezone != null && !current.timezone.isEmpty()
                ? current.timezone : ZoneId.systemDefault().getId() };
        Button tzBtn = new Button(this);
        tzBtn.setAllCaps(false);
        tzBtn.setText("🌐 समय क्षेत्र / Timezone: " + selectedTz[0] + "  (बदलें / Change)");
        tzBtn.setOnClickListener(v -> showTimezoneRegionPicker(tzId -> {
            selectedTz[0] = tzId;
            tzBtn.setText("🌐 समय क्षेत्र / Timezone: " + tzId + "  (बदलें / Change)");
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

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("🧭 अन्य स्थान (Custom City + Lat/Lon + TZ)")
                .setView(box)
                .setPositiveButton("सहेजें (Save)", (d, w) -> {
                    double lat;
                    double lon;
                    try {
                        lat = Double.parseDouble(latInput.getText().toString().trim());
                        lon = Double.parseDouble(lonInput.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "अमान्य संख्या — कृपया सही अक्षांश/देशांतर लिखें", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (Double.isNaN(lat) || Double.isNaN(lon)
                            || lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
                        Toast.makeText(this, "अक्षांश (-90..90) और देशांतर (-180..180) के भीतर होना चाहिए", Toast.LENGTH_LONG).show();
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
                    Toast.makeText(this, "स्थान सेट किया गया: " + custom.displayLabel(), Toast.LENGTH_SHORT).show();
                    if (returnToSettings) showSettingsMenu();
                })
                .setOnCancelListener(d -> showCityPickerMenu(returnToSettings))
                .show();
        nameInput.requestFocus();
    }

    private interface TzSelectedCallback {
        void onSelected(String tzId);
    }

    private void showTimezoneRegionPicker(TzSelectedCallback onSelected) {
        List<String> regions = LocationStore.timezoneRegions();
        CharSequence[] items = new CharSequence[regions.size() + 1];
        items[0] = "🔍 सभी समय क्षेत्र खोजें (Search All Timezones...)";
        for (int i = 0; i < regions.size(); i++) {
            items[i + 1] = "🌍 " + regions.get(i);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("समय क्षेत्र (Select Timezone Region)")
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
        input.setHint("e.g. Kolkata, Tokyo, America/Denver, Europe/Paris");
        input.setInputType(InputType.TYPE_CLASS_TEXT);

        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("🔍 समय क्षेत्र खोजें (Search Timezone)")
                .setView(box)
                .setPositiveButton("खोजें (Search)", (d, w) -> {
                    List<String> matches = LocationStore.searchTimezones(input.getText().toString());
                    if (matches.isEmpty()) {
                        Toast.makeText(this, "कोई समय क्षेत्र नहीं मिला", Toast.LENGTH_SHORT).show();
                        showTimezoneRegionPicker(onSelected);
                    } else {
                        showTimezoneListDialog("Search Results", matches, onSelected);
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

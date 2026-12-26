package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/** Settings entry points. By default the TV maker's own settings screen is preferred over the
 *  AOSP/Android Settings app, since vendor panels expose picture, sound, account and ADB switches
 *  the standard actions do not. The target can be switched in Desktop settings. */
final class SystemSettings {
    private SystemSettings() {}

    static final String TARGET_VENDOR = "vendor";
    static final String TARGET_NATIVE = "native";
    static final String TARGET_PANEL = "panel";
    static final String TARGET_KEY = "settings_target";
    static final String CUSTOM_VENDOR_KEY = "settings_vendor_component";

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }

    /** vendor, native or panel; defaults to settings_prefer_vendor in config.xml. */
    static String target(Context context) {
        String saved = prefs(context).getString(TARGET_KEY, null);
        if (TARGET_VENDOR.equals(saved) || TARGET_NATIVE.equals(saved) || TARGET_PANEL.equals(saved)) {
            return saved;
        }
        return context.getResources().getBoolean(R.bool.settings_prefer_vendor)
                ? TARGET_VENDOR : TARGET_NATIVE;
    }

    static void setTarget(Context context, String target) {
        prefs(context).edit().putString(TARGET_KEY, target).apply();
    }

    static boolean preferVendor(Context context) {
        return !TARGET_NATIVE.equals(target(context));
    }

    static String customVendorComponent(Context context) {
        String value = prefs(context).getString(CUSTOM_VENDOR_KEY, null);
        return value == null ? "" : value.trim();
    }

    static void setCustomVendorComponent(Context context, String component) {
        prefs(context).edit().putString(CUSTOM_VENDOR_KEY, component == null ? "" : component.trim()).apply();
    }

    /** Installed vendor settings components, in priority order: custom entry first, then the
     *  settings_fallback_components array. Used by Desktop settings to show what the TV offers. */
    static List<String> availableVendorComponents(Context context) {
        List<String> found = new ArrayList<>();
        String custom = customVendorComponent(context);
        if (!custom.isEmpty()) {
            ComponentName cn = ComponentName.unflattenFromString(custom);
            if (cn != null && launchable(context, cn)) found.add(cn.flattenToString());
        }
        for (String value : context.getResources().getStringArray(R.array.settings_fallback_components)) {
            ComponentName cn = ComponentName.unflattenFromString(value);
            if (cn != null && launchable(context, cn)) {
                String flat = cn.flattenToString();
                if (!found.contains(flat)) found.add(flat);
            }
        }
        return found;
    }

    static Intent intent(Context context, String action) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(action);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
        // Fire OS resolves the standard actions to a CTS compliance stub that opens nothing;
        // treat it as missing so the vendor fallback runs.
        boolean standardUsable = resolved != null && !resolved.activityInfo.name.contains("CTSDummy");
        // A vendor entry is preferred for the main Settings screen (and whenever the standard action
        // has no usable handler). Sub-actions such as WIFI_SETTINGS still use the standard action first
        // unless the user chose a vendor target explicitly.
        if (preferVendor(context) && (Settings.ACTION_SETTINGS.equals(action) || !standardUsable)) {
            Intent vendor = vendorIntent(context);
            if (vendor != null) return vendor;
        }
        if (standardUsable) return standard;
        Intent vendor = vendorIntent(context);
        if (vendor != null) return vendor;
        // Some firmware ships the AOSP TV settings app with no filter for the standard actions (HY300 Pro+
        // projector, rk3566, Android 14): open its main screen directly. Not a vendor entry, so the Settings
        // menu's "Native settings" row stays as it was.
        Intent aosp = new Intent().setComponent(AOSP_TV_SETTINGS);
        try {
            pm.getPackageInfo(AOSP_TV_SETTINGS.getPackageName(), 0);
            return aosp;
        } catch (PackageManager.NameNotFoundException e) {
            return standard;
        }
    }

    private static final ComponentName AOSP_TV_SETTINGS =
            new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings");

    private static boolean launchable(Context context, ComponentName component) {
        try {
            ActivityInfo info = context.getPackageManager().getActivityInfo(component, 0);
            return info.exported;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** The first installed vendor settings entry: a custom component from Desktop settings, then
     *  settings_fallback_components in order (Xiaomi, LeTV, TCL / FFALCON, Fire OS), or null. */
    static Intent vendorIntent(Context context) {
        String custom = customVendorComponent(context);
        if (!custom.isEmpty()) {
            ComponentName cn = ComponentName.unflattenFromString(custom);
            if (cn != null && launchable(context, cn)) return new Intent().setComponent(cn);
        }
        for (String value : context.getResources().getStringArray(R.array.settings_fallback_components)) {
            ComponentName component = ComponentName.unflattenFromString(value);
            if (component == null) continue;
            // Check the activity, not only its package: two TCL entries share com.tcl.settings.
            if (launchable(context, component)) return new Intent().setComponent(component);
        }
        return null;
    }

    /** The TV's App info page for pkg, or null where the firmware has none (CVTE's settings app, #1202). */
    static Intent appInfo(Context context, String pkg) {
        Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        return context.getPackageManager().resolveActivity(info, PackageManager.MATCH_DEFAULT_ONLY) != null ? info : null;
    }

    /**
     * The TV's display or picture settings. On Xiaomi sets, the AOSP DISPLAY_SETTINGS action resolves to
     * an empty stub in DroidTvSettings; prefer Xiaomi's own PictureActivity where installed.
     */
    static Intent displayIntent(Context context) {
        ComponentName xiaomi = new ComponentName("com.android.tv.settings",
                "com.xiaomi.mitv.settings.picture.PictureActivity");
        if (context.getPackageManager().resolveActivity(new Intent().setComponent(xiaomi), 0) != null) {
            return new Intent().setComponent(xiaomi);
        }
        return intent(context, Settings.ACTION_DISPLAY_SETTINGS);
    }
}

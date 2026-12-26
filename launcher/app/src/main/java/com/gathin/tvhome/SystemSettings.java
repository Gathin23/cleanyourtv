package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;

/** The standard settings intent, or the Xiaomi China vendor settings entry on boxes that ship it
 *  alongside AOSP settings, or, when nothing usable answers the standard action, the first vendor
 *  entry from settings_fallback_components (Xiaomi China, TCL / FFALCON, Fire OS), else the AOSP TV
 *  settings app's main screen where it is installed. */
final class SystemSettings {
    private SystemSettings() {}

    static Intent intent(Context context, String action) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(action);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
        // China-market Xiaomi boxes such as the Box 5 Max (MiTV_AZFU0, Android 14) ship their own
        // TV system settings alongside com.android.tv.settings, and ACTION_SETTINGS resolves to the
        // AOSP one, which lacks the vendor's Network / Picture / Sound / Account pages. Only this
        // Xiaomi China entry overrides AOSP; other vendor entries stay fallback-only so Sony BRAVIA
        // VU3 and TCL / FFALCON sets keep their standard Settings action.
        if (Settings.ACTION_SETTINGS.equals(action) && resolved != null
                && isAospSettings(resolved.activityInfo.packageName)
                && launchable(pm, XIAOMI_SETTINGS)) return new Intent().setComponent(XIAOMI_SETTINGS);
        // Fire OS resolves the standard actions to a CTS compliance stub that opens nothing;
        // treat it as missing so the vendor fallback runs.
        if (resolved != null && !resolved.activityInfo.name.contains("CTSDummy")) return standard;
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

    private static boolean isAospSettings(String pkg) {
        return "com.android.tv.settings".equals(pkg) || "com.android.settings".equals(pkg);
    }

    private static final ComponentName XIAOMI_SETTINGS =
            new ComponentName("com.xiaomi.mitv.settings", "com.xiaomi.mitv.settings.entry.MainActivity");

    private static final ComponentName AOSP_TV_SETTINGS =
            new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings");

    private static boolean launchable(PackageManager pm, ComponentName component) {
        try {
            return pm.getActivityInfo(component, 0).exported;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** The first vendor settings entry from settings_fallback_components whose activity is installed, or null
     *  when none is. China-market firmware keeps pages the AOSP TV settings has no row for -
     *  Xiaomi's Account & Security, where the ADB switch lives - in the vendor's own settings app;
     *  MainActivity's Settings menu offers it as "Native settings" while one is installed. */
    static Intent vendorIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        for (String value : context.getResources().getStringArray(R.array.settings_fallback_components)) {
            ComponentName component = ComponentName.unflattenFromString(value);
            if (component == null) continue;
            // Check the activity, not only its package: two TCL entries share com.tcl.settings.
            if (!launchable(pm, component)) continue;
            return new Intent().setComponent(component);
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
     * an empty stub in DroidTvSettings; prefer Xiaomi's own picture / display-sound activity where installed.
     */
    static Intent displayIntent(Context context) {
        String[] xiaomiActivities = {
                "com.xiaomi.mitv.settings.picture.PictureActivity",
                "com.xiaomi.mitv.settings.entry.DisplaySoundActivity"
        };
        for (String activity : xiaomiActivities) {
            ComponentName xiaomi = new ComponentName("com.xiaomi.mitv.settings", activity);
            if (context.getPackageManager().resolveActivity(new Intent().setComponent(xiaomi), 0) != null) {
                return new Intent().setComponent(xiaomi);
            }
        }
        return intent(context, Settings.ACTION_DISPLAY_SETTINGS);
    }
}

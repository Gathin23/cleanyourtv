package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Persistent Pro settings and runtime state stored in {@link Config#SETTINGS_NAME} so user changes
 * survive {@code Config.syncThemeChoices()} theme updates, mirrored to Device-Protected Storage
 * for Direct-Boot access by {@code ProAlarmReceiver}.
 */
final class ProPrefs {

    static final String DE_PREFS_NAME = "pro_prefs_de";
    static final String DEFAULT_PIN = "2301";
    static final int MIN_MINUTE = 0;
    static final int MAX_MINUTE = 1439;
    static final int UNSET_INT = -1;

    static final String KEY_PIN_LOCK_ENABLED = "pro_pin_lock_enabled";
    static final String KEY_PIN_LOCK_CODE = "pro_pin_lock_code";
    static final String KEY_PIN_LOCK_START_MIN = "pro_pin_lock_start_min";
    static final String KEY_PIN_LOCK_END_MIN = "pro_pin_lock_end_min";
    static final String KEY_AUTO_LAUNCH_ENABLED = "pro_auto_launch_enabled";
    static final String KEY_AUTO_LAUNCH_TIME_MIN = "pro_auto_launch_time_min";
    static final String KEY_AUTO_LAUNCH_PACKAGE = "pro_auto_launch_package";
    static final String KEY_SINGLE_APP_MODE = "pro_single_app_mode";
    static final String KEY_BOOST_PILL = "pro_boost_pill";
    static final String KEY_LOCKED_APPS = "pro_locked_apps";
    static final String KEY_HOTKEYS = "pro_hotkeys_json";
    static final String KEY_PIN_UNLOCKED_WINDOW = "pro_pin_unlocked_window";
    static final String KEY_AUTO_LAUNCH_DONE_DATE = "pro_auto_launch_done_date";
    static final String KEY_SLEEP_UNTIL_MS = "pro_sleep_until_ms";

    /** User-configured Pro overrides cleared when an explicit theme push updates theme_revision. */
    static final String[] THEME_RESET_PREF_KEYS = {
            KEY_PIN_LOCK_ENABLED,
            KEY_PIN_LOCK_CODE,
            KEY_PIN_LOCK_START_MIN,
            KEY_PIN_LOCK_END_MIN,
            KEY_AUTO_LAUNCH_ENABLED,
            KEY_AUTO_LAUNCH_TIME_MIN,
            KEY_AUTO_LAUNCH_PACKAGE,
            KEY_SINGLE_APP_MODE,
            KEY_BOOST_PILL,
            KEY_LOCKED_APPS,
            KEY_HOTKEYS
    };

    private static final String THEME_PREFIX = "theme_";
    private static final String DIRTY_PREFIX = "de_dirty_";

    private ProPrefs() {
    }

    /** Returns {@code userOverride} when non-null, otherwise {@code configValue}. */
    static boolean effectiveBool(Boolean userOverride, boolean configValue) {
        return userOverride != null ? userOverride : configValue;
    }

    /**
     * Returns {@code userOverride} when within {@code [min, max]}, otherwise {@code configValue}
     * clamped to {@code [min, max]}.
     */
    static int effectiveInt(int userOverride, int configValue, int min, int max) {
        if (userOverride >= min && userOverride <= max) return userOverride;
        return Math.max(min, Math.min(max, configValue));
    }

    /**
     * Returns {@code userOverride} when it is a valid 4-digit PIN, else {@code configValue} if
     * valid, else {@link #DEFAULT_PIN}.
     */
    static String effectivePin(String userOverride, String configValue) {
        if (PinLockSchedule.isValidPin(userOverride)) return userOverride;
        if (PinLockSchedule.isValidPin(configValue)) return configValue;
        return DEFAULT_PIN;
    }

    /** Returns trimmed {@code userOverride} when non-blank, else trimmed {@code configValue}. */
    static String effectivePackage(String userOverride, String configValue) {
        if (userOverride != null && !userOverride.trim().isEmpty()) return userOverride.trim();
        return configValue != null ? configValue.trim() : "";
    }

    /** Returns an unmodifiable set of trimmed, non-empty package names preserving order. */
    static Set<String> normalizePackageSet(Collection<String> packages) {
        if (packages == null || packages.isEmpty()) return Collections.emptySet();
        Set<String> out = new LinkedHashSet<>();
        for (String pkg : packages) {
            if (pkg == null) continue;
            String trimmed = pkg.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(out);
    }

    /**
     * Serializes hotkey overrides as newline-separated {@code KEY:target} strings compatible with
     * {@link RemoteKeys#parseAppKeys(Iterable)}. Entries with blank or invalid keys/targets are skipped.
     */
    static String serializeHotkeys(Map<String, String> hotkeys) {
        List<String> entries = hotkeyEntries(hotkeys);
        return entries.isEmpty() ? "" : String.join("\n", entries);
    }

    /**
     * Parses newline-separated {@code KEY:target} hotkey overrides into an unmodifiable ordered map.
     * Supports {@code hold:}, {@code front:}, and {@code scan:} key prefixes and targets containing colons.
     */
    static Map<String, String> deserializeHotkeys(String raw) {
        if (raw == null || raw.trim().isEmpty()) return Collections.emptyMap();
        Map<String, String> out = new LinkedHashMap<>();
        String[] lines = raw.split("\\r?\\n");
        for (String line : lines) {
            String[] parsed = splitHotkeyLine(line);
            if (parsed != null) out.put(parsed[0], parsed[1]);
        }
        return out.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(out);
    }

    /** Converts a hotkey map into an unmodifiable list of {@code KEY:target} entries. */
    static List<String> hotkeyEntries(Map<String, String> hotkeys) {
        if (hotkeys == null || hotkeys.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>(hotkeys.size());
        for (Map.Entry<String, String> entry : hotkeys.entrySet()) {
            String key = cleanLineToken(entry.getKey());
            String target = cleanLineToken(entry.getValue());
            if (isValidHotkeyKey(key) && !target.isEmpty()) out.add(key + ":" + target);
        }
        return out.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(out);
    }

    /** Parses serialized hotkey text directly into {@code KEY:target} entries. */
    static List<String> hotkeyEntries(String raw) {
        return hotkeyEntries(deserializeHotkeys(raw));
    }

    private static String cleanLineToken(String value) {
        if (value == null) return "";
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) return "";
        return value.trim();
    }

    private static int hotkeyPrefixEnd(String text) {
        int idx = 0;
        if (text.startsWith("hold:")) idx = 5;
        else if (text.startsWith("front:")) idx = 6;
        while (idx < text.length() && text.charAt(idx) == ' ') idx++;
        if (text.startsWith("scan:", idx)) {
            idx += 5;
            while (idx < text.length() && text.charAt(idx) == ' ') idx++;
        }
        return idx;
    }

    private static boolean isValidHotkeyKey(String key) {
        if (key.isEmpty() || key.indexOf('\n') >= 0 || key.indexOf('\r') >= 0) return false;
        int prefixEnd = hotkeyPrefixEnd(key);
        return prefixEnd < key.length()
                && key.indexOf(':', prefixEnd) < 0
                && !key.substring(prefixEnd).trim().isEmpty();
    }

    private static String[] splitHotkeyLine(String line) {
        if (line == null) return null;
        String s = line.trim();
        if (s.isEmpty()) return null;
        int idx = hotkeyPrefixEnd(s);
        int colon = s.indexOf(':', idx);
        if (colon <= idx) return null;
        String key = s.substring(0, colon).trim();
        String target = s.substring(colon + 1).trim();
        if (!isValidHotkeyKey(key) || target.isEmpty()) return null;
        return new String[]{key, target};
    }

    /** True once credential-encrypted storage is unlocked and safe to access. */
    static boolean isUserUnlocked(Context ctx) {
        if (ctx == null) return false;
        UserManager users = ctx.getSystemService(UserManager.class);
        return users == null || users.isUserUnlocked();
    }

    private static SharedPreferences cePrefs(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }

    private static SharedPreferences dePrefs(Context ctx) {
        Context deCtx = ctx.createDeviceProtectedStorageContext();
        return deCtx != null ? deCtx.getSharedPreferences(DE_PREFS_NAME, Context.MODE_PRIVATE) : null;
    }

    /**
     * Mirrors theme defaults from {@code config} and any user overrides/runtime state from CE storage
     * into Device-Protected Storage so Direct-Boot components work before user unlock.
     */
    static void syncFromConfig(Context ctx, Config config) {
        if (ctx == null || config == null) return;
        SharedPreferences de = dePrefs(ctx);
        if (de == null) return;
        SharedPreferences ce = isUserUnlocked(ctx) ? cePrefs(ctx) : null;
        if (ce != null) reconcileDirtyState(ce, de);

        String themePin = effectivePin(null, config.pinLockCode);
        int themePinStart = clampMinute(config.pinLockStartMin);
        int themePinEnd = clampMinute(config.pinLockEndMin);
        int themeAutoTime = clampMinute(config.autoLaunchTimeMin);
        String themeAutoPkg = effectivePackage(null, config.autoLaunchPackage);

        SharedPreferences source = ce != null ? ce : de;
        boolean effPinEnabled = effectiveBool(prefBool(source, KEY_PIN_LOCK_ENABLED), config.pinLockEnabled);
        String effPin = effectivePin(prefString(source, KEY_PIN_LOCK_CODE), themePin);
        int effPinStart = effectiveInt(prefInt(source, KEY_PIN_LOCK_START_MIN), themePinStart, MIN_MINUTE, MAX_MINUTE);
        int effPinEnd = effectiveInt(prefInt(source, KEY_PIN_LOCK_END_MIN), themePinEnd, MIN_MINUTE, MAX_MINUTE);
        boolean effAutoEnabled = effectiveBool(prefBool(source, KEY_AUTO_LAUNCH_ENABLED), config.autoLaunchEnabled);
        int effAutoTime = effectiveInt(prefInt(source, KEY_AUTO_LAUNCH_TIME_MIN), themeAutoTime, MIN_MINUTE, MAX_MINUTE);
        String effAutoPkg = effectivePackage(prefString(source, KEY_AUTO_LAUNCH_PACKAGE), themeAutoPkg);
        boolean effSingleApp = effectiveBool(prefBool(source, KEY_SINGLE_APP_MODE), config.singleAppMode);
        boolean effBoostPill = effectiveBool(prefBool(source, KEY_BOOST_PILL), config.boostPill);

        Set<String> locked = normalizePackageSet(source.getStringSet(KEY_LOCKED_APPS, null));
        String hotkeys = serializeHotkeys(deserializeHotkeys(source.getString(KEY_HOTKEYS, "")));
        String unlockedWindow = nonNull(source.getString(KEY_PIN_UNLOCKED_WINDOW, ""));
        String autoDoneDate = nonNull(source.getString(KEY_AUTO_LAUNCH_DONE_DATE, ""));
        long sleepUntil = Math.max(0L, source.getLong(KEY_SLEEP_UNTIL_MS, 0L));

        if (!deMatches(de, config, themePin, themePinStart, themePinEnd, themeAutoTime, themeAutoPkg,
                effPinEnabled, effPin, effPinStart, effPinEnd, effAutoEnabled, effAutoTime, effAutoPkg,
                effSingleApp, effBoostPill, locked, hotkeys, unlockedWindow, autoDoneDate, sleepUntil)) {
            de.edit()
                    .putBoolean(THEME_PREFIX + KEY_PIN_LOCK_ENABLED, config.pinLockEnabled)
                    .putString(THEME_PREFIX + KEY_PIN_LOCK_CODE, themePin)
                    .putInt(THEME_PREFIX + KEY_PIN_LOCK_START_MIN, themePinStart)
                    .putInt(THEME_PREFIX + KEY_PIN_LOCK_END_MIN, themePinEnd)
                    .putBoolean(THEME_PREFIX + KEY_AUTO_LAUNCH_ENABLED, config.autoLaunchEnabled)
                    .putInt(THEME_PREFIX + KEY_AUTO_LAUNCH_TIME_MIN, themeAutoTime)
                    .putString(THEME_PREFIX + KEY_AUTO_LAUNCH_PACKAGE, themeAutoPkg)
                    .putBoolean(THEME_PREFIX + KEY_SINGLE_APP_MODE, config.singleAppMode)
                    .putBoolean(THEME_PREFIX + KEY_BOOST_PILL, config.boostPill)
                    .putBoolean(KEY_PIN_LOCK_ENABLED, effPinEnabled)
                    .putString(KEY_PIN_LOCK_CODE, effPin)
                    .putInt(KEY_PIN_LOCK_START_MIN, effPinStart)
                    .putInt(KEY_PIN_LOCK_END_MIN, effPinEnd)
                    .putBoolean(KEY_AUTO_LAUNCH_ENABLED, effAutoEnabled)
                    .putInt(KEY_AUTO_LAUNCH_TIME_MIN, effAutoTime)
                    .putString(KEY_AUTO_LAUNCH_PACKAGE, effAutoPkg)
                    .putBoolean(KEY_SINGLE_APP_MODE, effSingleApp)
                    .putBoolean(KEY_BOOST_PILL, effBoostPill)
                    .putStringSet(KEY_LOCKED_APPS, new LinkedHashSet<>(locked))
                    .putString(KEY_HOTKEYS, hotkeys)
                    .putString(KEY_PIN_UNLOCKED_WINDOW, unlockedWindow)
                    .putString(KEY_AUTO_LAUNCH_DONE_DATE, autoDoneDate)
                    .putLong(KEY_SLEEP_UNTIL_MS, sleepUntil)
                    .apply();
        }
    }

    private static boolean deMatches(
            SharedPreferences de, Config config, String themePin, int themePinStart, int themePinEnd,
            int themeAutoTime, String themeAutoPkg, boolean effPinEnabled, String effPin, int effPinStart,
            int effPinEnd, boolean effAutoEnabled, int effAutoTime, String effAutoPkg, boolean effSingleApp,
            boolean effBoostPill, Set<String> locked, String hotkeys, String unlockedWindow,
            String autoDoneDate, long sleepUntil) {
        return de.contains(THEME_PREFIX + KEY_PIN_LOCK_ENABLED)
                && de.getBoolean(THEME_PREFIX + KEY_PIN_LOCK_ENABLED, false) == config.pinLockEnabled
                && Objects.equals(de.getString(THEME_PREFIX + KEY_PIN_LOCK_CODE, null), themePin)
                && de.getInt(THEME_PREFIX + KEY_PIN_LOCK_START_MIN, UNSET_INT) == themePinStart
                && de.getInt(THEME_PREFIX + KEY_PIN_LOCK_END_MIN, UNSET_INT) == themePinEnd
                && de.getBoolean(THEME_PREFIX + KEY_AUTO_LAUNCH_ENABLED, false) == config.autoLaunchEnabled
                && de.getInt(THEME_PREFIX + KEY_AUTO_LAUNCH_TIME_MIN, UNSET_INT) == themeAutoTime
                && Objects.equals(de.getString(THEME_PREFIX + KEY_AUTO_LAUNCH_PACKAGE, null), themeAutoPkg)
                && de.getBoolean(THEME_PREFIX + KEY_SINGLE_APP_MODE, true) == config.singleAppMode
                && de.getBoolean(THEME_PREFIX + KEY_BOOST_PILL, true) == config.boostPill
                && de.getBoolean(KEY_PIN_LOCK_ENABLED, false) == effPinEnabled
                && Objects.equals(de.getString(KEY_PIN_LOCK_CODE, null), effPin)
                && de.getInt(KEY_PIN_LOCK_START_MIN, UNSET_INT) == effPinStart
                && de.getInt(KEY_PIN_LOCK_END_MIN, UNSET_INT) == effPinEnd
                && de.getBoolean(KEY_AUTO_LAUNCH_ENABLED, false) == effAutoEnabled
                && de.getInt(KEY_AUTO_LAUNCH_TIME_MIN, UNSET_INT) == effAutoTime
                && Objects.equals(de.getString(KEY_AUTO_LAUNCH_PACKAGE, null), effAutoPkg)
                && de.getBoolean(KEY_SINGLE_APP_MODE, true) == effSingleApp
                && de.getBoolean(KEY_BOOST_PILL, true) == effBoostPill
                && normalizePackageSet(de.getStringSet(KEY_LOCKED_APPS, null)).equals(locked)
                && Objects.equals(de.getString(KEY_HOTKEYS, ""), hotkeys)
                && Objects.equals(de.getString(KEY_PIN_UNLOCKED_WINDOW, ""), unlockedWindow)
                && Objects.equals(de.getString(KEY_AUTO_LAUNCH_DONE_DATE, ""), autoDoneDate)
                && de.getLong(KEY_SLEEP_UNTIL_MS, -1L) == sleepUntil;
    }

    private static void reconcileDirtyState(SharedPreferences ce, SharedPreferences de) {
        boolean dirtyUnlocked = de.getBoolean(DIRTY_PREFIX + KEY_PIN_UNLOCKED_WINDOW, false);
        boolean dirtyAutoDone = de.getBoolean(DIRTY_PREFIX + KEY_AUTO_LAUNCH_DONE_DATE, false);
        boolean dirtySleep = de.getBoolean(DIRTY_PREFIX + KEY_SLEEP_UNTIL_MS, false);
        if (!dirtyUnlocked && !dirtyAutoDone && !dirtySleep) return;

        SharedPreferences.Editor ceEdit = ce.edit();
        SharedPreferences.Editor deEdit = de.edit();
        if (dirtyUnlocked) {
            ceEdit.putString(KEY_PIN_UNLOCKED_WINDOW, nonNull(de.getString(KEY_PIN_UNLOCKED_WINDOW, "")));
            deEdit.remove(DIRTY_PREFIX + KEY_PIN_UNLOCKED_WINDOW);
        }
        if (dirtyAutoDone) {
            ceEdit.putString(KEY_AUTO_LAUNCH_DONE_DATE, nonNull(de.getString(KEY_AUTO_LAUNCH_DONE_DATE, "")));
            deEdit.remove(DIRTY_PREFIX + KEY_AUTO_LAUNCH_DONE_DATE);
        }
        if (dirtySleep) {
            ceEdit.putLong(KEY_SLEEP_UNTIL_MS, Math.max(0L, de.getLong(KEY_SLEEP_UNTIL_MS, 0L)));
            deEdit.remove(DIRTY_PREFIX + KEY_SLEEP_UNTIL_MS);
        }
        ceEdit.commit();
        deEdit.commit();
    }

    static boolean isPinLockEnabled(Context ctx) {
        return readBool(ctx, false, false, KEY_PIN_LOCK_ENABLED, R.bool.pin_lock_enabled);
    }

    static boolean isPinLockEnabled(Context ctx, Config config) {
        return config == null ? isPinLockEnabled(ctx)
                : readBool(ctx, true, config.pinLockEnabled, KEY_PIN_LOCK_ENABLED, R.bool.pin_lock_enabled);
    }

    static String pinLockCode(Context ctx) {
        return readPin(ctx, null);
    }

    static String pinLockCode(Context ctx, Config config) {
        return config == null ? pinLockCode(ctx) : readPin(ctx, config.pinLockCode);
    }

    static int pinLockStartMin(Context ctx) {
        return readInt(ctx, false, 0, KEY_PIN_LOCK_START_MIN, R.integer.pin_lock_start_min);
    }

    static int pinLockStartMin(Context ctx, Config config) {
        return config == null ? pinLockStartMin(ctx)
                : readInt(ctx, true, config.pinLockStartMin, KEY_PIN_LOCK_START_MIN, R.integer.pin_lock_start_min);
    }

    static int pinLockEndMin(Context ctx) {
        return readInt(ctx, false, 0, KEY_PIN_LOCK_END_MIN, R.integer.pin_lock_end_min);
    }

    static int pinLockEndMin(Context ctx, Config config) {
        return config == null ? pinLockEndMin(ctx)
                : readInt(ctx, true, config.pinLockEndMin, KEY_PIN_LOCK_END_MIN, R.integer.pin_lock_end_min);
    }

    static boolean isAutoLaunchEnabled(Context ctx) {
        return readBool(ctx, false, false, KEY_AUTO_LAUNCH_ENABLED, R.bool.auto_launch_enabled);
    }

    static boolean isAutoLaunchEnabled(Context ctx, Config config) {
        return config == null ? isAutoLaunchEnabled(ctx)
                : readBool(ctx, true, config.autoLaunchEnabled, KEY_AUTO_LAUNCH_ENABLED, R.bool.auto_launch_enabled);
    }

    static int autoLaunchTimeMin(Context ctx) {
        return readInt(ctx, false, 0, KEY_AUTO_LAUNCH_TIME_MIN, R.integer.auto_launch_time_min);
    }

    static int autoLaunchTimeMin(Context ctx, Config config) {
        return config == null ? autoLaunchTimeMin(ctx)
                : readInt(ctx, true, config.autoLaunchTimeMin, KEY_AUTO_LAUNCH_TIME_MIN, R.integer.auto_launch_time_min);
    }

    static String autoLaunchPackage(Context ctx) {
        return readPackage(ctx, null, KEY_AUTO_LAUNCH_PACKAGE, R.string.auto_launch_package);
    }

    static String autoLaunchPackage(Context ctx, Config config) {
        return config == null ? autoLaunchPackage(ctx)
                : readPackage(ctx, config.autoLaunchPackage, KEY_AUTO_LAUNCH_PACKAGE, R.string.auto_launch_package);
    }

    static boolean isSingleAppEnabled(Context ctx) {
        return readBool(ctx, false, true, KEY_SINGLE_APP_MODE, R.bool.single_app_mode);
    }

    static boolean isSingleAppEnabled(Context ctx, Config config) {
        return config == null ? isSingleAppEnabled(ctx)
                : readBool(ctx, true, config.singleAppMode, KEY_SINGLE_APP_MODE, R.bool.single_app_mode);
    }

    static boolean isBoostPillEnabled(Context ctx) {
        return readBool(ctx, false, true, KEY_BOOST_PILL, R.bool.boost_pill);
    }

    static boolean isBoostPillEnabled(Context ctx, Config config) {
        return config == null ? isBoostPillEnabled(ctx)
                : readBool(ctx, true, config.boostPill, KEY_BOOST_PILL, R.bool.boost_pill);
    }

    static Set<String> lockedApps(Context ctx) {
        if (ctx == null) return Collections.emptySet();
        SharedPreferences prefs = activePrefs(ctx);
        return prefs == null ? Collections.emptySet()
                : normalizePackageSet(prefs.getStringSet(KEY_LOCKED_APPS, null));
    }

    static Map<String, String> hotkeyMap(Context ctx) {
        if (ctx == null) return Collections.emptyMap();
        SharedPreferences prefs = activePrefs(ctx);
        return prefs == null ? Collections.emptyMap()
                : deserializeHotkeys(prefs.getString(KEY_HOTKEYS, ""));
    }

    static List<String> remoteHotkeyEntries(Context ctx) {
        return hotkeyEntries(hotkeyMap(ctx));
    }

    static String unlockedWindowKey(Context ctx) {
        return readStringState(ctx, KEY_PIN_UNLOCKED_WINDOW);
    }

    static String autoLaunchDoneDate(Context ctx) {
        return readStringState(ctx, KEY_AUTO_LAUNCH_DONE_DATE);
    }

    static long sleepUntilMs(Context ctx) {
        if (ctx == null) return 0L;
        SharedPreferences de = dePrefs(ctx);
        if (de != null && de.getBoolean(DIRTY_PREFIX + KEY_SLEEP_UNTIL_MS, false)) {
            return Math.max(0L, de.getLong(KEY_SLEEP_UNTIL_MS, 0L));
        }
        SharedPreferences prefs = activePrefs(ctx);
        return prefs == null ? 0L : Math.max(0L, prefs.getLong(KEY_SLEEP_UNTIL_MS, 0L));
    }

    static void setPinLockEnabled(Context ctx, boolean enabled) {
        writeUserSetting(ctx, e -> e.putBoolean(KEY_PIN_LOCK_ENABLED, enabled));
    }

    static boolean setPinLockCode(Context ctx, String pin) {
        if (!PinLockSchedule.isValidPin(pin)) return false;
        writeUserSetting(ctx, e -> e.putString(KEY_PIN_LOCK_CODE, pin));
        return true;
    }

    static void setPinLockWindow(Context ctx, int startMin, int endMin) {
        int s = clampMinute(startMin);
        int eMin = clampMinute(endMin);
        writeUserSetting(ctx, e -> e.putInt(KEY_PIN_LOCK_START_MIN, s).putInt(KEY_PIN_LOCK_END_MIN, eMin));
    }

    static void setAutoLaunchEnabled(Context ctx, boolean enabled) {
        writeUserSetting(ctx, e -> e.putBoolean(KEY_AUTO_LAUNCH_ENABLED, enabled));
    }

    static void setAutoLaunchTimeMin(Context ctx, int timeMin) {
        int t = clampMinute(timeMin);
        writeUserSetting(ctx, e -> e.putInt(KEY_AUTO_LAUNCH_TIME_MIN, t));
    }

    static void setAutoLaunchPackage(Context ctx, String pkg) {
        String clean = pkg == null ? "" : pkg.trim();
        writeUserSetting(ctx, e -> {
            if (clean.isEmpty()) e.remove(KEY_AUTO_LAUNCH_PACKAGE);
            else e.putString(KEY_AUTO_LAUNCH_PACKAGE, clean);
        });
    }

    static void setSingleAppMode(Context ctx, boolean enabled) {
        writeUserSetting(ctx, e -> e.putBoolean(KEY_SINGLE_APP_MODE, enabled));
    }

    static void setBoostPillEnabled(Context ctx, boolean enabled) {
        writeUserSetting(ctx, e -> e.putBoolean(KEY_BOOST_PILL, enabled));
    }

    static void setLockedApps(Context ctx, Collection<String> packages) {
        Set<String> normalized = normalizePackageSet(packages);
        writeUserSetting(ctx, e -> e.putStringSet(KEY_LOCKED_APPS, new LinkedHashSet<>(normalized)));
    }

    static void setLockedApp(Context ctx, String pkg, boolean locked) {
        String clean = pkg == null ? "" : pkg.trim();
        if (clean.isEmpty()) return;
        Set<String> updated = new LinkedHashSet<>(lockedApps(ctx));
        if (locked) updated.add(clean);
        else updated.remove(clean);
        setLockedApps(ctx, updated);
    }

    static void setHotkeys(Context ctx, Map<String, String> hotkeys) {
        String serialized = serializeHotkeys(hotkeys);
        writeUserSetting(ctx, e -> {
            if (serialized.isEmpty()) e.remove(KEY_HOTKEYS);
            else e.putString(KEY_HOTKEYS, serialized);
        });
    }

    static void setHotkey(Context ctx, String key, String target) {
        String cleanKey = cleanLineToken(key);
        if (!isValidHotkeyKey(cleanKey)) return;
        String cleanTarget = cleanLineToken(target);
        Map<String, String> updated = new LinkedHashMap<>(hotkeyMap(ctx));
        if (cleanTarget.isEmpty()) updated.remove(cleanKey);
        else updated.put(cleanKey, cleanTarget);
        setHotkeys(ctx, updated);
    }

    static void markUnlockedForWindow(Context ctx, String windowKey) {
        String clean = windowKey == null ? "" : windowKey.trim();
        writeRuntimeState(ctx, KEY_PIN_UNLOCKED_WINDOW, e -> e.putString(KEY_PIN_UNLOCKED_WINDOW, clean));
    }

    static void markAutoLaunchDone(Context ctx, String dateKey) {
        String clean = dateKey == null ? "" : dateKey.trim();
        writeRuntimeState(ctx, KEY_AUTO_LAUNCH_DONE_DATE, e -> e.putString(KEY_AUTO_LAUNCH_DONE_DATE, clean));
    }

    static void setSleepUntilMs(Context ctx, long epochMs) {
        long clamped = Math.max(0L, epochMs);
        writeRuntimeState(ctx, KEY_SLEEP_UNTIL_MS, e -> e.putLong(KEY_SLEEP_UNTIL_MS, clamped));
    }

    private static boolean readBool(
            Context ctx, boolean hasConfig, boolean configVal, String key, int resId) {
        if (ctx == null) return configVal;
        SharedPreferences de = dePrefs(ctx);
        boolean fallback = hasConfig ? configVal
                : (de != null && de.contains(THEME_PREFIX + key)
                ? de.getBoolean(THEME_PREFIX + key, false)
                : ctx.getResources().getBoolean(resId));
        SharedPreferences prefs = isUserUnlocked(ctx) ? cePrefs(ctx) : de;
        return effectiveBool(prefBool(prefs, key), fallback);
    }

    private static int readInt(
            Context ctx, boolean hasConfig, int configVal, String key, int resId) {
        if (ctx == null) return clampMinute(configVal);
        SharedPreferences de = dePrefs(ctx);
        int fallback = hasConfig ? configVal
                : (de != null && de.contains(THEME_PREFIX + key)
                ? de.getInt(THEME_PREFIX + key, UNSET_INT)
                : ctx.getResources().getInteger(resId));
        SharedPreferences prefs = isUserUnlocked(ctx) ? cePrefs(ctx) : de;
        return effectiveInt(prefInt(prefs, key), fallback, MIN_MINUTE, MAX_MINUTE);
    }

    private static String readPin(Context ctx, String configPin) {
        if (ctx == null) return effectivePin(null, configPin);
        SharedPreferences de = dePrefs(ctx);
        String fallback = configPin != null ? configPin
                : (de != null && de.contains(THEME_PREFIX + KEY_PIN_LOCK_CODE)
                ? de.getString(THEME_PREFIX + KEY_PIN_LOCK_CODE, DEFAULT_PIN)
                : ctx.getResources().getString(R.string.pin_lock_code).trim());
        SharedPreferences prefs = isUserUnlocked(ctx) ? cePrefs(ctx) : de;
        return effectivePin(prefString(prefs, KEY_PIN_LOCK_CODE), fallback);
    }

    private static String readPackage(Context ctx, String configPkg, String key, int resId) {
        if (ctx == null) return effectivePackage(null, configPkg);
        SharedPreferences de = dePrefs(ctx);
        String fallback = configPkg != null ? configPkg
                : (de != null && de.contains(THEME_PREFIX + key)
                ? de.getString(THEME_PREFIX + key, "")
                : ctx.getResources().getString(resId).trim());
        SharedPreferences prefs = isUserUnlocked(ctx) ? cePrefs(ctx) : de;
        return effectivePackage(prefString(prefs, key), fallback);
    }

    private static String readStringState(Context ctx, String key) {
        if (ctx == null) return "";
        SharedPreferences de = dePrefs(ctx);
        if (de != null && de.getBoolean(DIRTY_PREFIX + key, false)) {
            return nonNull(de.getString(key, ""));
        }
        SharedPreferences prefs = activePrefs(ctx);
        return prefs == null ? "" : nonNull(prefs.getString(key, ""));
    }

    private static SharedPreferences activePrefs(Context ctx) {
        return isUserUnlocked(ctx) ? cePrefs(ctx) : dePrefs(ctx);
    }

    private static void writeUserSetting(Context ctx, Consumer<SharedPreferences.Editor> write) {
        if (ctx == null) return;
        if (isUserUnlocked(ctx)) {
            SharedPreferences ce = cePrefs(ctx);
            SharedPreferences.Editor ceEdit = ce.edit();
            write.accept(ceEdit);
            ceEdit.putLong(Config.SETTINGS_REVISION_KEY,
                    ce.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L).commit();
        }
        SharedPreferences de = dePrefs(ctx);
        if (de != null) {
            SharedPreferences.Editor deEdit = de.edit();
            write.accept(deEdit);
            deEdit.commit();
        }
    }

    private static void writeRuntimeState(
            Context ctx, String key, Consumer<SharedPreferences.Editor> write) {
        if (ctx == null) return;
        boolean unlocked = isUserUnlocked(ctx);
        if (unlocked) {
            SharedPreferences.Editor ceEdit = cePrefs(ctx).edit();
            write.accept(ceEdit);
            ceEdit.commit();
        }
        SharedPreferences de = dePrefs(ctx);
        if (de != null) {
            SharedPreferences.Editor deEdit = de.edit();
            write.accept(deEdit);
            if (unlocked) deEdit.remove(DIRTY_PREFIX + key);
            else deEdit.putBoolean(DIRTY_PREFIX + key, true);
            deEdit.commit();
        }
    }

    private static Boolean prefBool(SharedPreferences prefs, String key) {
        return prefs != null && prefs.contains(key) ? Boolean.valueOf(prefs.getBoolean(key, false)) : null;
    }

    private static int prefInt(SharedPreferences prefs, String key) {
        return prefs != null && prefs.contains(key) ? prefs.getInt(key, UNSET_INT) : UNSET_INT;
    }

    private static String prefString(SharedPreferences prefs, String key) {
        return prefs != null && prefs.contains(key) ? prefs.getString(key, null) : null;
    }

    private static int clampMinute(int min) {
        return Math.max(MIN_MINUTE, Math.min(MAX_MINUTE, min));
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }
}

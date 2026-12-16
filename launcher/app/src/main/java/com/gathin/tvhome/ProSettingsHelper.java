package com.gathin.tvhome;

import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure formatting, parsing, sorting, and validation helpers for {@link LauncherSettingsActivity}.
 */
final class ProSettingsHelper {

    static final int MINUTES_PER_DAY = 1440;
    static final String MYTV_PACKAGE = "vn.mytvnet.b2cott";

    static final String[] COLOR_HOTKEY_KEYS = {
            "KEYCODE_PROG_RED",
            "KEYCODE_PROG_GREEN",
            "KEYCODE_PROG_YELLOW",
            "KEYCODE_PROG_BLUE"
    };

    static final String[] TCL_REMOTE_KEYS = {
            "4062",
            "4168",
            "4020",
            "4065",
            "4159",
            "4103"
    };

    static final String[] QUICK_HOTKEY_ACTIONS = {
            "boost",
            "com.gathin.tvhome/.QuickSettingsActivity",
            "sleep",
            "home",
            "screensaver",
            "settings",
            "ignore"
    };

    static final String[] HOTKEY_TARGETS = {
            "vn.mytvnet.b2cott",
            "com.antigem.ch.htv7",
            "com.antigem.ch.thvl1",
            "com.google.android.youtube.tv",
            "com.tcl.browser",
            "net.fptplay.ottbox",
            "com.netflix.ninja",
            "boost",
            "sleep",
            "home",
            ""
    };

    enum PinChangeError {
        NONE,
        INVALID_CURRENT,
        INVALID_NEW,
        MISMATCH
    }

    static final class AppOption {
        final String label;
        final String packageName;

        AppOption(String label, String packageName) {
            this.label = label == null ? "" : label;
            this.packageName = packageName == null ? "" : packageName;
        }
    }

    private ProSettingsHelper() {
    }

    static int clampMinuteOfDay(int minuteOfDay) {
        return Math.max(0, Math.min(MINUTES_PER_DAY - 1, minuteOfDay));
    }

    static String formatTimeOfDay(int minuteOfDay) {
        int clamped = clampMinuteOfDay(minuteOfDay);
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60);
    }

    static String formatTimeWindow(int startMin, int endMin) {
        return formatTimeOfDay(startMin) + " - " + formatTimeOfDay(endMin);
    }

    static int stepHour(int minuteOfDay, int deltaHours) {
        int clamped = clampMinuteOfDay(minuteOfDay);
        int hour = Math.floorMod((clamped / 60) + deltaHours, 24);
        int minute = clamped % 60;
        return hour * 60 + minute;
    }

    static int stepMinute(int minuteOfDay, int deltaMinutes) {
        int clamped = clampMinuteOfDay(minuteOfDay);
        int hour = clamped / 60;
        int minute = Math.floorMod((clamped % 60) + deltaMinutes, 60);
        return hour * 60 + minute;
    }

    static PinChangeError validatePinChange(
            String expectedCurrentPin,
            String enteredCurrentPin,
            String newPin,
            String confirmPin) {
        if (!PinLockSchedule.verifyPin(expectedCurrentPin, enteredCurrentPin)) {
            return PinChangeError.INVALID_CURRENT;
        }
        if (!PinLockSchedule.isValidPin(newPin)) {
            return PinChangeError.INVALID_NEW;
        }
        if (!newPin.equals(confirmPin)) {
            return PinChangeError.MISMATCH;
        }
        return PinChangeError.NONE;
    }

    static boolean requiresSettingsPin(boolean pinLockEnabled, Set<String> lockedApps) {
        return pinLockEnabled || (lockedApps != null && !lockedApps.isEmpty());
    }

    /**
     * Deduplicates {@code raw} by package name, excludes {@code selfPackage}, sorts case-insensitively
     * by label (tie-breaking on package name), and moves {@code preferredPackage} first when present.
     */
    static List<AppOption> sortAppOptions(
            List<AppOption> raw, String selfPackage, String preferredPackage) {
        if (raw == null || raw.isEmpty()) return Collections.emptyList();
        Map<String, AppOption> deduped = new LinkedHashMap<>();
        String self = selfPackage == null ? "" : selfPackage.trim();
        for (AppOption option : raw) {
            if (option == null) continue;
            String pkg = option.packageName.trim();
            if (pkg.isEmpty() || pkg.equals(self) || deduped.containsKey(pkg)) continue;
            String label = option.label.trim().isEmpty() ? pkg : option.label.trim();
            deduped.put(pkg, new AppOption(label, pkg));
        }
        if (deduped.isEmpty()) return Collections.emptyList();
        String preferred = preferredPackage == null ? "" : preferredPackage.trim();
        List<AppOption> sorted = new ArrayList<>(deduped.values());
        sorted.sort((a, b) -> {
            boolean aPref = !preferred.isEmpty() && a.packageName.equals(preferred);
            boolean bPref = !preferred.isEmpty() && b.packageName.equals(preferred);
            if (aPref != bPref) return aPref ? -1 : 1;
            int byLabel = a.label.compareToIgnoreCase(b.label);
            return byLabel != 0 ? byLabel : a.packageName.compareTo(b.packageName);
        });
        return Collections.unmodifiableList(sorted);
    }

    /** True when {@code keyCode} may be bound via the interactive remote-key capture dialog. */
    static boolean isCapturableRemoteKey(int keyCode) {
        if (keyCode <= 0) return false;
        switch (keyCode) {
            case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
                return false;
            default:
                return true;
        }
    }

    /** Overload supporting vendor buttons with {@code KEYCODE_UNKNOWN} and a positive {@code scanCode}. */
    static boolean isCapturableRemoteKey(int keyCode, int scanCode) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return scanCode > 0;
        return isCapturableRemoteKey(keyCode);
    }

    /** Formats a captured remote press into a token compatible with {@link RemoteKeys} and {@link ProPrefs}. */
    static String formatCapturedKeyToken(int keyCode, int scanCode) {
        if (!isCapturableRemoteKey(keyCode, scanCode)) return "";
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return "scan:" + scanCode;
        switch (keyCode) {
            case KeyEvent.KEYCODE_PROG_RED: return "KEYCODE_PROG_RED";
            case KeyEvent.KEYCODE_PROG_GREEN: return "KEYCODE_PROG_GREEN";
            case KeyEvent.KEYCODE_PROG_YELLOW: return "KEYCODE_PROG_YELLOW";
            case KeyEvent.KEYCODE_PROG_BLUE: return "KEYCODE_PROG_BLUE";
            default: return Integer.toString(keyCode);
        }
    }

    /** Human-friendly label for hardware, color, numeric, or scan key tokens. */
    static String hotkeyDisplayLabel(String keyToken) {
        if (keyToken == null || keyToken.trim().isEmpty()) return "";
        String k = keyToken.trim();
        String prefix = "";
        if (k.startsWith("hold:")) {
            prefix = "Hold · ";
            k = k.substring("hold:".length()).trim();
        } else if (k.startsWith("front:")) {
            prefix = "Front · ";
            k = k.substring("front:".length()).trim();
        }
        String label;
        switch (k) {
            case "4062": label = "Netflix"; break;
            case "265": label = "Netflix (265)"; break;
            case "191": label = "Netflix (191)"; break;
            case "4168": label = "VTV"; break;
            case "4020": label = "TCL"; break;
            case "297": label = "TCL (297)"; break;
            case "4065": label = "YouTube"; break;
            case "4159": label = "Browser"; break;
            case "4103": label = "FPT Play"; break;
            case "KEYCODE_PROG_RED":
            case "183": label = "Red"; break;
            case "KEYCODE_PROG_GREEN":
            case "184": label = "Green"; break;
            case "KEYCODE_PROG_YELLOW":
            case "185": label = "Yellow"; break;
            case "KEYCODE_PROG_BLUE":
            case "186": label = "Blue"; break;
            default:
                if (k.startsWith("scan:")) {
                    label = "Scan #" + k.substring("scan:".length()).trim();
                } else if (k.chars().allMatch(Character::isDigit)) {
                    label = "Key #" + k;
                } else {
                    label = k;
                }
                break;
        }
        return prefix + label;
    }

    /** Collects deduplicated editable hotkey tokens from config defaults and user overrides. */
    static List<String> collectEditableHotkeyKeys(
            Map<String, String> userHotkeys, List<String> configEntries) {
        Set<String> keys = new LinkedHashSet<>();
        if (configEntries != null) {
            for (String entry : configEntries) {
                String[] parts = splitConfigHotkeyEntry(entry);
                if (parts != null) keys.add(parts[0]);
            }
        }
        if (userHotkeys != null) {
            for (String k : userHotkeys.keySet()) {
                if (k != null && !k.trim().isEmpty()) keys.add(k.trim());
            }
        }
        if (keys.isEmpty()) Collections.addAll(keys, TCL_REMOTE_KEYS);
        return Collections.unmodifiableList(new ArrayList<>(keys));
    }

    /** Resolves the effective target for {@code keyName} across config defaults and user overrides. */
    static String resolveHotkeyTarget(
            String keyName, Map<String, String> userHotkeys, List<String> configEntries) {
        if (keyName == null || keyName.trim().isEmpty()) return "";
        String cleanKey = keyName.trim();
        if (userHotkeys != null) {
            String override = userHotkeys.get(cleanKey);
            if (override != null && !override.trim().isEmpty()) {
                return override.trim();
            }
        }
        if (configEntries != null) {
            String fallback = "";
            for (String entry : configEntries) {
                String[] parts = splitConfigHotkeyEntry(entry);
                if (parts != null && cleanKey.equals(parts[0])) {
                    fallback = parts[1];
                }
            }
            return fallback;
        }
        return "";
    }

    static String heroTargetKey(String pkg, String label) {
        return (pkg == null ? "" : pkg.trim()) + "|" + (label == null ? "" : label);
    }

    static boolean shouldApplyHeroCallback(
            String expectedKey, String currentKey, boolean destroyed, boolean heroShown) {
        return !destroyed && heroShown && expectedKey != null && expectedKey.equals(currentKey);
    }

    private static String[] splitConfigHotkeyEntry(String entry) {
        if (entry == null) return null;
        String s = entry.trim();
        if (s.isEmpty()) return null;
        int idx = 0;
        if (s.startsWith("hold:")) idx = 5;
        else if (s.startsWith("front:")) idx = 6;
        if (s.startsWith("scan:", idx)) idx += 5;
        int colon = s.indexOf(':', idx);
        if (colon <= idx || colon >= s.length() - 1) return null;
        String key = s.substring(0, colon).trim();
        String target = s.substring(colon + 1).trim();
        return key.isEmpty() || target.isEmpty() ? null : new String[]{key, target};
    }
}

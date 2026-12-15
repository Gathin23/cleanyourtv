package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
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

    static final String[] HOTKEY_TARGETS = {
            "vn.mytvnet.b2cott",
            "com.antigem.ch.htv7",
            "com.antigem.ch.thvl1",
            "com.google.android.youtube.tv",
            "com.tcl.browser",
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

    /** Parses {@code H:MM} or {@code HH:MM} into minutes since midnight, or {@code -1} if invalid. */
    static int parseTimeOfDayMinutes(String text) {
        if (text == null) return -1;
        String trimmed = text.trim();
        int colon = trimmed.indexOf(':');
        if (colon <= 0 || colon >= trimmed.length() - 1) return -1;
        String hourStr = trimmed.substring(0, colon);
        String minStr = trimmed.substring(colon + 1);
        if (hourStr.length() > 2 || minStr.length() != 2) return -1;
        int hour = parseAsciiDigits(hourStr);
        int minute = parseAsciiDigits(minStr);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return -1;
        return hour * 60 + minute;
    }

    /** Parses {@code HH:MM - HH:MM} (or hyphen/en-dash variants), rejecting equal start/end times. */
    static int[] parseTimeWindow(String text) {
        if (text == null) return null;
        String trimmed = text.trim();
        int sep = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '-' || c == '–' || c == '—') {
                sep = i;
                break;
            }
        }
        if (sep <= 0 || sep >= trimmed.length() - 1) return null;
        int start = parseTimeOfDayMinutes(trimmed.substring(0, sep));
        int end = parseTimeOfDayMinutes(trimmed.substring(sep + 1));
        if (start < 0 || end < 0 || start == end) return null;
        return new int[]{start, end};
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
                if (entry == null) continue;
                int colon = entry.indexOf(':');
                if (colon <= 0 || colon >= entry.length() - 1) continue;
                String k = entry.substring(0, colon).trim();
                String v = entry.substring(colon + 1).trim();
                if (cleanKey.equals(k) && !v.isEmpty()) {
                    fallback = v;
                }
            }
            return fallback;
        }
        return "";
    }

    private static int parseAsciiDigits(String text) {
        if (text.isEmpty()) return -1;
        int value = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') return -1;
            value = value * 10 + (c - '0');
        }
        return value;
    }
}

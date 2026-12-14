package com.gathin.tvhome;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Pure schedule and PIN evaluation helpers for the daily TV PIN lockout window.
 */
public final class PinLockSchedule {

    private static final int MINUTES_PER_DAY = 1440;
    private static final int PIN_LENGTH = 4;

    private PinLockSchedule() {
    }

    /** Returns {@code true} iff {@code pin} consists of exactly 4 ASCII digits {@code '0'..'9'}. */
    public static boolean isValidPin(String pin) {
        if (pin == null || pin.length() != PIN_LENGTH) return false;
        for (int i = 0; i < PIN_LENGTH; i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** Returns {@code true} iff both PINs are valid 4-digit ASCII PINs and match. */
    public static boolean verifyPin(String expectedPin, String enteredPin) {
        if (!isValidPin(expectedPin) || !isValidPin(enteredPin)) return false;
        int diff = 0;
        for (int i = 0; i < PIN_LENGTH; i++) {
            diff |= expectedPin.charAt(i) ^ enteredPin.charAt(i);
        }
        return diff == 0;
    }

    /**
     * Checks whether {@code nowMin} falls within {@code [startMin, endMin)} after clamping minutes
     * to {@code [0, 1439]}. Returns {@code false} when clamped {@code startMin == endMin}.
     */
    public static boolean isInWindow(int nowMin, int startMin, int endMin) {
        int n = clampMinute(nowMin);
        int s = clampMinute(startMin);
        int e = clampMinute(endMin);
        if (s == e) return false;
        if (s < e) return n >= s && n < e;
        return n >= s || n < e;
    }

    /**
     * Returns the ISO date key identifying the active window occurrence, or {@code null} if outside
     * the window. Post-midnight minutes in a cross-midnight window are keyed to the start date.
     */
    public static String windowKey(LocalDate today, int nowMin, int startMin, int endMin) {
        if (today == null || !isInWindow(nowMin, startMin, endMin)) return null;
        int n = clampMinute(nowMin);
        int s = clampMinute(startMin);
        int e = clampMinute(endMin);
        LocalDate startDate = (s > e && n < e) ? today.minusDays(1) : today;
        return startDate.toString();
    }

    /**
     * Returns {@code true} when lockout is enabled with a valid PIN, {@code nowMin} is inside the
     * active window, and that window occurrence has not already been unlocked.
     */
    public static boolean shouldLock(
            boolean enabled,
            String pin,
            LocalDate today,
            int nowMin,
            int startMin,
            int endMin,
            String unlockedWindowKey) {
        if (!enabled || !isValidPin(pin)) return false;
        String key = windowKey(today, nowMin, startMin, endMin);
        return key != null && !key.equals(unlockedWindowKey);
    }

    /**
     * Returns the epoch milliseconds of the next upcoming start or end transition strictly after
     * {@code now}, or {@code -1L} if {@code now}/{@code zone} is null or clamped {@code startMin == endMin}.
     */
    public static long nextTransitionEpochMs(LocalDateTime now, int startMin, int endMin, ZoneId zone) {
        if (now == null || zone == null) return -1L;
        int s = clampMinute(startMin);
        int e = clampMinute(endMin);
        if (s == e) return -1L;

        long nowMs = now.atZone(zone).toInstant().toEpochMilli();
        LocalDate today = now.toLocalDate();
        long earliest = Long.MAX_VALUE;
        for (int dayOffset = 0; dayOffset <= 1; dayOffset++) {
            LocalDate date = today.plusDays(dayOffset);
            for (int boundaryMin : new int[]{s, e}) {
                long candidate = date.atStartOfDay()
                        .plusMinutes(boundaryMin)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli();
                if (candidate > nowMs && candidate < earliest) {
                    earliest = candidate;
                }
            }
        }
        return earliest == Long.MAX_VALUE ? -1L : earliest;
    }

    private static int clampMinute(int min) {
        return Math.max(0, Math.min(MINUTES_PER_DAY - 1, min));
    }
}

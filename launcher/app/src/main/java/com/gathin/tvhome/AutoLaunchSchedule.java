package com.gathin.tvhome;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Pure schedule and foreground-decision helpers for daily auto-launch (e.g. 20:00 news).
 */
public final class AutoLaunchSchedule {

    /** Decision for how to execute a due auto-launch trigger given the current foreground app. */
    public enum Action {
        SKIP_ALREADY_ACTIVE,
        LAUNCH_IMMEDIATELY,
        SHOW_COUNTDOWN
    }

    private static final int MINUTES_PER_DAY = 1440;
    private static final int CATCH_UP_MINUTES = 5;

    private AutoLaunchSchedule() {
    }

    /**
     * Returns {@code true} when auto-launch is enabled for a non-blank package, has not already
     * been handled for {@code todayKey}, and {@code nowMin} falls inside the same-day catch-up
     * window {@code [targetMin, min(1440, targetMin + 5))}.
     */
    public static boolean isDueNow(
            boolean enabled,
            String pkg,
            int nowMin,
            int targetMin,
            String todayKey,
            String handledDateKey) {
        if (!enabled || pkg == null || pkg.trim().isEmpty()) return false;
        if (todayKey == null || todayKey.trim().isEmpty()) return false;
        if (todayKey.equals(handledDateKey)) return false;
        if (nowMin < 0 || nowMin >= MINUTES_PER_DAY || targetMin < 0 || targetMin >= MINUTES_PER_DAY) {
            return false;
        }
        int endExclusive = Math.min(MINUTES_PER_DAY, targetMin + CATCH_UP_MINUTES);
        return nowMin >= targetMin && nowMin < endExclusive;
    }

    /**
     * Chooses whether to skip, launch immediately, or show a countdown overlay based on what is
     * currently in the foreground.
     */
    public static Action decide(String foregroundPkg, String launcherPkg, String targetPkg) {
        if (targetPkg != null && targetPkg.equals(foregroundPkg)) {
            return Action.SKIP_ALREADY_ACTIVE;
        }
        if (foregroundPkg == null || foregroundPkg.isEmpty()
                || (launcherPkg != null && launcherPkg.equals(foregroundPkg))) {
            return Action.LAUNCH_IMMEDIATELY;
        }
        return Action.SHOW_COUNTDOWN;
    }

    /**
     * Returns the epoch milliseconds of the next trigger strictly after {@code now} at
     * {@code targetMin} (today if still ahead, otherwise tomorrow), or {@code -1L} on null inputs.
     */
    public static long nextTriggerEpochMs(LocalDateTime now, int targetMin, ZoneId zone) {
        if (now == null || zone == null) return -1L;
        int clampedTarget = Math.max(0, Math.min(MINUTES_PER_DAY - 1, targetMin));
        LocalDate today = now.toLocalDate();
        LocalDateTime candidate = today.atStartOfDay().plusMinutes(clampedTarget);
        if (!candidate.isAfter(now)) {
            candidate = today.plusDays(1).atStartOfDay().plusMinutes(clampedTarget);
        }
        return candidate.atZone(zone).toInstant().toEpochMilli();
    }
}

package com.gathin.tvhome;

/**
 * Pure presets and deadline math for the Quick Settings TV sleep timer.
 */
final class SleepTimer {

    static final int[] PRESETS_MIN = {0, 15, 30, 60, 90, 120};
    private static final long MILLIS_PER_MINUTE = 60_000L;

    private SleepTimer() {
    }

    /**
     * Returns the next sleep-timer preset in minutes strictly after {@code currentRemainingMin},
     * starting at {@code 15} when off ({@code <= 0}) and wrapping back to {@code 0} after {@code 120}.
     */
    static int nextPreset(int currentRemainingMin) {
        if (currentRemainingMin <= 0) return PRESETS_MIN[1];
        for (int preset : PRESETS_MIN) {
            if (preset > currentRemainingMin) return preset;
        }
        return PRESETS_MIN[0];
    }

    /**
     * Returns remaining minutes rounded up (minimum {@code 1} while still active), or {@code 0}
     * when {@code deadlineMs <= 0} or already reached by {@code nowMs}.
     */
    static int remainingMinutes(long deadlineMs, long nowMs) {
        if (deadlineMs <= 0L || deadlineMs <= nowMs) return 0;
        long remainingMs = deadlineMs - nowMs;
        long minutes = (remainingMs + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, minutes));
    }

    /** Returns {@code true} when a positive sleep deadline has been reached or passed. */
    static boolean isExpired(long deadlineMs, long nowMs) {
        return deadlineMs > 0L && nowMs >= deadlineMs;
    }

    /** Converts a preset duration in minutes to an epoch-ms deadline, or {@code 0L} when off. */
    static long deadlineForMinutes(int minutes, long nowMs) {
        if (minutes <= 0) return 0L;
        return nowMs + minutes * MILLIS_PER_MINUTE;
    }
}

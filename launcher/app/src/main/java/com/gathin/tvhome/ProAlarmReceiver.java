package com.gathin.tvhome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Direct-Boot-aware receiver that keeps Pro schedule alarms armed across reboots, time/timezone
 * changes, and schedule boundary ticks, notifying {@link HomeKeyService} when bound.
 */
public final class ProAlarmReceiver extends BroadcastReceiver {

    static final String ACTION_SCHEDULE_TICK = "com.gathin.tvhome.ACTION_SCHEDULE_TICK";
    private static final int REQUEST_CODE_TICK = 4101;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (!isHandledAction(action)) return;

        Context app = context.getApplicationContext();
        scheduleAll(app);

        if (HomeKeyService.running != null) {
            new Handler(Looper.getMainLooper()).post(() -> {
                HomeKeyService bound = HomeKeyService.running;
                if (bound != null) bound.evaluateProSchedules();
            });
        }
    }

    private static boolean isHandledAction(String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || ACTION_SCHEDULE_TICK.equals(action);
    }

    /** Returns the earliest positive epoch-ms candidate strictly after {@code nowMs}, or {@code -1L}. */
    static long earliestFutureMs(long nowMs, long... candidates) {
        long earliest = Long.MAX_VALUE;
        if (candidates != null) {
            for (long candidate : candidates) {
                if (candidate > nowMs && candidate < earliest) {
                    earliest = candidate;
                }
            }
        }
        return earliest == Long.MAX_VALUE ? -1L : earliest;
    }

    /** Computes the next upcoming Pro schedule transition in epoch ms, or {@code -1L} when none. */
    static long computeNextScheduleMs(
            boolean pinEnabled, int pinStartMin, int pinEndMin, LocalDateTime now, ZoneId zone) {
        return computeNextScheduleMs(pinEnabled, pinStartMin, pinEndMin, false, 0, "", 0L, now, zone);
    }

    /**
     * Computes the earliest upcoming transition across PIN schedule, daily auto-launch, and active
     * sleep-timer deadline in epoch ms, or {@code -1L} when none is armed.
     */
    static long computeNextScheduleMs(
            boolean pinEnabled,
            int pinStartMin,
            int pinEndMin,
            boolean autoLaunchEnabled,
            int autoLaunchTimeMin,
            String autoLaunchPkg,
            long sleepUntilMs,
            LocalDateTime now,
            ZoneId zone) {
        if (now == null || zone == null) return -1L;
        long nowMs = now.atZone(zone).toInstant().toEpochMilli();
        long pinNext = pinEnabled
                ? PinLockSchedule.nextTransitionEpochMs(now, pinStartMin, pinEndMin, zone)
                : -1L;
        long autoNext = (autoLaunchEnabled && autoLaunchPkg != null && !autoLaunchPkg.trim().isEmpty())
                ? AutoLaunchSchedule.nextTriggerEpochMs(now, autoLaunchTimeMin, zone)
                : -1L;
        long sleepNext = sleepUntilMs > nowMs ? sleepUntilMs : -1L;
        return earliestFutureMs(nowMs, pinNext, autoNext, sleepNext);
    }

    /** Arms or cancels the next exact-when-permitted wakeup alarm for Pro schedules. */
    static void scheduleAll(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        if (alarms == null) return;

        PendingIntent tickIntent = PendingIntent.getBroadcast(
                app,
                REQUEST_CODE_TICK,
                new Intent(app, ProAlarmReceiver.class).setAction(ACTION_SCHEDULE_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        long nextMs = computeNextScheduleMs(
                ProPrefs.isPinLockEnabled(app),
                ProPrefs.pinLockStartMin(app),
                ProPrefs.pinLockEndMin(app),
                ProPrefs.isAutoLaunchEnabled(app),
                ProPrefs.autoLaunchTimeMin(app),
                ProPrefs.autoLaunchPackage(app),
                ProPrefs.sleepUntilMs(app),
                LocalDateTime.now(),
                ZoneId.systemDefault());

        if (nextMs <= 0L) {
            alarms.cancel(tickIntent);
            return;
        }

        boolean canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms();
        try {
            if (canExact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, tickIntent);
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, tickIntent);
            }
        } catch (SecurityException denied) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, tickIntent);
        }
    }
}

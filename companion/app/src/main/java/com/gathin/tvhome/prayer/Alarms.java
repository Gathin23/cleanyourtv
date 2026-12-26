package com.gathin.tvhome.prayer;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.Instant;

/** One alarm at a time: the next strip or adhan. Each one sets the next, so midnight needs nothing of its own. */
final class Alarms {
    private Alarms() {
    }

    static void schedule(Context ctx) {
        schedule(ctx, Instant.now());
    }

    static void schedule(Context ctx, Instant after) {
        Prefs p = new Prefs(ctx);
        Plan next = Plan.next(after, Zones.today(after), p::times,
                new boolean[]{p.on(0), p.on(1), p.on(2), p.on(3), p.on(4)}, p.strip());
        Intent i = new Intent(ctx, AlarmReceiver.class);
        if (next == null) {
            manager(ctx).cancel(pending(ctx, 1, i));
            return;
        }
        i.putExtra("strip", next.strip).putExtra("prayer", next.prayer)
                .putExtra("at", next.at.toEpochMilli()).putExtra("time", next.time.toEpochMilli());
        set(ctx, next.at.toEpochMilli(), pending(ctx, 1, i), p.wake());
    }

    static void test(Context ctx, int seconds, int prayer) {
        long at = System.currentTimeMillis() + seconds * 1000L;
        Intent i = new Intent(ctx, AlarmReceiver.class).putExtra("test", true).putExtra("prayer", prayer)
                .putExtra("at", at).putExtra("time", at);
        set(ctx, at, pending(ctx, 2, i), false);
    }

    private static PendingIntent pending(Context ctx, int id, Intent i) {
        return PendingIntent.getBroadcast(ctx, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static AlarmManager manager(Context ctx) {
        return (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
    }

    /** Unless the owner asked for it, an alarm never wakes a sleeping TV: RTC waits until something else does. */
    @SuppressLint("MissingPermission")
    private static void set(Context ctx, long at, PendingIntent what, boolean wake) {
        AlarmManager m = manager(ctx);
        boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || m.canScheduleExactAlarms();
        int type = wake ? AlarmManager.RTC_WAKEUP : AlarmManager.RTC;
        if (!exact) m.setAndAllowWhileIdle(type, at, what);
        else if (wake) m.setExactAndAllowWhileIdle(type, at, what);
        else m.setExact(type, at, what);
    }
}

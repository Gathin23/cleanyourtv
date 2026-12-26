package com.gathin.tvhome.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

import java.time.Instant;

public class AlarmReceiver extends BroadcastReceiver {
    private static final long LATE_MS = 90_000;

    @Override
    public void onReceive(Context ctx, Intent i) {
        long at = i.getLongExtra("at", 0), time = i.getLongExtra("time", 0), now = System.currentTimeMillis();
        boolean test = i.getBooleanExtra("test", false), strip = i.getBooleanExtra("strip", false);
        if (!test) Alarms.schedule(ctx, Instant.ofEpochMilli(Math.max(at, now)));
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        // In standby nothing sounds and nothing lights up, unless the owner turned that on.
        if (!pm.isInteractive() && !(new Prefs(ctx).wake() && !strip && !test)) return;
        // Delivered late, after standby: a missed adhan stays silent; the strip still helps while there is time.
        if (strip ? time - now < 60_000 : now - at > LATE_MS) return;
        ctx.startForegroundService(new Intent(ctx, AdhanService.class).putExtras(i));
    }
}

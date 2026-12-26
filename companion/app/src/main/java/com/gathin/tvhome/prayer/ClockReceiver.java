package com.gathin.tvhome.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Boot, an update, a new time or time zone: the alarm is worked out again. */
public class ClockReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent i) {
        Alarms.schedule(ctx);
        DataProvider.changed(ctx);
    }
}

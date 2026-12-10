package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Does nothing. Declared only so Hisense's Launch Management lists the launcher (see the manifest, #3304). */
public final class BootListing extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
    }
}

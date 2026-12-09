package com.gathin.tvhome;

import android.content.Intent;
import android.content.IntentFilter;

/** wait_storage: when Home waits for storage, and the data-less broadcasts that say apps on it came or went. */
final class StorageWait {

    static final String[] APPS_ACTIONS = {
            Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE,
            Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE};

    private StorageWait() {}

    /** Once per process: a recreated Home finds the storage already mounted and would wait for nothing. */
    static boolean shouldWait(boolean enabled, boolean alreadyDone) {
        return enabled && !alreadyDone;
    }

    /** No data scheme: these intents carry no package Uri, so a scheme filter would never match them. */
    static IntentFilter appsFilter() {
        IntentFilter filter = new IntentFilter();
        for (String action : APPS_ACTIONS) filter.addAction(action);
        return filter;
    }
}

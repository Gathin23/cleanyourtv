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

    /** While waiting, an apps broadcast ends the wait (which rebuilds the tiles) instead of rebuilding them a second time. */
    static boolean endsWait(String action, boolean waiting) {
        return waiting && java.util.Arrays.asList(APPS_ACTIONS).contains(action);
    }

    /** The apps broadcasts to listen for: none unless wait_storage is on, so other TVs register nothing extra. */
    static String[] appsActions(boolean enabled) {
        return enabled ? APPS_ACTIONS : new String[0];
    }

    /** No data scheme: these intents carry no package Uri, so a scheme filter would never match them. */
    static IntentFilter appsFilter() {
        IntentFilter filter = new IntentFilter();
        for (String action : APPS_ACTIONS) filter.addAction(action);
        return filter;
    }
}

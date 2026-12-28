package com.lionlev.tv.capacity;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CleanupPolicyTest {
    @Test public void preinstalledYoutubeCanUseSettingsWhileHomeStaysProtected() {
        assertFalse(CleanupPolicy.protectedApp("com.google.android.youtube.tv", "self", Collections.emptySet()));
        assertFalse(CleanupPolicy.eligible("com.google.android.youtube.tv", true, "self", Collections.emptySet()));
        assertTrue(CleanupPolicy.protectedApp("home", "self", Collections.singleton("home")));
    }
    @Test public void protectsSystemUpdatedSystemHomeAndSelf() {
        assertFalse(CleanupPolicy.eligible("third.party", true, "self", Collections.emptySet()));
        assertFalse(CleanupPolicy.eligible("home", false, "self", Collections.singleton("home")));
        assertFalse(CleanupPolicy.eligible("self", false, "self", Collections.emptySet()));
    }
    @Test public void protectsInfrastructureEvenIfNotMarkedSystem() {
        for (String name : new String[]{"com.gathin.tvhome", "com.android.inputmethod", "com.google.android.gms", "com.tcl.tv", "custom.chromecast.receiver", "io.github.pbanddev.tatami"})
            assertFalse(name, CleanupPolicy.eligible(name, false, "self", Collections.emptySet()));
    }
    @Test public void allowsOrdinaryUserAppsOnly() {
        assertTrue(CleanupPolicy.eligible("com.stremio.one", false, "self", Collections.emptySet()));
        assertFalse(CleanupPolicy.eligible(null, false, "self", Collections.emptySet()));
    }
}

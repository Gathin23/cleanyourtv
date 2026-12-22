package io.github.kanishksachdeva.continuewatching;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WatchLaunchTest {
    @Test
    public void allowedSchemesPassInAnyCase() {
        assertTrue(WatchLaunch.allowedScheme("https"));
        assertTrue(WatchLaunch.allowedScheme("HTTP"));
        assertTrue(WatchLaunch.allowedScheme("intent"));
        assertTrue(WatchLaunch.allowedScheme("youtube"));
        assertTrue(WatchLaunch.allowedScheme("vnd.youtube"));
    }

    @Test
    public void dangerousAndLocalSchemesAreRejected() {
        assertFalse(WatchLaunch.allowedScheme("javascript"));
        assertFalse(WatchLaunch.allowedScheme("file"));
        assertFalse(WatchLaunch.allowedScheme("content"));
        assertFalse(WatchLaunch.allowedScheme("data"));
        assertFalse(WatchLaunch.allowedScheme(null));
    }

    @Test
    public void packageNamesNeedAtLeastTwoSegments() {
        assertTrue(WatchLaunch.validPackage("com.netflix.ninja"));
        assertTrue(WatchLaunch.validPackage("in.startv.hotstar"));
        assertFalse(WatchLaunch.validPackage("netflix"));
        assertFalse(WatchLaunch.validPackage("com..app"));
        assertFalse(WatchLaunch.validPackage("com.example/app"));
        assertFalse(WatchLaunch.validPackage(null));
    }
}

package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Documents the wait_storage switch behaviour introduced for #4592.
 *
 * On TVs with adopted USB storage (Kodi, SmartTube, etc.) the launcher's first tile build can
 * run before the disk has mounted. PACKAGE_ADDED eventually brings the missing apps, but the dock
 * shows incomplete tiles and re-fills after mount. With wait_storage true, MainActivity registers
 * for ACTION_MEDIA_MOUNTED/ACTION_MEDIA_AVAILABLE and rebuilds tiles once after mount (or after a
 * 10-second timeout), eliminating the pop-in without blocking Home from appearing.
 *
 * The timeout value lives in the constant below; keep it in sync with MainActivity.
 */
public class WaitStorageTest {

    static final long STORAGE_TIMEOUT_MS = 10_000L;

    @Test
    public void timeoutIs10Seconds() {
        // 10 s is long enough for USB adoption on slow media but short enough that Home
        // never feels stuck.  If you change the value here, change MainActivity too.
        assertEquals(10_000L, STORAGE_TIMEOUT_MS);
    }

    @Test
    public void timeoutIsPositive() {
        assertTrue("storage timeout must be > 0", STORAGE_TIMEOUT_MS > 0);
    }

    @Test
    public void timeoutIsUnder60Seconds() {
        // A TV whose disk never mounts should still build tiles within a minute.
        assertTrue("storage timeout must be under 60 s, got " + STORAGE_TIMEOUT_MS + " ms",
                STORAGE_TIMEOUT_MS < 60_000L);
    }

    @Test
    public void waitsOnlyOncePerProcess() {
        assertTrue(StorageWait.shouldWait(true, false));
        assertFalse("a recreated Home must not wait again", StorageWait.shouldWait(true, true));
        assertFalse(StorageWait.shouldWait(false, false));
    }

    @Test
    public void adoptedStorageBroadcastsAreListenedFor() {
        java.util.List<String> actions = java.util.Arrays.asList(StorageWait.APPS_ACTIONS);
        assertTrue(actions.contains("android.intent.action.EXTERNAL_APPLICATIONS_AVAILABLE"));
        assertTrue(actions.contains("android.intent.action.EXTERNAL_APPLICATIONS_UNAVAILABLE"));
    }

    @Test
    public void appsBroadcastEndsWaitOnlyWhileWaiting() {
        for (String action : StorageWait.APPS_ACTIONS) {
            assertTrue(StorageWait.endsWait(action, true));
            assertFalse("late availability is a plain package change", StorageWait.endsWait(action, false));
        }
        assertFalse(StorageWait.endsWait("android.intent.action.PACKAGE_ADDED", true));
        assertFalse(StorageWait.endsWait(null, true));
    }

    @Test
    public void appsActionsRegisteredOnlyWhenEnabled() {
        assertEquals("wait_storage off: no extra actions", 0, StorageWait.appsActions(false).length);
        assertArrayEquals(StorageWait.APPS_ACTIONS, StorageWait.appsActions(true));
    }
}

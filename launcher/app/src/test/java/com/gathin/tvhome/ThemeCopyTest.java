package com.gathin.tvhome;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;

/** ThemeCopy: what Home shows while /sdcard is not readable yet, as in the first seconds after a cold boot. */
public class ThemeCopyTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private File write(String name, String text) throws Exception {
        File f = new File(tmp.getRoot(), name);
        Files.write(f.toPath(), text.getBytes("UTF-8"));
        return f;
    }

    @Test public void unmountedStorageIsNotReadable() {
        assertFalse(ThemeCopy.readable(false, tmp.getRoot()));
    }

    @Test public void aFolderThatCannotBeListedIsNotReadableEvenWhenAndroidSaysMounted() {
        // The FUSE daemon restarts during boot: the state still says "mounted" while every read fails.
        assertFalse(ThemeCopy.readable(true, new File(tmp.getRoot(), "gone")));
        assertFalse(ThemeCopy.readable(true, null));
    }

    @Test public void anEmptyFolderOnMountedStorageIsReadable() {
        assertTrue(ThemeCopy.readable(true, tmp.getRoot()));   // a theme reset: no files, but the answer counts
    }

    @Test public void withoutWaitStorageAndroidsMountedIsTrustedAsBefore() {
        // wait_storage off: the folder is not listed, so a TV without the switch reads its theme as it always did.
        File gone = new File(tmp.getRoot(), "gone");
        assertTrue(ThemeCopy.readable(false, true, gone));
        assertFalse(ThemeCopy.readable(false, false, tmp.getRoot()));
    }

    @Test public void withWaitStorageOnlyAFolderThatListsCounts() {
        assertFalse(ThemeCopy.readable(true, true, new File(tmp.getRoot(), "gone")));
        assertFalse(ThemeCopy.readable(true, false, tmp.getRoot()));
        assertTrue(ThemeCopy.readable(true, true, tmp.getRoot()));
    }

    @Test public void refreshCopiesOnceAndThenLeavesItAlone() throws Exception {
        File source = write("wallpaper.jpg", "picture"), copy = new File(tmp.getRoot(), "copy.jpg");
        assertTrue(ThemeCopy.refresh(source, copy));
        assertEquals("picture", new String(Files.readAllBytes(copy.toPath()), "UTF-8"));
        assertTrue(ThemeCopy.same(source, copy));
        assertFalse(ThemeCopy.refresh(source, copy));
    }

    @Test public void refreshFollowsAChangedPicture() throws Exception {
        File source = write("wallpaper.jpg", "one"), copy = new File(tmp.getRoot(), "copy.jpg");
        ThemeCopy.refresh(source, copy);
        write("wallpaper.jpg", "another");
        assertFalse(ThemeCopy.same(source, copy));
        assertTrue(ThemeCopy.refresh(source, copy));
        assertEquals("another", new String(Files.readAllBytes(copy.toPath()), "UTF-8"));
    }

    @Test public void refreshDropsTheCopyWhenTheThemeHasNoPicture() throws Exception {
        File copy = write("copy.jpg", "old");
        assertTrue(ThemeCopy.refresh(null, copy));
        assertFalse(copy.exists());
        assertFalse(ThemeCopy.refresh(null, copy));
    }

    @Test public void aFailedRefreshKeepsTheOldCopy() throws Exception {
        File copy = write("copy.jpg", "old");
        assertFalse(ThemeCopy.refresh(new File(tmp.getRoot(), "gone.jpg"), copy));
        assertTrue(copy.exists());
    }

    @Test public void retriesBackOffAndEnd() {
        long total = 0, last = 0;
        int tries = 0;
        for (long wait; (wait = ThemeCopy.retryDelay(tries)) >= 0; tries++) {
            assertTrue(wait >= last);
            last = wait;
            total += wait;
        }
        assertTrue("covers a slow boot: " + total, total >= 45_000);
        assertTrue("ends: " + total, total <= 90_000);
        assertTrue(tries <= 12);
        assertEquals(-1, ThemeCopy.retryDelay(tries + 5));
    }
}

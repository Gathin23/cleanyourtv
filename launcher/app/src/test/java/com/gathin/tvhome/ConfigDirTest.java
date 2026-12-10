package com.gathin.tvhome;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/**
 * Config.dir() avoids getExternalFilesDir() on subsequent starts by constructing the primary
 * external path directly. This prevents a ~48 s hang on read-only NTFS USB drives, where
 * getExternalFilesDir() tries to mkdir on every mounted volume and blocks on EROFS (#4868).
 *
 * <p>The routing is extracted into Config.dirFrom(primary, fallback) so the fix can be verified
 * without Android APIs: return primary when it exists as a directory; fall back only when it
 * does not (first install, before getExternalFilesDir has created it).</p>
 */
public class ConfigDirTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void primaryFolderIsReturnedDirectlyWhenItExists() throws Exception {
        File primary = tmp.newFolder("primary");
        File fallback = tmp.newFolder("fallback");
        assertEquals(primary, Config.dirFrom(primary, fallback));
    }

    @Test
    public void fallbackIsUsedOnFirstInstallWhenPrimaryDoesNotExistYet() throws Exception {
        File primary = new File(tmp.getRoot(), "not-yet-created");
        File fallback = tmp.newFolder("fallback");
        assertEquals(fallback, Config.dirFrom(primary, fallback));
    }

    @Test
    public void fallbackIsUsedWhenPrimaryExistsButIsAFilNotADirectory() throws Exception {
        File primary = tmp.newFile("primary-file");
        File fallback = tmp.newFolder("fallback");
        assertEquals(fallback, Config.dirFrom(primary, fallback));
    }

    @Test
    public void primaryAndFallbackAreDifferentPaths() throws Exception {
        File primary = tmp.newFolder("primary");
        File fallback = tmp.newFolder("fallback");
        assertNotEquals(primary, fallback);
    }
}

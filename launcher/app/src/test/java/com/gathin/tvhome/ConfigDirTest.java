package com.gathin.tvhome;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/** Config.dir: the primary folder once it exists, so getExternalFilesDir (slow on some USB drives, #4868) is skipped. */
public class ConfigDirTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test public void anExistingPrimaryFolderSkipsTheFallback() throws Exception {
        File primary = tmp.newFolder("files");
        assertSame(primary, Config.dir(primary, () -> {
            throw new AssertionError("getExternalFilesDir must not run when the folder exists");
        }));
    }

    @Test public void aMissingPrimaryFolderAsksTheFallback() {
        File fallback = new File(tmp.getRoot(), "fallback");
        assertSame(fallback, Config.dir(new File(tmp.getRoot(), "missing"), () -> fallback));
    }

    @Test public void aFileInPlaceOfTheFolderAsksTheFallback() throws Exception {
        File notAFolder = tmp.newFile("files");
        assertEquals(new File("x"), Config.dir(notAFolder, () -> new File("x")));
    }

    @Test public void unavailableStorageStaysNull() {
        assertNull(Config.dir(new File(tmp.getRoot(), "missing"), () -> null));
    }
}

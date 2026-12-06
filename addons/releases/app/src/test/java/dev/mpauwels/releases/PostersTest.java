package dev.mpauwels.releases;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class PostersTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test public void nameDependsOnTheServerNotTheKey() {
        String a = Posters.name("http://radarr-a:7878", true, 7);
        assertNotEquals(a, Posters.name("http://radarr-b:7878", true, 7));
        assertEquals(a, Posters.name("http://radarr-a:7878", true, 7));
        assertFalse(a.contains("radarr-a"));
    }

    @Test public void sampleSizeKeepsTheTargetSize() {
        assertEquals("250x375 for a 30x45 row", 8, Posters.sampleSize(250, 375, 30, 45));
        assertEquals("a full-size original", 32, Posters.sampleSize(1000, 1500, 30, 45));
        assertEquals("already small", 1, Posters.sampleSize(30, 45, 30, 45));
        assertEquals("the narrower side decides", 2, Posters.sampleSize(100, 1500, 30, 45));
        assertEquals("a picture that did not decode", 1, Posters.sampleSize(-1, -1, 30, 45));
        assertEquals("a denser screen", 4, Posters.sampleSize(250, 375, 60, 90));
    }

    @Test public void storeReplacesAnExistingFileAndLeavesNoPart() throws Exception {
        File file = tmp.newFile("film-7.jpg");
        Files.write(file.toPath(), new byte[0]);
        Posters.store(file, new byte[] {1, 2, 3});
        assertEquals(3, file.length());
        assertFalse(new File(tmp.getRoot(), "film-7.jpg.part").exists());
    }

    @Test public void failedStoreLeavesNoFinalFile() {
        File file = new File(new File(tmp.getRoot(), "missing"), "film-7.jpg");
        assertThrows(IOException.class, () -> Posters.store(file, new byte[] {1}));
        assertFalse(file.exists());
    }
}

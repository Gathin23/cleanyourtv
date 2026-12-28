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

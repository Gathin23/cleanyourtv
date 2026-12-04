package com.gathin.tvhome;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SyncFileTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void copiesSourceToDestinationAtomically() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = new File(folder.getRoot(), "dst.jpg");
        byte[] data = "test wallpaper payload".getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(src)) {
            out.write(data);
        }
        src.setLastModified(123456000L);

        Config.syncFile(src, dst);

        assertTrue(dst.isFile());
        assertEquals(data.length, dst.length());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    @Test
    public void skipsSyncWhenLengthAndTimestampMatch() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = folder.newFile("dst.jpg");
        byte[] data = "already synced".getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(src)) {
            out.write(data);
        }
        try (FileOutputStream out = new FileOutputStream(dst)) {
            out.write(data);
        }
        long time = 500000000L;
        src.setLastModified(time);
        dst.setLastModified(time);

        Config.syncFile(src, dst);

        assertEquals(time, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    @Test
    public void preservesPreviousDestinationOnMissingOrInvalidSource() throws IOException {
        File dst = folder.newFile("dst.jpg");
        byte[] original = "existing good cache".getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(dst)) {
            out.write(original);
        }

        Config.syncFile(null, dst);
        assertEquals(original.length, dst.length());

        File nonexistent = new File(folder.getRoot(), "nonexistent.jpg");
        Config.syncFile(nonexistent, dst);
        assertEquals(original.length, dst.length());
    }

    @Test
    public void cleansStagingFileOnFailure() throws IOException {
        File src = folder.newFile("src.jpg");
        try (FileOutputStream out = new FileOutputStream(src)) {
            out.write("payload".getBytes(StandardCharsets.UTF_8));
        }
        File dst = folder.newFolder("dst.jpg");
        Config.syncFile(src, dst);

        File staging = new File(folder.getRoot(), "dst.jpg.tmp");
        assertFalse(staging.exists());
    }

    @Test
    public void rejectsPublicationWhenSourceIsTruncatedDuringCopy() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = folder.newFile("dst.jpg");
        byte[] goodCache = "good cached wallpaper".getBytes(StandardCharsets.UTF_8);
        long oldTime = 100000000L;
        long srcTime = 200000000L;
        writeFile(dst, goodCache, oldTime);
        writeFile(src, "full source wallpaper payload".getBytes(StandardCharsets.UTF_8), srcTime);

        Config.syncFile(src, dst, () -> {
            try {
                writeFile(src, "part".getBytes(StandardCharsets.UTF_8), srcTime);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });

        assertArrayEquals(goodCache, Files.readAllBytes(dst.toPath()));
        assertEquals(oldTime, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    @Test
    public void rejectsPublicationWhenSourceGrowsDuringCopy() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = folder.newFile("dst.jpg");
        byte[] goodCache = "good cached wallpaper".getBytes(StandardCharsets.UTF_8);
        long oldTime = 100000000L;
        long srcTime = 200000000L;
        writeFile(dst, goodCache, oldTime);
        writeFile(src, "initial-payload".getBytes(StandardCharsets.UTF_8), srcTime);

        Config.syncFile(src, dst, () -> {
            try (FileOutputStream out = new FileOutputStream(src, true)) {
                out.write("-appended".getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            assertTrue(src.setLastModified(srcTime));
        });

        assertArrayEquals(goodCache, Files.readAllBytes(dst.toPath()));
        assertEquals(oldTime, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    @Test
    public void rejectsSameLengthAtomicReplacementAndRetriesCleanly() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = folder.newFile("dst.jpg");
        byte[] initialCache = "initial".getBytes(StandardCharsets.UTF_8);
        byte[] oldSource = "old-bytes-123456".getBytes(StandardCharsets.UTF_8);
        byte[] newSource = "new-bytes-abcdef".getBytes(StandardCharsets.UTF_8);
        long initialTime = 100000000L;
        long oldTime = 200000000L;
        long newTime = 300000000L;
        writeFile(dst, initialCache, initialTime);
        writeFile(src, oldSource, oldTime);

        Config.syncFile(src, dst, () -> {
            try {
                File replacement = folder.newFile("replacement.jpg");
                writeFile(replacement, newSource, newTime);
                Files.move(replacement.toPath(), src.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });

        assertArrayEquals(initialCache, Files.readAllBytes(dst.toPath()));
        assertEquals(initialTime, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());

        Config.syncFile(src, dst);
        assertArrayEquals(newSource, Files.readAllBytes(dst.toPath()));
        assertEquals(newTime, dst.lastModified());

        Config.syncFile(src, dst);
        assertArrayEquals(newSource, Files.readAllBytes(dst.toPath()));
        assertEquals(newTime, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    @Test
    public void rejectsPublicationWhenSourceIsDeletedDuringCopy() throws IOException {
        File src = folder.newFile("src.jpg");
        File dst = folder.newFile("dst.jpg");
        byte[] goodCache = "good cached wallpaper".getBytes(StandardCharsets.UTF_8);
        long oldTime = 100000000L;
        writeFile(dst, goodCache, oldTime);
        writeFile(src, "source wallpaper".getBytes(StandardCharsets.UTF_8), 200000000L);

        Config.syncFile(src, dst, () -> assertTrue(src.delete()));

        assertArrayEquals(goodCache, Files.readAllBytes(dst.toPath()));
        assertEquals(oldTime, dst.lastModified());
        assertFalse(new File(folder.getRoot(), "dst.jpg.tmp").exists());
    }

    private static void writeFile(File file, byte[] data, long mtime) throws IOException {
        Files.write(file.toPath(), data);
        assertTrue(file.setLastModified(mtime));
    }
}

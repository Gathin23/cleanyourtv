package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The bundled Quran and hadith texts are exactly the ones imported and approved. */
public class VersesTest {
    private static final File FILE = new File("src/main/assets/texts.tsv");

    @Test
    public void everyTextMatchesItsChecksum() throws Exception {
        List<String> lines = Files.readAllLines(FILE.toPath(), StandardCharsets.UTF_8);
        int quran = 0;
        Set<String> texts = new HashSet<>();
        for (String line : lines) {
            String[] f = line.split("\t");
            assertEquals(line, 5, f.length);
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(f[3].getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b));
            assertEquals(f[0] + " " + f[1], f[4], hex.toString());
            assertFalse(f[2].isEmpty());
            texts.add(f[3]);
            if (f[0].equals("quran")) quran++;
        }
        assertEquals(51, quran);
        assertEquals(59, texts.size());
        assertEquals(59, Verses.parse(Files.newInputStream(FILE.toPath())).size());
    }

    @Test
    public void everyPhotoHasACreditAndEveryPeriodAPhoto() throws Exception {
        Set<String> periods = new HashSet<>();
        int n = 0;
        for (String line : Files.readAllLines(new File("src/main/assets/bg/credits.tsv").toPath(), StandardCharsets.UTF_8)) {
            String[] f = line.split("\t");
            assertEquals(2, f.length);
            assertEquals(f[0], true, new File("src/main/assets/bg/" + f[0] + ".webp").exists());
            periods.add(f[0].replaceAll("-.*", ""));
            n++;
        }
        assertEquals(4, periods.size());
        assertEquals(n + 1, new File("src/main/assets/bg").list().length);
    }
}

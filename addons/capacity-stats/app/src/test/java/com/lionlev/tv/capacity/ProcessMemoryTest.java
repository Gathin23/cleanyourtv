package com.lionlev.tv.capacity;

import org.junit.Test;
import java.io.StringReader;
import java.util.List;
import static org.junit.Assert.*;

public class ProcessMemoryTest {
    @Test public void runningAppsIncludeUnsampledAndDeduplicateWorkerProcesses() throws Exception {
        String dump = "*APP* UID 1 ProcessRecord{a 10:com.google.android.youtube.tv/u0a1}\n packageList={com.google.android.youtube.tv}\n lastPss=0.00\n"
                + "*APP* UID 2 ProcessRecord{b 11:com.gathin.tvhome/u0a2}\n packageList={com.gathin.tvhome}\n lastPss=bad\n"
                + "*APP* UID 1 ProcessRecord{c 12:com.google.android.youtube.tv:worker/u0a1}\n packageList={com.google.android.youtube.tv}\n lastPss=1MB\n";
        assertEquals(3, ProcessMemory.readAll(new StringReader(dump)).size());
        assertEquals(-1, ProcessMemory.readAll(new StringReader(dump)).get(2).pssBytes);
        java.util.Set<String> running = ProcessMemory.runningPackages(new StringReader(dump));
        assertEquals(2, running.size());
        assertTrue(running.contains("com.google.android.youtube.tv"));
        assertTrue(running.contains("com.gathin.tvhome"));
        assertFalse(running.contains("not.running"));
    }
    @Test public void sortsPssWithoutConfusingItWithRssOrSwap() throws Exception {
        String dump = "*APP* UID 10001 ProcessRecord{abc 42:com.example.app:worker/u0a1}\n"
                + " lastPssTime=-2m3s456ms nextPssTime=+5m\n"
                + " lastPss=7.8MB lastSwapPss=9MB lastRss=100MB\n"
                + "*PERS* UID 1000 ProcessRecord{def 7:system/1000}\n"
                + " lastPssTime=-3s lastPss=30MB lastRss=90MB\n";
        List<ProcessMemory.Entry> list = ProcessMemory.read(new StringReader(dump));
        assertEquals(2, list.size());
        assertEquals(7, list.get(0).pid);
        assertEquals(30 * 1024 * 1024, list.get(0).pssBytes);
        assertEquals("com.example.app:worker", list.get(1).name);
        assertEquals(123456, list.get(1).ageMs);
    }
    @Test public void missingAndMalformedMemoryDoNotBecomeZeroRows() throws Exception {
        String dump = "*APP* UID 3 ProcessRecord{a 1:one/u0a1}\n lastRss=20MB\n"
                + "*APP* UID 4 ProcessRecord{b 2:two/u0a2}\n lastPss=bad\n"
                + "*APP* UID 5 ProcessRecord{c 3:three/u0a3}\n lastPss=1MB\n"
                + "*APP* UID 6 ProcessRecord{d 4:notMeasured/u0a4}\n lastPss=0.00\n";
        List<ProcessMemory.Entry> rows = ProcessMemory.read(new StringReader(dump));
        assertEquals(1, rows.size());
        assertEquals(3, rows.get(0).pid);
        assertEquals(-1, rows.get(0).ageMs);
    }
    @Test public void binaryUnitsAndDecimalSamplesAreConvertedSafely() {
        assertEquals(512, ProcessMemory.bytes("512B"));
        assertEquals(1024, ProcessMemory.bytes("1KB"));
        assertEquals(1572864, ProcessMemory.bytes("1.5MB"));
        assertEquals(1572864, ProcessMemory.bytes("1,5MB"));
        assertEquals(1073741824L, ProcessMemory.bytes("1GB"));
        assertEquals(0, ProcessMemory.bytes("0.00"));
        assertEquals(-1, ProcessMemory.bytes("-1MB"));
        assertEquals(-1, ProcessMemory.bytes("999999999999999999999TB"));
        assertEquals(-1, ProcessMemory.bytes("NaN"));
    }
    @Test public void sampleAgeNeverUsesTheFutureOrOverflow() {
        assertEquals(86400000 + 7200000 + 180000 + 4000 + 5, ProcessMemory.age("-1d2h3m4s5ms"));
        assertEquals(0, ProcessMemory.age("0"));
        assertEquals(-1, ProcessMemory.age("+2m"));
        assertEquals(-1, ProcessMemory.age("-1mgarbage"));
        assertEquals(-1, ProcessMemory.age("-999999999999999999999999ms"));
        assertEquals(-1, ProcessMemory.age("-99999999999999999d"));
    }
    @Test public void permissionErrorsAreNotProcessReadings() throws Exception {
        assertTrue(ProcessMemory.read(new StringReader("Permission Denial: missing permission DUMP")).isEmpty());
        assertTrue(ProcessMemory.read(new StringReader("Can't find service: activity")).isEmpty());
    }
    @Test public void unicodeDecimalSamplesKeepTheirValue() {
        for (String sample : new String[]{"\u0661\u066b\u0665MB", "\u06f1\u066b\u06f5MB", "\u09e7.\u09ebMB", "1\u066b5MB"}) {
            assertEquals(sample, 1572864, ProcessMemory.bytes(sample));
        }
        assertEquals(-1, ProcessMemory.bytes("1\u066b\u066b5MB"));
    }
    @Test public void packageOwnersComeFromMetadataRatherThanProcessNames() throws Exception {
        String dump = "*APP* UID 1 ProcessRecord{a 10:com.unrelated.app/u0a1}\n"
                + " packageList={com.example.player, com.example.shared}\n"
                + " packageDependencies={com.example.dependency}\n"
                + "*APP* UID 1 ProcessRecord{b 11:com.example.player:worker/u0a1}\n"
                + " packageList={com.example.player}\n"
                + "*APP* UID 2 ProcessRecord{c 12:com.missing.metadata/u0a2}\n"
                + "*APP* UID 3 ProcessRecord{d 0:com.invalid/u0a3}\n packageList={com.invalid}\n"
                + "*APP* UID 3 ProcessRecord{e 999999999999:com.overflow/u0a3}\n packageList={com.overflow}\n";
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("com.example.player", "com.example.shared")),
                ProcessMemory.runningPackages(new StringReader(dump)));
    }
}

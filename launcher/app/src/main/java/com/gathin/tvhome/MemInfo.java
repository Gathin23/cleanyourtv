package com.gathin.tvhome;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** show_stats' memory figure and available RAM from the lines of /proc/meminfo. */
final class MemInfo {
    private MemInfo() {}

    /**
     * RAM usage as {used, total} in MB, used = MemTotal - MemAvailable, e.g. "945 / 1536 MB". Used over free so
     * the line reads as a load against a known whole. MemAvailable only exists since Linux 3.14; on older kernels
     * (TPM171E Philips, Android TV 8, kernel 3.10) available is MemFree + Buffers + Cached, the estimate free(1)
     * used before it. Null when MemTotal or every available figure is missing.
     */
    static long[] usedOfTotalMb(Iterable<String> lines) {
        long[] kb = summaryKb(lines);
        long total = kb[0], available = kb[1];
        if (available < 0 || total <= 0) return null;
        long totalMb = total / 1024;
        long availableMb = Math.min(total, available) / 1024;
        return new long[]{Math.max(0, totalMb - availableMb), totalMb};
    }

    /** Reads /proc/meminfo and returns {used, total} in MB, or null if unreadable. */
    static long[] usedOfTotalMb() {
        List<String> lines = readProcMemInfo();
        return lines == null ? null : usedOfTotalMb(lines);
    }

    /** Available RAM in MB from /proc/meminfo, or -1 if unreadable. */
    static long availableMb() {
        List<String> lines = readProcMemInfo();
        return lines == null ? -1L : availableMb(lines);
    }

    /** Available RAM in MB parsed from a BufferedReader, or -1 if null or missing figures. */
    static long parseAvailableMb(BufferedReader reader) {
        if (reader == null) return -1L;
        List<String> lines = new ArrayList<>();
        try {
            for (String line; (line = reader.readLine()) != null;) lines.add(line);
        } catch (IOException ignored) {
            return -1L;
        }
        return availableMb(lines);
    }

    /** Available RAM in MB from lines of /proc/meminfo, or -1 if missing figures. */
    static long availableMb(Iterable<String> lines) {
        long[] kb = summaryKb(lines);
        long total = kb[0], available = kb[1];
        if (available < 0) return -1L;
        long clamped = total > 0 ? Math.min(total, available) : available;
        return clamped / 1024L;
    }

    private static long[] summaryKb(Iterable<String> lines) {
        long total = -1, available = -1, free = -1, buffers = -1, cached = -1;
        if (lines != null) {
            for (String line : lines) {
                if (line == null) continue;
                if (line.startsWith("MemTotal:")) total = kb(line);
                else if (line.startsWith("MemAvailable:")) available = kb(line);
                else if (line.startsWith("MemFree:")) free = kb(line);
                else if (line.startsWith("Buffers:")) buffers = kb(line);
                else if (line.startsWith("Cached:")) cached = kb(line);
            }
        }
        if (available < 0 && free >= 0) available = free + Math.max(0, buffers) + Math.max(0, cached);
        return new long[]{total, available};
    }

    private static List<String> readProcMemInfo() {
        List<String> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"))) {
            for (String line; (line = r.readLine()) != null;) lines.add(line);
            return lines;
        } catch (IOException ignored) {
            return null;
        }
    }

    /** The kB figure of a "Name:   1234 kB" line, or -1. */
    private static long kb(String line) {
        String[] t = line.trim().split("\\s+");
        if (t.length < 2) return -1;
        try {
            return Long.parseLong(t[1]);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

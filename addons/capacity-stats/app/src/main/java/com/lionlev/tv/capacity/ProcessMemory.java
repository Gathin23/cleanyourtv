package com.lionlev.tv.capacity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** ActivityManager's last PSS observations, not live RSS or a sum of all system RAM. */
final class ProcessMemory {
    private static final Pattern PROCESS = Pattern.compile("^\\s*\\*(?:APP|PERS)\\*.*?ProcessRecord\\{\\S+\\s+(\\d+):([^/\\s}]+)[^}]*\\}.*$");
    private static final Pattern PACKAGES = Pattern.compile("^\\s*packageList=\\{([^}]*)\\}\\s*$");
    private static final Pattern PSS = Pattern.compile("(?:^|\\s)lastPss=([^\\s]+)");
    private static final Pattern AGE = Pattern.compile("(?:^|\\s)lastPssTime=([^\\s]+)");
    private static final Pattern SIZE = Pattern.compile("([\\p{javaDigit}]+(?:[.,\u066B][\\p{javaDigit}]+)?)(B|KB|MB|GB|TB)?");
    private static final Pattern DURATION = Pattern.compile("(\\d+)(ms|d|h|m|s)");
    static final class Entry {
        final int pid;
        final String name;
        final long pssBytes, ageMs;
        Entry(int pid, String name, long pssBytes, long ageMs) {
            this.pid = pid; this.name = name; this.pssBytes = pssBytes; this.ageMs = ageMs;
        }
    }
    static List<Entry> read(Reader input) throws IOException {
        return read(input, false);
    }
    static List<Entry> readAll(Reader input) throws IOException {
        return read(input, true);
    }
    static java.util.Set<String> runningPackages(Reader input) throws IOException {
        java.util.Set<String> names = new java.util.HashSet<>();
        BufferedReader reader = new BufferedReader(input);
        boolean validPid = false;
        for (String line; (line = reader.readLine()) != null;) {
            Matcher process = PROCESS.matcher(line);
            if (process.matches()) {
                try { validPid = Integer.parseInt(process.group(1)) > 0; }
                catch (NumberFormatException invalid) { validPid = false; }
            } else if (validPid) {
                Matcher packages = PACKAGES.matcher(line);
                if (packages.matches()) {
                    for (String owner : packages.group(1).split(",")) {
                        String name = owner.trim();
                        if (!name.isEmpty()) names.add(name);
                    }
                }
            }
        }
        return names;
    }
    private static List<Entry> read(Reader input, boolean includeUnsampled) throws IOException {
        BufferedReader reader = new BufferedReader(input);
        List<Entry> rows = new ArrayList<>();
        int pid = -1;
        String name = null;
        long bytes = -1, age = -1;
        for (String line; (line = reader.readLine()) != null;) {
            Matcher process = PROCESS.matcher(line);
            if (process.matches()) {
                if (pid > 0 && (bytes > 0 || includeUnsampled)) rows.add(new Entry(pid, name, bytes > 0 ? bytes : -1, age));
                try { pid = Integer.parseInt(process.group(1)); } catch (NumberFormatException invalid) { pid = -1; }
                name = process.group(2); bytes = -1; age = -1;
            } else if (pid > 0) {
                Matcher pss = PSS.matcher(line), time = AGE.matcher(line);
                if (pss.find()) bytes = bytes(pss.group(1));
                if (time.find()) age = age(time.group(1));
            }
        }
        if (pid > 0 && (bytes > 0 || includeUnsampled)) rows.add(new Entry(pid, name, bytes > 0 ? bytes : -1, age));
        rows.sort(Comparator.comparingLong((Entry e) -> e.pssBytes).reversed().thenComparingInt(e -> e.pid));
        return rows;
    }
    static long bytes(String text) {
        Matcher value = SIZE.matcher(text);
        if (!value.matches()) return -1;
        String unit = value.group(2);
        int power = unit == null || unit.equals("B") ? 0 : unit.equals("KB") ? 1
                : unit.equals("MB") ? 2 : unit.equals("GB") ? 3 : 4;
        try {
            return new BigDecimal(value.group(1).replace(',', '.').replace('\u066B', '.'))
                    .multiply(BigDecimal.valueOf(1024).pow(power))
                    .setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) { return -1; }
    }
    static long age(String text) {
        if (text.equals("0")) return 0;
        if (!text.startsWith("-")) return -1;
        Matcher part = DURATION.matcher(text.substring(1));
        long result = 0;
        int end = 0;
        try {
            while (part.find()) {
                if (part.start() != end) return -1;
                long factor = part.group(2).equals("ms") ? 1 : part.group(2).equals("s") ? 1000
                        : part.group(2).equals("m") ? 60000 : part.group(2).equals("h") ? 3600000 : 86400000;
                result = Math.addExact(result, Math.multiplyExact(Long.parseLong(part.group(1)), factor));
                end = part.end();
            }
            return end > 0 && end == text.length() - 1 ? result : -1;
        } catch (ArithmeticException | NumberFormatException invalid) { return -1; }
    }
}

package com.lionlev.tv.capacity;

import android.os.Build;
import java.io.BufferedReader;
import java.io.FileReader;

/** Firmware-reported identity, kept separate from utilization counters. */
final class ProcessorInfo {
    static String model() {
        String soc = Build.VERSION.SDK_INT >= 31 ? clean(Build.SOC_MANUFACTURER) + " " + clean(Build.SOC_MODEL) : "";
        String hardware = clean(Build.HARDWARE);
        return soc.trim().isEmpty() ? hardware : soc.trim() + (hardware.isEmpty() ? "" : " / " + hardware);
    }
    static String coreModel() {
        String implementer = "", part = "", architecture = "";
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            for (String line; (line = in.readLine()) != null;) {
                String[] fields = line.split(":", 2);
                if (fields.length < 2) continue;
                String key = fields[0].trim(), value = fields[1].trim();
                if (key.equals("CPU implementer")) implementer = value;
                if (key.equals("CPU part")) part = value;
                if (key.equals("CPU architecture")) architecture = value;
                if (!implementer.isEmpty() && !part.isEmpty() && !architecture.isEmpty()) break;
            }
        } catch (java.io.IOException ignored) { }
        if (implementer.equalsIgnoreCase("0x41") && part.equalsIgnoreCase("0xd09")) return "ARM Cortex-A73";
        return architecture.isEmpty() ? System.getProperty("os.arch", "") : "ARMv" + architecture;
    }
    static String abi() { return Build.SUPPORTED_ABIS.length == 0 ? "—" : String.join(", ", Build.SUPPORTED_ABIS); }
    private static String clean(String value) {
        return value == null || value.equalsIgnoreCase("unknown") ? "" : value;
    }
}

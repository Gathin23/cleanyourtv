package com.gathin.overhead;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Tells helicopters from planes, so they get their own icon. Pure Java, so it is tested on the JVM. */
final class Rotorcraft {
    /** The ADS-B emitter category for rotorcraft. */
    private static final String CATEGORY = "A7";

    /** Common helicopters' ICAO type designators, for the many that send no category or a wrong one. */
    static final Set<String> TYPES = new HashSet<>(Arrays.asList(
            "A109", "A119", "A129", "A139", "A149", "A169", "A189", "ALO2", "ALO3", "AS32", "AS3B", "AS50", "AS55",
            "AS65", "B06", "B06T", "B105", "B212", "B222", "B230", "B407", "B412", "B427", "B429", "B430", "B47G",
            "B47J", "B505", "BK17", "EC20", "EC25", "EC30", "EC35", "EC45", "EC55", "EC75", "EH10", "EN28", "EN48",
            "EXPL", "G2CA", "GAZL", "H160", "H269", "H46", "H47", "H500", "H53", "H53S", "H60", "H64", "KA27",
            "LAMA", "LYNX", "MI2", "MI24", "MI26", "MI8", "NH90", "PUMA", "R22", "R44", "R66", "S61", "S76", "S92",
            "TIGR", "UH1", "UH1Y", "W3"));

    private Rotorcraft() {}

    static boolean is(String category, String type) {
        return CATEGORY.equals(category) || TYPES.contains(type);
    }
}

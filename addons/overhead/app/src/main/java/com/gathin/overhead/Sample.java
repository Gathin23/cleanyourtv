package com.gathin.overhead;

/** One aircraft in one poll, as the provider reported it. Strings are empty, never null, when missing. */
final class Sample {
    String hex = "", callsign = "", reg = "", type = "", desc = "";
    double lat, lon;
    /** A helicopter (see {@link Rotorcraft}). */
    boolean heli;
    /** On the ground (alt_baro "ground"). */
    boolean ground;
    /** Barometric altitude, else geometric; 0 on the ground; NaN when the provider gives neither. */
    double altFt = Double.NaN;
    /** Ground speed, NaN if missing. */
    double gsKt = Double.NaN;
    /** Track, else true heading, else NaN. */
    double trackDeg = Double.NaN;
    /** Barometric rate, else geometric rate, else 0. */
    double vrFpm;
    /** Degrees per second, NaN if missing. */
    double trackRate = Double.NaN;
    /** When the position was measured, on the provider's clock in seconds: now - seen_pos. */
    double posTime;
    /** Screen position, filled in by {@link Traffic} (used for the ground dots). */
    float x, y;
}

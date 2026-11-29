package com.gathin.overhead;

/**
 * One runway's centreline in screen px, end to end, with the map's ref ("13L/31R"), "" when the map has none.
 * Engine data from {@link MapBuilder}; {@link RunwayUse} works out which end is in use.
 */
final class Runway {
    final String ref;
    final float x0, y0, x1, y1;

    Runway(String ref, float x0, float y0, float x1, float y1) {
        this.ref = ref == null ? "" : ref;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
    }

    float length() {
        return (float) Math.hypot(x1 - x0, y1 - y0);
    }
}

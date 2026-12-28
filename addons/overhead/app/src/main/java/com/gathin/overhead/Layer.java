package com.gathin.overhead;

/** The map layers the screensaver draws, bottom to top within areas and within lines. */
enum Layer {
    GRASS, PARK, WOOD, URBAN, INDUSTRIAL, AERODROME, WATER,
    CANAL, RIVER, MINOR, TERTIARY, SECONDARY, PRIMARY, TRUNK, MOTORWAY, RAIL, BOUNDARY, TAXIWAY, RUNWAY;

    /** Filled polygon layers; the rest are stroked lines. */
    boolean area() {
        return ordinal() <= WATER.ordinal();
    }
}

package com.gathin.overhead;

/**
 * The busier places the map visits when the sky over the chosen centre is empty (busy_places=on): big airports
 * spread over the time zones, so that one of them is awake at any hour.
 */
final class Places {
    static final int RADIUS_KM = 20;
    /** {lat, lon} of the airport's reference point, in the order of R.array.busy_places. */
    static final double[][] AT = {
        {51.4700, -0.4543},     // London Heathrow
        {50.0379, 8.5622},      // Frankfurt
        {25.2532, 55.3657},     // Dubai
        {35.5494, 139.7798},    // Tokyo Haneda
        {-33.9399, 151.1753},   // Sydney
        {33.9416, -118.4085},   // Los Angeles
    };

    private Places() {}
}

package com.gathin.overhead;

/** A flight's scheduled origin and destination, as hexdb.io knows it (which may be years out of date). */
final class Route {
    /** IATA code, else ICAO. */
    final String fromCode, fromName, toCode, toName;
    final double fromLat, fromLon, toLat, toLon;
    /** When hexdb.io last confirmed the route, ms since 1970; 0 when unknown. */
    final long updatedMs;

    Route(String fromCode, String fromName, double fromLat, double fromLon,
          String toCode, String toName, double toLat, double toLon, long updatedMs) {
        this.fromCode = fromCode;
        this.fromName = fromName;
        this.fromLat = fromLat;
        this.fromLon = fromLon;
        this.toCode = toCode;
        this.toName = toName;
        this.toLat = toLat;
        this.toLon = toLon;
        this.updatedMs = updatedMs;
    }
}

package com.gathin.overhead;

/** A place name on the map (engine data, drawn by the painter). */
final class Label {
    /**
     * city, town, village, suburb, airport (an aerodrome with an IATA code, drawn) or airfield (an ICAO code only,
     * not drawn: kept so the runway line can name it).
     */
    final String kind;
    /** The local name; an airport's IATA code, an airfield's ICAO code. */
    final String name;
    /** An aerodrome's ICAO code, "" when it has none and for other places. */
    final String icao;
    /** Screen position of the place, px. */
    final float x, y;
    /** OpenMapTiles rank: lower is more important; 0 when the tile has none. */
    final int rank;

    Label(String kind, String name, float x, float y, int rank) {
        this(kind, name, "", x, y, rank);
    }

    Label(String kind, String name, String icao, float x, float y, int rank) {
        this.kind = kind;
        this.name = name;
        this.icao = icao == null ? "" : icao;
        this.x = x;
        this.y = y;
        this.rank = rank;
    }

    /** An airport or airfield: a place the runway line can be about. */
    boolean aerodrome() {
        return "airport".equals(kind) || "airfield".equals(kind);
    }
}

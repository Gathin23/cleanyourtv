package com.gathin.overhead;

/**
 * Decides which map is on the screen when busy_places is on: the chosen centre ({@link #HOME}) while something is in
 * the air there, otherwise one busy place after another until something shows up at home again. Times are in seconds
 * on any steady clock. Pure Java, so it is tested on the JVM.
 */
final class Roamer {
    static final int HOME = -1;
    static final int STAY = -2;
    /** Home has to be empty this long before the map leaves it. */
    static final double HOME_QUIET_S = 120;
    /** An empty busy place (its night) is left after this long. */
    static final double AWAY_QUIET_S = 30;
    /** The longest visit to one place. */
    static final double VISIT_S = 180;

    private final int places;
    private int shown = HOME, next;
    private double since, quietSince = Double.NaN;

    Roamer(int places, int first) {
        this.places = places;
        this.next = Math.floorMod(first, places);
    }

    int shown() {
        return shown;
    }

    /** The screen now shows {@code place}. */
    void arrived(int place, double now) {
        shown = place;
        if (place != HOME) next = (place + 1) % places;
        since = now;
        quietSince = Double.NaN;
    }

    /** {@code place} did not load: the next visit goes to the one after it. */
    void skip(int place) {
        if (place != HOME) next = (place + 1) % places;
        quietSince = Double.NaN;
    }

    /**
     * Where to go now: {@link #HOME}, a place's index, or {@link #STAY}.
     *
     * @param planes aircraft in the air on the screen
     * @param fresh the last request for them worked; without that an empty screen says nothing, so nothing moves
     * @param homeBusy away only: the last look at home found something in the air
     */
    int step(double now, int planes, boolean fresh, boolean homeBusy) {
        if (shown != HOME && homeBusy) return HOME;
        if (!fresh) {
            quietSince = Double.NaN;
            return STAY;
        }
        if (planes > 0) {
            quietSince = Double.NaN;
        } else {
            if (Double.isNaN(quietSince)) quietSince = now;
            if (now - quietSince >= (shown == HOME ? HOME_QUIET_S : AWAY_QUIET_S)) return next;
        }
        return shown != HOME && now - since >= VISIT_S ? next : STAY;
    }
}

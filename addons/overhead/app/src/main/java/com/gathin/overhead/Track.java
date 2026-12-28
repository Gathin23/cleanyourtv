package com.gathin.overhead;

/**
 * One airborne aircraft as the screen shows it: the motion model's state, the smoothed position that is drawn,
 * its fade and its trail. Owned by {@link Traffic} on the render thread; the painter only reads it.
 */
final class Track {
    final String hex;
    String callsign = "", reg = "", type = "", desc = "";
    /** A helicopter; stays set once a poll has said so. */
    boolean heli;
    /** Drawn position in screen px: the model's position plus the decaying correction. */
    float x, y;
    /** Drawn altitude, ft (smoothed like the position). */
    double alt;
    /** Model state: ground speed kt, track deg, vertical rate ft/min, acceleration kt/s, turn rate deg/s. */
    double gs, trk, vr, a, w;
    /** 0..1: fades in over 1.5 s, out over 2 s. */
    float alpha;
    /** Missed two polls in a row: fading out, then removed. */
    boolean gone;
    /** Drawn positions every 0.5 s, oldest first, kept as the trail setting says (see {@link Trail}). */
    final Trail trail;
    /** The painter's label corner (0..3), kept so labels don't hop between frames; -1 until placed. */
    int labelPos = -1;

    // Model internals (engine only).
    double sx, sy, salt;     // the model's own position and altitude, before the smoothing correction
    double ex, ey, ealt;     // correction left over from the last fix, decays with ERR_S
    double ts;               // the last fix's time, monotonic seconds
    int miss;                // polls in a row without this aircraft
    double trailT;           // time since the last trail point
    boolean hasLast;         // the last fix, for speeds worked out from two positions and for rates
    double lastX, lastY, lastTs, lastGs, lastTrk;
    boolean lastKnown;

    Track(String hex, Trail trail) {
        this.hex = hex;
        this.trail = trail;
    }
}

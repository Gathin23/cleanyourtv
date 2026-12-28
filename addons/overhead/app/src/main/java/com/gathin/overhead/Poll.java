package com.gathin.overhead;

import java.util.List;

/** One provider answer: its clock (seconds) and the aircraft in it. */
final class Poll {
    final double now;
    final List<Sample> aircraft;

    Poll(double now, List<Sample> aircraft) {
        this.now = now;
        this.aircraft = aircraft;
    }

    /** Aircraft in the air within the frame's screen (the request's circle reaches further). */
    int airborneOn(Frame f) {
        float[] xy = new float[2];
        int n = 0;
        for (Sample s : aircraft) {
            if (s.ground || Double.isNaN(s.altFt)) continue;   // Traffic draws these as on the ground
            f.toScreen(s.lat, s.lon, xy);
            if (xy[0] >= 0 && xy[0] <= f.w && xy[1] >= 0 && xy[1] <= f.h) n++;
        }
        return n;
    }
}

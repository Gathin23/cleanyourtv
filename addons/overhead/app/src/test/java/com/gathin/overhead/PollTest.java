package com.gathin.overhead;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class PollTest {
    private static Sample at(double lat, double lon, double altFt, boolean ground) {
        Sample s = new Sample();
        s.lat = lat;
        s.lon = lon;
        s.altFt = altFt;
        s.ground = ground;
        return s;
    }

    @Test
    public void onlyAircraftThatTheMapDrawsInTheAirAreCounted() {
        Frame f = new Frame(51, 17, 20, 1920, 1080);
        Poll p = new Poll(0, Arrays.asList(
                at(51, 17, 3000, false),
                at(51, 17, 0, true),
                at(51, 17, Double.NaN, false),
                at(10, 10, 3000, false)));
        assertEquals(1, p.airborneOn(f));
    }
}

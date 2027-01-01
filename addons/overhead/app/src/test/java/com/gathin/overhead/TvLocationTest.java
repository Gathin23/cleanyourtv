package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class TvLocationTest {
    @Test public void roundsBeforeUsingTheFixForMapsOrFlights() {
        assertArrayEquals(new double[] {51.47, -0.45}, TvLocation.centre(51.4723, -0.4543, 0), 0);
        assertArrayEquals(new double[] {-85, 180}, TvLocation.centre(-85, 180, 600_000_000_000L), 0);
    }

    @Test public void staleAndUnusableFixesKeepTheManualCentre() {
        assertNull(TvLocation.centre(40, 20, 600_000_000_001L));
        assertNull(TvLocation.centre(40, 20, -1));
        assertNull(TvLocation.centre(Double.NaN, 20, 0));
        assertNull(TvLocation.centre(40, Double.NaN, 0));
        assertNull(TvLocation.centre(-85.001, 20, 0));
        assertNull(TvLocation.centre(40, 181, 0));
    }
}

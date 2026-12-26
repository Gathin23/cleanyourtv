package com.gathin.overhead;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RoamerTest {
    private final Roamer r = new Roamer(3, 0);

    @Test
    public void homeIsLeftOnlyAfterTwoQuietMinutes() {
        assertEquals(Roamer.STAY, r.step(0, 0, true, false));
        assertEquals(Roamer.STAY, r.step(119, 0, true, false));
        assertEquals(0, r.step(120, 0, true, false));
    }

    @Test
    public void aPlaneOrAFailedRequestStartsTheWaitAgain() {
        r.step(0, 0, true, false);
        r.step(100, 1, true, false);
        assertEquals(Roamer.STAY, r.step(130, 0, true, false));
        r.step(200, 0, false, false);
        assertEquals(Roamer.STAY, r.step(260, 0, true, false));
        assertEquals(0, r.step(380, 0, true, false));
    }

    @Test
    public void visitsGoRoundAndAnEmptyPlaceIsLeftSooner() {
        r.arrived(0, 0);
        assertEquals(Roamer.STAY, r.step(179, 5, true, false));
        assertEquals(1, r.step(180, 5, true, false));
        r.arrived(1, 200);
        r.step(200, 0, true, false);
        assertEquals(2, r.step(230, 0, true, false));
        r.arrived(2, 240);
        assertEquals(0, r.step(420, 5, true, false));
    }

    @Test
    public void aPlaneAtHomeBringsTheMapBack() {
        r.arrived(1, 0);
        assertEquals(Roamer.HOME, r.step(5, 9, true, true));
        r.arrived(Roamer.HOME, 6);
        assertEquals(Roamer.STAY, r.step(7, 1, true, false));
        r.step(10, 0, true, false);
        assertEquals("the round carries on", 2, r.step(130, 0, true, false));
    }

    @Test
    public void aPlaceThatDoesNotLoadIsSkipped() {
        r.skip(0);
        r.step(0, 0, true, false);
        assertEquals(1, r.step(120, 0, true, false));
    }
}

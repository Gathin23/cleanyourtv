package com.gathin.overhead;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BackoffTest {
    @Test
    public void okPollsEveryFourSeconds() {
        Backoff b = new Backoff();
        assertEquals(4000, b.next(true, 200));
        assertEquals(4000, b.next(true, 200));
    }

    @Test
    public void refusalsWaitAMinuteDoublingToFifteen() {
        Backoff b = new Backoff();
        long[] want = {60_000, 120_000, 240_000, 480_000, 900_000, 900_000, 900_000};
        int[] codes = {429, 403, 429, 400, 429, 429, 404};
        for (int i = 0; i < want.length; i++) assertEquals("step " + i, want[i], b.next(false, codes[i]));
        for (int i = 0; i < 100; i++) assertEquals(900_000, b.next(false, 429)); // no overflow
    }

    @Test
    public void serverAndNetworkErrorsRetrySooner() {
        Backoff b = new Backoff();
        long[] want = {8_000, 16_000, 32_000, 64_000, 120_000, 120_000};
        int[] codes = {503, 0, 500, 0, 502, 0};
        for (int i = 0; i < want.length; i++) assertEquals("step " + i, want[i], b.next(false, codes[i]));
    }

    @Test
    public void anOkResetsBoth() {
        Backoff b = new Backoff();
        b.next(false, 429);
        b.next(false, 429);
        b.next(false, 0);
        assertEquals(4000, b.next(true, 200));
        assertEquals(60_000, b.next(false, 429));
        assertEquals(8_000, b.next(false, 0));
    }
}

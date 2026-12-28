package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AudioClockTest {

    private static final int RATE = 48000;
    private static final long MS = AudioClock.MS, START = 50_000 * MS;

    /** A clock that has heard three readings: frame 0 left at START. */
    static AudioClock steady() {
        AudioClock clock = new AudioClock(RATE);
        for (int i = 1; i <= 3; i++) assertTrue(clock.add(4800L * i, START + 100 * MS * i, 4800L * i + 6000, START + 100 * MS * i + 20 * MS));
        return clock;
    }

    @Test
    public void aMomentIsAnExactFrame() {
        AudioClock clock = steady();
        assertTrue(clock.steady(START + 400 * MS));
        assertEquals(48000, clock.frameAt(START + 1000 * MS));
        assertEquals(48001, clock.frameAt(START + 1000 * MS + 20_833));
        assertEquals(START + 1000 * MS, clock.timeOf(48000));
    }

    @Test
    public void nothingIsKnownAtFirstAndTwoReadingsAreNotEnough() {
        AudioClock clock = new AudioClock(RATE);
        assertFalse(clock.any(START));
        assertFalse("not started", clock.add(0, START, 4800, START));
        clock.add(4800, START + 100 * MS, 9600, START + 110 * MS);
        clock.add(9600, START + 200 * MS, 14400, START + 210 * MS);
        assertTrue(clock.any(START + 210 * MS));
        assertFalse(clock.steady(START + 210 * MS));
    }

    @Test
    public void aWrappedPositionIsUnwrapped() {
        long full = (1L << 32) + 960, written = full + 6000;
        assertEquals(full, AudioClock.unwrap(960, written));
        assertEquals("as a negative int", (1L << 32) - 10, AudioClock.unwrap(-10, written));
        assertEquals(500, AudioClock.unwrap(500, 6500));
        AudioClock clock = new AudioClock(RATE);
        for (int i = 0; i < 3; i++) {
            long at = START + 100 * MS * i, position = (1L << 32) - 4800 + 4800L * i;     // the middle one is exactly 0
            assertTrue(clock.add(position & 0xffffffffL, at, position + 6000, at));
        }
        assertTrue(clock.steady(START + 200 * MS));
        assertEquals((1L << 32) + 4800, clock.frameAt(START + 200 * MS));
    }

    @Test
    public void staleAndRepeatedReadingsAreRefused() {
        AudioClock clock = new AudioClock(RATE);
        assertFalse("four seconds old", clock.add(4800, START, 9600, START + 4000 * MS));
        assertTrue(clock.add(4800, START, 9600, START + 10 * MS));
        assertFalse("the same again", clock.add(4800, START, 9600, START + 110 * MS));
        assertFalse("older", clock.add(4000, START - 20 * MS, 9600, START + 210 * MS));
        AudioClock settled = steady();
        assertTrue(settled.steady(START + 3000 * MS));
        assertFalse("no news for too long", settled.steady(START + 3400 * MS));
    }

    @Test
    public void oneOddReadingChangesNothing() {
        AudioClock clock = steady();
        assertFalse(clock.add(19200, START + 900 * MS, 26000, START + 900 * MS));
        assertEquals(48000, clock.frameAt(START + 1000 * MS));
        assertTrue(clock.add(48000, START + 1000 * MS, 54000, START + 1000 * MS));
        assertTrue(clock.steady(START + 1000 * MS));
    }

    @Test
    public void aLastingJumpIsBelieved() {
        AudioClock clock = steady();
        for (int i = 4; i <= 8; i++) clock.add(4800L * i, START + 100 * MS * i + 150 * MS, 4800L * i + 6000, START + 100 * MS * i + 160 * MS);
        assertEquals("150 ms later than before", 48000 - 7200, clock.frameAt(START + 1000 * MS));
    }

    @Test
    public void aNewOutputStartsFromNothing() {
        AudioClock clock = steady();
        long changed = START + 400 * MS;
        clock.restart(changed);
        assertFalse(clock.any(changed));
        assertFalse("from the old output", clock.add(19000, changed - MS, 26000, changed + MS));
        for (int i = 1; i <= 3; i++) {
            assertFalse(clock.steady(changed + 100 * MS * i));
            clock.add(19200 + 4800L * i, changed + 100 * MS * i + 90 * MS, 99999, changed + 100 * MS * i + 95 * MS);
        }
        assertTrue(clock.steady(changed + 400 * MS));
        assertEquals(changed + 90 * MS, clock.timeOf(19200));
    }

    @Test
    public void unsteadyReadingsAreNotSteady() {
        AudioClock clock = new AudioClock(RATE);
        long[] wobble = {0, 9, 0, 9, 0};
        for (int i = 0; i < 5; i++) clock.add(4800L * (i + 1), START + 100 * MS * i + wobble[i] * MS, 90000, START + 100 * MS * i + 10 * MS);
        assertTrue(clock.any(START + 500 * MS));
        assertFalse(clock.steady(START + 500 * MS));
    }
}

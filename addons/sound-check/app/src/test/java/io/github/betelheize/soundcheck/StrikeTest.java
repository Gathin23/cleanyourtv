package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StrikeTest {

    private static final long MS = AudioClock.MS, START = 50_000 * MS, PERIOD = 16_683_350;
    private final AudioClock clock = AudioClockTest.steady();           // 48 kHz, frame 0 left at START

    @Test
    public void thePictureLandsOnAFrameOfTheScreen() {
        long grid = START + 7 * MS;
        for (long wanted = START + 2000 * MS; wanted < START + 2040 * MS; wanted += MS) {
            long at = Strike.snap(wanted, grid, PERIOD);
            assertEquals(0, (at - grid) % PERIOD);
            assertTrue(at >= wanted && at < wanted + PERIOD);
        }
        assertEquals("already on one", grid, Strike.snap(grid, grid, PERIOD));
        assertEquals("the grid may be ahead", grid - PERIOD, Strike.snap(grid - PERIOD, grid, PERIOD));
    }

    @Test
    public void theSoundIsShiftedFromThePictureToTheExactFrame() {
        for (int shift = -400; shift <= 400; shift += 10) {
            Strike strike = Strike.plan(START + 3000 * MS, START + 2000 * MS, shift, START, 10 * MS, clock, 0);
            assertEquals(START + 3000 * MS, strike.picture);
            assertEquals(shift, strike.shift);
            assertEquals(shift * MS, strike.audio - strike.picture);
            assertEquals(3000 * 48 + shift * 48, strike.frame);
            assertEquals(strike.audio, clock.timeOf(strike.frame));
        }
    }

    @Test
    public void itIsPlannedAtLeastNineTenthsOfASecondAhead() {
        Strike strike = Strike.plan(0, START + 2000 * MS, 0, START, PERIOD, clock, 0);
        assertTrue(strike.picture >= START + 2900 * MS && strike.picture < START + 2900 * MS + PERIOD);
        assertTrue("a drop falls only once it is planned", Light.FALL < Strike.LEAD);
    }

    @Test
    public void ifTheFrameIsAlreadyWrittenPictureAndSoundMoveTogether() {
        long firstFree = 48 * 2700;                                     // 2.7 s written; the early ring wants 2.5 s
        Strike strike = Strike.plan(0, START + 2000 * MS, -400, START, PERIOD, clock, firstFree);
        assertTrue(strike.frame >= firstFree);
        assertTrue(strike.frame < firstFree + 2 * 801);
        assertEquals(-400 * MS, strike.audio - strike.picture);
        assertEquals(0, (strike.picture - START) % PERIOD);
    }

    @Test
    public void afterAChangeOfOutputTheSameMomentIsAnotherFrame() {
        long changed = START + 400 * MS;
        long before = Strike.plan(START + 3000 * MS, changed, 0, START, MS, clock, 0).frame;
        clock.restart(changed);
        for (int i = 1; i <= 3; i++) clock.add(4800L * (4 + i), changed + 100 * MS * i + 180 * MS, 99999, changed + 100 * MS * i + 190 * MS);
        long after = Strike.plan(START + 3000 * MS, changed + 600 * MS, 0, START, MS, clock, 0).frame;
        assertEquals("180 ms more on the way", before - 180 * 48, after);
    }

    @Test
    public void itIsOverWhenBothHaveBegun() {
        Strike late = Strike.plan(START + 3000 * MS, START + 2000 * MS, 300, START, 10 * MS, clock, 0);
        assertFalse(late.over(START + 3200 * MS));
        assertTrue(late.over(START + 3300 * MS));
    }

    @Test
    public void movedItKeepsItsPictureAndRingsWhereItWouldHaveBeenPlanned() {
        Strike strike = Strike.plan(START + 3000 * MS, START + 2000 * MS, -200, START, 10 * MS, clock, 0);
        strike.trust = Timing.Trust.GUESSED;
        Strike moved = strike.moved(130, 48000), planned = Strike.plan(START + 3000 * MS, START + 2000 * MS, 130, START, 10 * MS, clock, 0);
        assertEquals(planned.picture, moved.picture);
        assertEquals(planned.audio, moved.audio);
        assertEquals(planned.frame, moved.frame);
        assertEquals(130, moved.shift);
        assertEquals(Timing.Trust.GUESSED, moved.trust);
    }
}

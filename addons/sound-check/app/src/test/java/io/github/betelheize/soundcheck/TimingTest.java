package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** A stream whose output takes 80 ms: position p leaves the mixer at START + p, and is heard 80 ms later. */
public class TimingTest {

    private static final long MS = AudioClock.MS, START = 50_000 * MS, DELAY = 80 * MS;
    private final Timing timing = new Timing(48000);

    private static long frames(long nanos) {
        return Math.max(0, nanos * 48 / MS);
    }

    /** One look at the stream so many milliseconds after its start; the TV reports nothing, or a time off by this. */
    private void look(int ms, boolean reports, long off) {
        long now = START + ms * MS, written = frames(ms * MS) + 4800;
        if (reports) timing.report(frames(ms * MS - DELAY), now + off, written, now);
        timing.position((int) frames(ms * MS), written, now);
    }

    private Strike plan(int ms) {
        long now = START + ms * MS;
        return timing.plan(timing.trust(now), 0, now, 0, START, 16 * MS, 0);
    }

    /** How long after its plan the ring of a strike is really heard. */
    private static long wrong(Strike strike) {
        return Math.round(START + DELAY + strike.frame * 1e9 / 48000 - strike.audio) / MS;
    }

    @Test
    public void reportsThatComeLateTakeOverFromTheGuess() {
        assertNull("not started", timing.trust(START));
        timing.restart(START);
        for (int ms = 100; ms <= 3400; ms += 100) {
            look(ms, false, 0);
            assertEquals(ms < 3000 ? null : Timing.Trust.GUESSED, timing.trust(START + ms * MS));
        }
        Strike guessed = plan(3400);
        assertEquals("a guess leaves the output's own delay out", 80, wrong(guessed));
        assertTrue("nothing better yet", timing.good(guessed, START + 3400 * MS));
        for (int ms = 3500; ms <= 3900; ms += 100) look(ms, true, 0);
        assertEquals(Timing.Trust.STEADY, timing.trust(START + 3900 * MS));
        assertFalse("a better one is to be had", timing.good(guessed, START + 3900 * MS));
        Strike told = plan(3900);
        assertEquals(0, wrong(told));
        assertTrue(timing.good(told, START + 3900 * MS));
    }

    @Test
    public void oneOddReportLongAfterTheStartIsWaitedOutNotHeldAgainstTheTv() {
        timing.restart(START);
        for (int ms = 100; ms <= 9000; ms += 100) {
            look(ms, true, ms == 5000 ? 9 * MS : 0);
            Timing.Trust trust = timing.trust(START + ms * MS);
            if (ms >= 400) assertTrue("at " + ms + ": " + trust, trust == Timing.Trust.STEADY || trust == null && ms >= 5000 && ms < 5500);
        }
    }

    @Test
    public void reportsThatNeverAgreeAreUsedAfterThreeSeconds() {
        timing.restart(START);
        for (int ms = 100; ms <= 3200; ms += 100) look(ms, true, ms % 200 == 0 ? 9 * MS : 0);
        assertEquals(Timing.Trust.UNSTEADY, timing.trust(START + 3200 * MS));
        assertTrue(Math.abs(wrong(plan(3200))) <= 9);
    }

    @Test
    public void aMisplacedRingDoesNotCountUnlessTheyAllAre() {
        timing.restart(START);
        for (int ms = 100; ms <= 1000; ms += 100) look(ms, true, 0);
        long now = START + 1000 * MS;
        for (int i = 0; i < 3; i++) {
            Strike strike = plan(1000);
            timing.judge(strike, strike.audio + 60 * MS);
            assertEquals("the third in a row: this TV will not do better", i == 2, timing.good(strike, now));
        }
        assertEquals(Timing.Trust.UNSTEADY, timing.trust(now));
        Strike right = plan(1000);
        timing.judge(right, right.audio + 5 * MS);
        assertEquals(Timing.Trust.STEADY, timing.trust(now));
        assertFalse(right.misplaced);
    }

    @Test
    public void aLandingShownLateCountsNoMoreThanABellRungLate() {
        timing.restart(START);
        for (int ms = 100; ms <= 1000; ms += 100) look(ms, true, 0);
        long now = START + 1000 * MS;
        for (int i = 0; i < 3; i++) {
            Strike strike = plan(1000);
            strike.shown = strike.picture + 17 * MS;
            timing.judge(strike, strike.audio);
            assertEquals("the third in a row: this TV will not do better", i == 2, timing.good(strike, now));
            assertEquals("and the result says so", Timing.Trust.UNSTEADY, strike.trust);
        }
        for (long shown : new long[] {-1, 0, 1}) {
            Strike strike = plan(1000);
            strike.shown = shown == 1 ? strike.picture - 3 * MS : shown;
            timing.judge(strike, strike.audio);
            assertFalse("unseen, unknown or on time", strike.misplaced);
        }
    }

    @Test
    public void afterAGapAllIsLearnedAnew() {
        timing.restart(START);
        for (int ms = 100; ms <= 5000; ms += 100) look(ms, true, 0);
        timing.restart(START + 5000 * MS);
        assertNull(timing.trust(START + 5000 * MS));
        look(5100, true, 0);
        look(5200, true, 0);
        assertNull("the patience starts again too", timing.trust(START + 5200 * MS));
        look(5300, true, 0);
        assertEquals(Timing.Trust.STEADY, timing.trust(START + 5300 * MS));
    }
}

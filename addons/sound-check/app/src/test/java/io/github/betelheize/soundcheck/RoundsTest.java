package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class RoundsTest {

    private static final long MS = AudioClock.MS, START = 50_000 * MS;

    private static Rounds answered(int first, int second) {
        Rounds rounds = new Rounds(new Random(1));
        for (int to : new int[] {first, second}) {
            while (rounds.shift() != to) rounds.nudge(to > rounds.shift() ? 1 : -1, 0);
            rounds.accept(Timing.Trust.STEADY);
        }
        return rounds;
    }

    @Test
    public void oneRoundStartsEarlyAndOneLateInEitherOrder() {
        Random random = new Random(7);
        int earlyFirst = 0;
        java.util.Set<Integer> amounts = new java.util.HashSet<>();
        for (int i = 0; i < 400; i++) {
            Rounds rounds = new Rounds(random);
            int first = rounds.shift();
            rounds.accept(Timing.Trust.STEADY);
            int second = rounds.shift();
            assertTrue(first * second < 0);
            for (int start : new int[] {first, second}) {
                assertTrue(Math.abs(start) >= 200 && Math.abs(start) <= 320);
                assertEquals(0, start % 10);
                amounts.add(Math.abs(start));
            }
            if (first < 0) earlyFirst++;
        }
        assertTrue(earlyFirst > 150 && earlyFirst < 250);
        assertEquals(13, amounts.size());
    }

    @Test
    public void leavingItAloneIsNotSure() {
        Rounds rounds = new Rounds(new Random(5));
        rounds.accept(Timing.Trust.STEADY);
        rounds.accept(Timing.Trust.STEADY);
        assertTrue(rounds.over());
        assertFalse(rounds.sure());
    }

    @Test
    public void theAnswerIsTheMean() {
        Rounds rounds = answered(-100, -130);
        assertEquals(-115, rounds.meanShift(), 0);
        assertTrue(rounds.sure());
        assertFalse(rounds.atEdge());
    }

    @Test
    public void moreThanEightyApartIsNotSure() {
        assertTrue(answered(40, -40).sure());
        assertFalse(answered(50, -40).sure());
        assertEquals(90, answered(50, -40).apart());
    }

    @Test
    public void theEndOfTheRangeIsMarked() {
        assertTrue(answered(-400, -380).atEdge());
    }

    @Test
    public void nothingMovesOnceItIsOver() {
        Rounds rounds = answered(0, 0);
        rounds.nudge(1, 0);
        rounds.accept(Timing.Trust.STEADY);
        assertEquals(0, rounds.shift());
        assertEquals(2, rounds.round());
    }

    private static Strike strike(long picture, int shift) {
        return Strike.plan(picture, picture - 1000 * MS, shift, START, MS, AudioClockTest.steady(), 0);
    }

    @Test
    public void okCountsOnlyForADropHeardWithTheSoundWhereItIs() {
        Rounds rounds = new Rounds(new Random(1));
        long first = START + 3000 * MS, second = START + 5400 * MS;
        assertFalse(rounds.canAccept(first));
        int start = rounds.shift();
        rounds.planned(strike(first, start));
        assertFalse("still falling", rounds.canAccept(first - MS));
        assertTrue(rounds.canAccept(first + 400 * MS));
        rounds.nudge(1, 0);
        assertFalse("moved since", rounds.canAccept(first + 400 * MS));
        rounds.planned(strike(second, rounds.shift()));
        assertFalse("planned, not heard", rounds.canAccept(second - 500 * MS));
        assertTrue(rounds.canAccept(second + 400 * MS));
    }

    @Test
    public void theNextDropBeingPlannedDoesNotTakeTheLastOneAway() {
        Rounds rounds = new Rounds(new Random(1));
        long first = START + 3000 * MS;
        rounds.planned(strike(first, rounds.shift()));
        rounds.planned(strike(first + 2400 * MS, rounds.shift()));
        assertTrue(rounds.canAccept(first + 1600 * MS));
        assertNotNull(rounds.heard(first + 1600 * MS));
        rounds.accept(Timing.Trust.STEADY);
        assertNull("the second round needs a drop of its own", rounds.heard(first + 9000 * MS));
    }

    @Test
    public void aDropWhoseBellWasMovedCountsForTheNewPlace() {
        Rounds rounds = new Rounds(new Random(1));
        long at = START + 3000 * MS;
        Strike strike = strike(at, rounds.shift());
        rounds.planned(strike);
        rounds.nudge(1, 0);
        rounds.moved(strike.moved(rounds.shift(), 48000));
        assertTrue(rounds.canAccept(at + 400 * MS));
        rounds.accept(Timing.Trust.STEADY);
        assertFalse("nothing of the new round heard", rounds.canAccept(at + 9000 * MS));
        rounds.moved(strike.moved(rounds.shift(), 48000));
        assertTrue(rounds.canAccept(at + 400 * MS));
    }

    @Test
    public void theResultIsAsRoughAsItsWorstAnswer() {
        Rounds rounds = new Rounds(new Random(1));
        rounds.accept(Timing.Trust.UNSTEADY);
        rounds.accept(Timing.Trust.STEADY);
        assertEquals(Timing.Trust.UNSTEADY, rounds.trust());
        assertTrue(rounds.untouched());
        assertFalse(answered(0, 0).untouched());
        assertEquals(Timing.Trust.STEADY, answered(0, 0).trust());
    }
}

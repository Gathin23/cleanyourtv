package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class PageTest {

    private final Page page = new Page((string, args) -> string + (args.length == 0 ? "" : "/" + args[0]));

    private static Rounds answered(Timing.Trust trust, int first, int second) {
        Rounds rounds = new Rounds(new Random(1));
        for (int to : new int[] {first, second}) {
            while (rounds.shift() != to) rounds.nudge(to > rounds.shift() ? 1 : -1, 0);
            rounds.accept(trust);
        }
        return rounds;
    }

    private String title(int first, int second) {
        page.together(answered(Timing.Trust.STEADY, first, second), 0);
        return page.text[0];
    }

    @Test
    public void playedEarlyToMatchMeansTheSoundIsLate() {
        assertEquals(R.string.result_late + "/150", title(-140, -160));
        assertEquals(R.string.result_early + "/100", title(100, 100));
        assertEquals(R.string.result_early_slight + "/80", title(80, 80));
        assertEquals(R.string.result_late_slight + "/60", title(-60, -60));
        assertEquals("" + R.string.result_together, title(40, 40));
        assertEquals(R.string.try_usual + "/40", page.text[1]);
        assertEquals("" + R.string.result_together, title(10, -20));
        assertEquals(R.string.result_unsure + "/180", title(-60, 120));
        assertEquals(R.string.result_late_edge + "/400", title(-400, -400));
    }

    @Test
    public void everyPageFitsAndNamesItsFocus() {
        for (Sides.Verdict verdict : Sides.Verdict.values()) {
            page.sides(verdict, 1);
            assertTrue(page.lines < Page.MOST);
            assertEquals("" + R.string.done, page.text[page.marked]);
        }
        title(-140, -160);
        assertEquals("" + R.string.again, page.text[page.marked]);
        fits();
        title(-60, 120);
        fits();
        page.together(answered(Timing.Trust.UNSTEADY, 40, 140), 0);
        fits();
    }

    private void fits() {
        for (int i = 0; i < page.lines; i++) {
            assertTrue(page.y[i] <= 1026 && page.y[i] - page.size[i] >= 54);
            assertTrue(Math.abs(page.x[i]) + page.widest[i] / 2 <= 864);
            assertTrue("large enough for three metres", page.size[i] >= 34);
        }
    }

    private int places(int string) {
        int n = 0;
        for (int i = 0; i < page.lines; i++) if (page.text[i].equals("" + string)) n++;
        return n;
    }

    @Test
    public void roughTimingIsSaidBesideTheLineAboutHdmi() {
        page.together(answered(Timing.Trust.UNSTEADY, -200, -180), 1);
        assertEquals(R.string.result_late + "/190", page.text[0]);
        assertEquals(1, places(R.string.rough));
        assertEquals(1, places(R.string.scope));
        title(-200, -180);
        assertEquals(0, places(R.string.rough));
    }

    @Test
    public void aGuessedTimingBlamesNobody() {
        page.together(answered(Timing.Trust.GUESSED, -200, -200), 1);
        assertEquals("" + R.string.result_untimed, page.text[0]);
        assertEquals("" + R.string.try_untimed, page.text[1]);
        assertEquals(1, places(R.string.scope));
    }

    @Test
    public void whoeverHeardNothingIsToldAboutTheVolume() {
        Rounds rounds = new Rounds(new Random(1));
        rounds.accept(Timing.Trust.STEADY);
        rounds.accept(Timing.Trust.STEADY);
        page.together(rounds, 0);
        assertEquals("" + R.string.try_untouched, page.text[1]);
        title(-60, 120);
        assertEquals("" + R.string.try_unsure, page.text[1]);
    }

    @Test
    public void everyRingOfAnUnsureResultHasItsName() {
        title(-60, 120);
        assertEquals(1, places(R.string.picture));
        assertEquals(2, places(R.string.sound));
        title(0, 120);
        assertEquals("one of them is where the picture is", 1, places(R.string.both));
        assertEquals(1, places(R.string.sound));
        title(-100, -200);
        assertEquals("too close for two names", 1, places(R.string.sound));
    }

    @Test
    public void theChoicesComeOnlyWithAFocus() {
        page.sides(Sides.Verdict.RIGHT_WAY, -1);
        assertEquals(-1, page.marked);
        assertEquals(0, places(R.string.done));
        page.sides(Sides.Verdict.RIGHT_WAY, 1);
        assertEquals(1, places(R.string.done));
    }
}

package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class LipSyncTest {

    /** A TV whose sound takes this much longer than its picture, and a viewer who hears exactly. */
    private static double answerOn(int tvSoundLateBy) {
        // At the viewer the sound is (shift + tvSoundLateBy) after the picture; together means that is 0.
        int shift = -tvSoundLateBy;
        return LipSync.lateness(shift);
    }

    @Test
    public void workedExamples() {
        // The sound bar adds 150 ms: the app had to play the bell 150 ms early, so the sound is late.
        assertEquals(150, answerOn(150), 0);
        assertEquals(LipSync.LATE, LipSync.of(answerOn(150)));
        // The picture is worked on for 100 ms and the sound is not: the bell had to wait, so the sound is early.
        assertEquals(-100, answerOn(-100), 0);
        assertEquals(LipSync.EARLY, LipSync.of(answerOn(-100)));
        assertEquals(LipSync.TOGETHER, LipSync.of(answerOn(0)));
    }

    @Test
    public void fromTheKeysToTheResult() {
        Rounds rounds = new Rounds(new Random(3));
        while (!rounds.over()) {
            while (rounds.shift() > -200) rounds.nudge(-1, 0);           // Left, "earlier"
            while (rounds.shift() < -200) rounds.nudge(1, 0);
            rounds.accept(Timing.Trust.STEADY);
        }
        assertEquals(LipSync.LATE, LipSync.of(LipSync.lateness(rounds.meanShift())));
        assertTrue("the sound's ring is on the side of the Right key, which is later", Page.gap(200) > 0);
        assertTrue(Page.gap(-200) < 0);
        assertEquals(0, Page.gap(20), 0);
    }

    @Test
    public void thresholdsAreNotTheSameOnBothSides() {
        assertEquals(LipSync.TOGETHER, LipSync.of(20));
        assertEquals(LipSync.TOGETHER, LipSync.of(-20));
        assertEquals(LipSync.SLIGHTLY_LATE, LipSync.of(25));
        assertEquals(LipSync.SLIGHTLY_LATE, LipSync.of(125));
        assertEquals(LipSync.LATE, LipSync.of(130));
        assertEquals(LipSync.AS_USUAL, LipSync.of(-25));
        assertEquals(LipSync.AS_USUAL, LipSync.of(-60));
        assertEquals(LipSync.SLIGHTLY_EARLY, LipSync.of(-65));
        assertEquals(LipSync.SLIGHTLY_EARLY, LipSync.of(-85));
        assertEquals(LipSync.EARLY, LipSync.of(-90));
    }

    @Test
    public void theNumberShownIsToTheNearestTenAndNeverSigned() {
        assertEquals(150, LipSync.shown(145));
        assertEquals(150, LipSync.shown(-150));
        assertEquals(0, LipSync.shown(0));
        assertEquals(0, LipSync.lateness(0), 0);
    }

    /** Many a viewer feels sound a few hundredths of a second late as together: this is what a TV then looks like. */
    @Test
    public void aViewersOwnLeaningIsNotBlamedOnTheTv() {
        assertEquals("the middle of what the Recommendation says goes unnoticed", 40, LipSync.USUAL);
        for (int leaning = -20; leaning <= 60; leaning++) {
            LipSync said = LipSync.of(LipSync.lateness(leaning));
            assertTrue(leaning + ": " + said, said == LipSync.TOGETHER || said == LipSync.AS_USUAL);
            assertTrue(LipSync.fine(LipSync.lateness(leaning)));
        }
        for (int early = 0; early <= 45; early++) {
            assertTrue("a gap nobody notices", LipSync.of(LipSync.lateness(early + LipSync.USUAL)) != LipSync.EARLY);
        }
        for (int late = 0; late <= 125; late++) assertTrue(LipSync.of(late) != LipSync.LATE);
    }
}

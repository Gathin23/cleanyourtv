package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class NumberShowTest {
    @Test
    public void comesAndGoesSlowlyAndTakesOverForAMinute() {
        NumberShow s = new NumberShow(false, new Random(8));
        float numbers = s.numbers();
        float picture = s.picture();
        float main = 0;
        float longest = 0;
        boolean behind = false;
        boolean gone = false;
        for (int f = 0; f < 60 * 60 * 20; f++) {
            s.update(1 / 60f);
            assertTrue(Math.abs(s.numbers() - numbers) < 0.004f);
            assertTrue(Math.abs(s.picture() - picture) < 0.004f);
            numbers = s.numbers();
            picture = s.picture();
            assertTrue(numbers + picture > 0.99f);
            main = numbers == 1f && picture == 0f ? main + 1 / 60f : 0;
            longest = Math.max(longest, main);
            behind |= numbers == NumberShow.BEHIND && picture == 1f;
            gone |= longest > 0 && numbers == 0f;
        }
        assertTrue("" + longest, longest > 59f);
        assertTrue(behind && gone);
    }

    @Test
    public void onlyShowsNothingElse() {
        NumberShow s = new NumberShow(true, new Random(8));
        for (int f = 0; f < 60 * 300; f++) s.update(1 / 60f);
        assertEquals(1f, s.numbers(), 0f);
        assertEquals(0f, s.picture(), 0f);
    }
}

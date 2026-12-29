package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class LightTest {

    private static final long MS = AudioClock.MS, START = 50_000 * MS;

    @Test
    public void theDropTouchesTheWaterAtTheStrikeHoweverFewFramesAreDrawn() {
        for (long step : new long[] {16 * MS, 40 * MS, 333 * MS}) {
            Light light = new Light();
            light.at(START);
            light.fall(START + 1000 * MS, 0);
            for (long t = START; t < START + 1000 * MS; t += step) light.at(t);
            light.at(START + 1000 * MS - MS);
            assertTrue(light.drop[1] > 0 && light.drop[1] < .01f);
            assertTrue(light.drop[3] > 0);
            assertEquals(0, light.flash[2], 0);
            assertEquals(0, light.ring[3], 0);
            light.at(START + 1000 * MS);
            assertEquals("no drop in the air", 0, light.drop[3], 0);
            assertTrue("the flash is brightest now", light.flash[2] > 1.8f);
            assertEquals(1, light.ring[3], 0);
        }
    }

    @Test
    public void itFallsFasterAndFaster() {
        float before = Light.height(.85f), gone = 0;
        for (float toGo = .80f; toGo > -.01f; toGo -= .05f) {
            float now = Light.height(toGo);
            assertTrue(before - now > gone);
            gone = before - now;
            before = now;
        }
        assertEquals(0, Light.height(0), 0);
    }

    @Test
    public void aDropCalledOffLeavesNoRing() {
        Light light = new Light();
        light.at(START);
        light.fall(START + 1000 * MS, -1);
        light.at(START + 500 * MS);
        light.fall(START + 1500 * MS, 1);
        light.at(START + 1100 * MS);
        for (int i = 0; i < Light.RINGS; i++) assertEquals(0, light.ring[4 * i + 3], 0);
        light.at(START + 1600 * MS);
        assertEquals(1, light.ring[4], 0);
        assertEquals(1, light.ring[7], 0);
    }

    @Test
    public void withAnimationsOffTheSwellStandsStillAndTheDropDoesNot() {
        Light light = new Light();
        light.calm(true);
        light.at(START);
        float swell = light.phase[0];
        light.fall(START + 800 * MS, 0);
        light.at(START + 300 * MS);
        float high = light.drop[1];
        light.at(START + 600 * MS);
        assertEquals(swell, light.phase[0], 0);
        assertTrue(light.drop[1] < high);
    }

    /** The strike is planned some 57 frames ahead with the period the TV claims; the real frames come a hair off. */
    @Test
    public void theLandingShowsOnTheFrameNearestToThePlanWhateverTheScreenReallyDoes() {
        long said = Math.round(1e9 / 60);
        Random random = new Random(5);
        for (double hertz : new double[] {60, 60.001, 60.006, 59.994, 59.94}) {
            for (int turn = 0; turn < 500; turn++) {
                double real = 1e9 / hertz, first = START + random.nextInt(20_000_000);
                Light light = new Light();
                light.frames(said);
                light.fall(Strike.snap(Math.round(first) + Strike.LEAD, Math.round(first), said), 0);
                int landing = (int) ((Strike.LEAD + said - 1) / said), seen = -1;
                for (int n = 1; seen < 0; n++) {
                    light.at(Math.round(first + n * real + random.nextGaussian() * 20_000));
                    if (light.flash[2] == 0) {
                        assertEquals("nothing of it yet", 0, light.ring[3] + light.flash[3], 0);
                        continue;
                    }
                    seen = n;
                    assertEquals("the drop is down", 0, light.drop[3], 0);
                    assertEquals("the ring begins", 1, light.ring[3], 0);
                    assertTrue("the crown too", light.flash[3] > .9f);
                }
                assertEquals(hertz + " Hz", landing, seen);
            }
        }
    }

    @Test
    public void aDropTakenBackGoesOutAndMakesNoRing() {
        Light light = new Light();
        light.at(START);
        light.fall(START + 800 * MS, 0);
        light.at(START + 500 * MS);
        light.forget();
        light.at(START + 560 * MS);
        assertTrue("not all at once", light.drop[3] > 0 && light.drop[3] < 1);
        for (int ms = 700; ms < 1200; ms += 16) {
            light.at(START + ms * MS);
            assertEquals(0, light.drop[3] + light.flash[2] + light.flash[3] + light.ring[3], 0);
        }
        light.fall(START + 2000 * MS, 0);
        light.at(START + 2000 * MS);
        light.forget();
        light.at(START + 2016 * MS);
        assertTrue("one that has landed stays", light.flash[2] > 1 && light.ring[7] > 0);
    }
}

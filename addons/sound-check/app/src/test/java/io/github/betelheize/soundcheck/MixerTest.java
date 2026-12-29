package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class MixerTest {

    private static final float[] ONES = new float[1000];

    static {
        Arrays.fill(ONES, .5f);
    }

    private static short[] run(Mixer mixer, int blocks) {
        short[] all = new short[blocks * 960], block = new short[960];
        for (int b = 0; b < blocks; b++) {
            mixer.next(block);
            System.arraycopy(block, 0, all, b * 960, 960);
        }
        return all;
    }

    @Test
    public void aRingBeginsOnItsFrameWhateverTheBlock() {
        for (int frame : new int[] {0, 1, 479, 480, 777, 1440}) {
            Mixer mixer = new Mixer();
            assertTrue(mixer.ring(ONES, frame, 1, 0));
            short[] out = run(mixer, 8);
            for (int i = 0; i < out.length / 2; i++) {
                assertEquals("frame " + i, i >= frame && i < frame + ONES.length, out[2 * i] != 0);
                assertEquals("the other side is silent", 0, out[2 * i + 1]);
            }
        }
    }

    @Test
    public void aFrameAlreadyWrittenIsRefused() {
        Mixer mixer = new Mixer();
        run(mixer, 2);
        assertEquals(960, mixer.done());
        assertFalse(mixer.ring(ONES, 959, 1, 1));
        assertTrue(mixer.ring(ONES, 960, 1, 1));
    }

    @Test
    public void aBusyMixerRefusesAndFreesItselfAgain() {
        Mixer mixer = new Mixer();
        for (int i = 0; i < 6; i++) assertTrue(mixer.ring(ONES, 0, .1f, .1f));
        assertFalse(mixer.ring(ONES, 0, 1, 1));
        run(mixer, 3);
        assertTrue(mixer.ring(ONES, mixer.done(), 1, 1));
    }

    @Test
    public void manyAtOnceNeverReachFullScaleAndNeverTurnOver() {
        Mixer mixer = new Mixer();
        float[] up = new float[1000];
        for (int i = 0; i < up.length; i++) up[i] = i / 999f;
        for (int i = 0; i < 6; i++) mixer.ring(up, 0, 1, -1);
        short[] out = run(mixer, 2);
        for (int i = 1; i < 960; i++) {
            assertTrue(out[2 * i] >= out[2 * i - 2] && out[2 * i] < Short.MAX_VALUE);
            assertTrue(out[2 * i + 1] <= out[2 * i - 1] && out[2 * i + 1] > Short.MIN_VALUE);
        }
    }

    @Test
    public void oneRingIsNotBentAndTwoAlmostNot() {
        assertEquals(Math.round(.5f * 32766), Mixer.sample(.5f));
        assertEquals(Math.round(-.8f * 32766), Mixer.sample(-.8f));
        assertTrue(Mixer.sample(2 * Bell.PEAK) > .9f * 32766);
        assertEquals(0, Mixer.sample(0));
    }

    @Test
    public void forgettingKeepsWhatAlreadySounds() {
        Mixer mixer = new Mixer();
        mixer.ring(ONES, 0, 1, 1);
        mixer.ring(ONES, 2000, 1, 1);
        run(mixer, 1);
        mixer.forget();
        short[] out = run(mixer, 8);
        assertTrue(out[0] != 0);
        assertEquals("the one to come is gone", 0, out[2 * (2000 - 480) + 20]);
    }

    @Test
    public void aRingIsMovedOnlyWhileBothPlacesAreStillToCome() {
        Mixer mixer = new Mixer();
        mixer.ring(ONES, 1500, 1, 1);
        run(mixer, 1);
        assertFalse("written already", mixer.move(1500, 479));
        assertFalse("no such ring", mixer.move(1501, 2000));
        assertTrue(mixer.move(1500, 600));
        short[] out = run(mixer, 1);
        assertEquals(0, out[2 * (599 - 480)]);
        assertTrue(out[2 * (600 - 480)] != 0);
        assertFalse("it has begun", mixer.move(600, 3000));
        assertFalse(mixer.forget());
        mixer.ring(ONES, 5000, 1, 1);
        assertTrue(mixer.forget());
    }
}

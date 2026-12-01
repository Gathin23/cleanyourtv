package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SceneTest {
    @Test
    public void versionsLastAboutAsLongAsUsualWithRealDifferences() {
        Random r = new Random(1);
        float sum = 0;
        int brief = 0;
        int long0 = 0;
        for (int i = 0; i < 4000; i++) {
            float t = Scene.lasting(r, 10f);
            assertTrue(t >= 4f && t <= 24f);
            sum += t;
            if (t < 6f) brief++;
            if (t > 18f) long0++;
        }
        assertEquals(11f, sum / 4000, 1f);
        assertTrue(brief > 400 && long0 > 400);
    }
}

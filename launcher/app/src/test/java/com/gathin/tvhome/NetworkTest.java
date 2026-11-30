package com.gathin.tvhome;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class NetworkTest {
    @Test
    public void itGrowsWithTheMusicAndStaysTogether() {
        for (int seed = 0; seed < 8; seed++) {
            Network n = new Network(new Random(seed));
            for (int i = 0; i < 60 * 40; i++) n.update(1 / 60f, 0.1f, 0.1f, i % 60 == 0, 0.4f);
            int quiet = n.count();
            for (int i = 0; i < 60 * 40; i++) n.update(1 / 60f, 0.9f, 0.8f, i % 20 == 0, 0.9f);
            int busy = n.count();
            assertTrue(quiet + " " + busy, quiet < 35 && busy > 70);
            for (float p : n.pos) assertTrue("" + p, Math.abs(p) < 4f);
            for (float h : n.heat) assertTrue(h >= 0f && h < 6f);
        }
    }

    @Test
    public void aBoltGoesAlongLinks() {
        Network n = new Network(new Random(5));
        for (int i = 0; i < 60 * 60; i++) {
            boolean beat = i % 25 == 0;
            n.update(1 / 60f, 0.7f, 0.5f, beat, 0.9f);
            if (!beat) continue;
            assertTrue(n.boltLength >= 1 && n.boltLength <= Network.MAX);
            for (int k = 0; k + 1 < n.boltLength; k++) {
                assertTrue(n.distance(n.bolt[k], n.bolt[k + 1]) < Network.REACH + 0.1f);
            }
        }
    }
}

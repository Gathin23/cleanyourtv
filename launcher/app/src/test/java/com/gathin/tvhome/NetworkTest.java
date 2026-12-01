package com.gathin.tvhome;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class NetworkTest {
    @Test
    public void itGrowsWithTheMusicAndStaysTogether() {
        for (int seed = 0; seed < 8; seed++) {
            Network n = new Network(new Random(seed));
            n.show(Network.FREE, 1000f);
            for (int i = 0; i < 60 * 40; i++) n.update(1 / 60f, 0.1f, 0.1f, i % 60 == 0, 0.4f, false);
            int quiet = n.count();
            for (int i = 0; i < 60 * 40; i++) {
                n.update(1 / 60f, 0.9f, 0.8f, i % 20 == 0, 0.9f, false);
                // The drop makes it something else, and a small city has few points.
                if (n.shape() != Network.FREE) n.show(Network.FREE, 1000f);
            }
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
            n.update(1 / 60f, 0.7f, 0.5f, beat, 0.9f, false);
            if (!beat) continue;
            if (n.shape() == Network.TWO || n.shape() == Network.CITY) continue;
            assertTrue(n.boltLength >= 1 && n.boltLength <= Network.MAX);
            for (int k = 0; k + 1 < n.boltLength; k++) {
                assertTrue(n.distance(n.bolt[k], n.bolt[k + 1]) < Network.REACH + 0.2f);
            }
        }
    }

    @Test
    public void everyFormIsTakenUpAndKept() {
        for (int shape = 1; shape < Network.FORMS; shape++) {
            Network n = new Network(new Random(shape));
            n.show(shape, 1000f);
            java.util.Arrays.fill(n.towers, 0.6f);
            for (int i = 0; i < 60 * 20; i++) n.update(1 / 60f, 0.5f, 0.3f, i % 30 == 0, 0.6f, false);
            assertTrue(shape + " " + n.count(), n.count() >= (shape == Network.CITY ? 30 : 60));
            float mean = 0;
            for (int i = 0; i < Network.MAX; i++) {
                for (int k = 0; k < 3; k++) assertTrue(Math.abs(n.pos[i * 3 + k]) < 2.7f);
                mean += Math.hypot(Math.hypot(n.pos[i * 3], n.pos[i * 3 + 1]), n.pos[i * 3 + 2]) * n.grown[i];
            }
            float all = 0;
            for (float g : n.grown) all += g;
            mean /= all;
            assertTrue(shape + " " + mean, mean > 0.5f && mean < 1.8f);
            // Nothing hangs loose: most points have others within reach, but for the tips of a tree.
            int lonely = 0;
            for (int a = 0; a < Network.MAX; a++) {
                int near = 0;
                for (int b = 0; b < Network.MAX; b++) if (a != b && n.grown[a] > 0.5f && n.grown[b] > 0.5f && (n.distance(a, b) < n.reach() * 1.05f || n.tie(a, b) > 0)) near++;
                if (n.grown[a] > 0.5f && near < 2) lonely++;
            }
            assertTrue(shape + " lonely " + lonely, lonely < (shape == Network.TREE ? 90 : 8));
        }
    }

    @Test
    public void aDropBurstsItAndSteadyMusicDoesNot() {
        Network n = new Network(new Random(2));
        for (int i = 0; i < 60 * 40; i++) n.update(1 / 60f, 0.6f, 0.5f, i % 21 == 0, 0.8f, false);
        int steady = n.drops();
        for (int i = 0; i < 60 * 12; i++) n.update(1 / 60f, 0.12f, 0.1f, false, 0f, false);
        assertTrue(n.drops() == steady);
        for (int i = 0; i < 60 * 3; i++) n.update(1 / 60f, 0.85f, 0.9f, i % 21 == 0, 1f, false);
        assertTrue(steady <= 1 && n.drops() == steady + 1);
        for (float p : n.pos) assertTrue("" + p, Math.abs(p) < 5f);
    }

    @Test
    public void inAHurryEveryFormComesUp() {
        Network n = new Network(new Random(2));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 60 * 110; i++) {
            n.update(1 / 60f, 0.6f, 0.5f, i % 24 == 0, 0.7f, true);
            seen.add(n.shape());
            for (int k = 0; k < n.packets; k++) assertTrue(n.packetAt[k] >= 0f && n.packetAt[k] < 1.5f);
        }
        assertTrue("" + seen, seen.size() == Network.FORMS);
    }

    @Test
    public void lightningCrossesBetweenTwoNetworksAndADropMakesThemOne() {
        Network n = new Network(new Random(4));
        n.show(Network.TWO, 1000f);
        int crossed = 0;
        for (int i = 0; i < 60 * 20; i++) {
            n.update(1 / 60f, 0.3f, 0.3f, i % 30 == 0, 0.7f, false);
            if (i > 60 * 8 && i % 30 == 0 && n.boltLength == 2 && n.bolt[0] % 2 != n.bolt[1] % 2) crossed++;
        }
        assertTrue("" + crossed, crossed > 15);
        for (int i = 0; i < 60 * 10; i++) n.update(1 / 60f, 0.1f, 0.1f, false, 0f, false);
        for (int i = 0; i < 60 * 2; i++) n.update(1 / 60f, 0.9f, 0.9f, i % 21 == 0, 1f, false);
        assertTrue(n.shape() == Network.GLOBE);
    }

    @Test
    public void aTreeHoldsTogetherAndIsAnotherEachTime() {
        Network n = new Network(new Random(4));
        java.util.Set<Float> tips = new java.util.HashSet<>();
        for (int t = 0; t < 6; t++) {
            n.show(Network.TREE, 1000f);
            for (int i = 0; i < 60 * 30; i++) n.update(1 / 60f, 0.6f, 0.2f, false, 0f, false);
            assertTrue("" + n.count(), n.count() > 140);
            // All of it can be reached from the trunk along the branches.
            boolean[] seen = new boolean[Network.MAX];
            seen[0] = true;
            for (int pass = 0; pass < 40; pass++) {
                for (int a = 0; a < Network.MAX; a++) if (seen[a]) for (int b = 0; b < Network.MAX; b++) seen[b] |= n.tie(a, b) > 0.1f;
            }
            int reached = 0;
            for (boolean b : seen) if (b) reached++;
            assertTrue(reached + " of " + n.count(), reached >= n.count());
            tips.add(n.pos[120 * 3]);
        }
        assertTrue(tips.size() == 6);
    }

    @Test
    public void theTreeComesOutAndTheTowersFollow() {
        Network n = new Network(new Random(4));
        n.show(Network.TREE, 1000f);
        float[] high = new float[2];
        for (int i = 0; i < 60 * 25; i++) {
            n.update(1 / 60f, 0.5f, 0.2f, false, 0f, false);
            if (i == 60 * 2 || i == 60 * 24) {
                for (int k = 0; k < Network.MAX; k++) if (n.grown[k] > 0.5f) high[i > 1000 ? 1 : 0] = Math.max(high[i > 1000 ? 1 : 0], n.pos[k * 3 + 1]);
            }
        }
        assertTrue(high[0] + " " + high[1], high[1] > 0.5f);
        n.show(Network.CITY, 1000f);
        n.towers[2] = 1f;
        for (int i = 0; i < 60 * 8; i++) n.update(1 / 60f, 0.5f, 0.2f, false, 0f, false);
        int top = (2 * 8 + 4) * 3 + 1;
        float risen = n.pos[top];
        n.towers[2] = 0f;
        for (int i = 0; i < 60 * 4; i++) n.update(1 / 60f, 0.5f, 0.2f, false, 0f, false);
        assertTrue(risen + " " + n.pos[top], risen > n.pos[top] + 0.5f);
    }

    @Test
    public void aBuildingHasTwelveEdgesAndNoDiagonals() {
        Network n = new Network(new Random(4));
        n.show(Network.CITY, 1000f);
        for (int i = 0; i < 60 * 12; i++) n.update(1 / 60f, 0.5f, 0.2f, false, 0f, false);
        for (int tower = 0; tower < n.buildings; tower++) {
            int edges = 0;
            for (int a = 0; a < 8; a++) for (int b = a + 1; b < 8; b++) if (n.tie(tower * 8 + a, tower * 8 + b) > 0.3f) edges++;
            assertTrue(tower + " " + edges, edges == 12);
        }
    }

    @Test
    public void everyCityIsAnotherAndAllOfThemFit() {
        Network n = new Network(new Random(7));
        java.util.Set<Integer> sizes = new java.util.HashSet<>();
        java.util.Set<Float> places = new java.util.HashSet<>();
        for (int c = 0; c < 60; c++) {
            n.show(Network.CITY, 1000f);
            sizes.add(n.buildings);
            places.add(n.planX[0]);
            assertTrue(n.buildings >= 4 && n.buildings <= Network.TOWERS);
            for (int a = 0; a < n.buildings; a++) {
                assertTrue(Math.abs(n.planX[a]) < 2.2f && Math.abs(n.planZ[a]) < 2.2f);
                for (int b = 0; b < a; b++) {
                    double d = Math.max(Math.abs(n.planX[a] - n.planX[b]), Math.abs(n.planZ[a] - n.planZ[b]));
                    assertTrue(c + " " + d, d > 0.3);
                }
            }
        }
        assertTrue(sizes.size() >= 8 && places.size() > 50);
        // From the biggest of them back to a web.
        for (int i = 0; i < 60 * 15; i++) n.update(1 / 60f, 0.5f, 0.2f, i % 30 == 0, 0.5f, false);
        n.show(Network.GLOBE, 1000f);
        for (int i = 0; i < 60 * 15; i++) n.update(1 / 60f, 0.5f, 0.2f, i % 30 == 0, 0.5f, false);
        for (int i = Network.WEB; i < Network.MAX; i++) assertTrue(n.grown[i] == 0f);
    }

    @Test
    public void fromEveryFormToEveryOtherNothingBreaks() {
        Random r = new Random(9);
        Network n = new Network(r);
        for (int from = 0; from < Network.FORMS; from++) {
            for (int to = 0; to < Network.FORMS; to++) {
                for (int shape : new int[] {from, to}) {
                    n.show(shape, 1000f);
                    for (int i = 0; i < 60 * 4; i++) {
                        for (int k = 0; k < Network.TOWERS; k++) n.towers[k] = r.nextFloat();
                        n.update(1 / 60f, 0.7f, 0.8f, i % 21 == 0, 0.9f, false);
                    }
                    for (float p : n.pos) assertTrue(from + " to " + to + ": " + p, Math.abs(p) < 8f);
                }
            }
        }
    }

    @Test
    public void sparksAreAllOverAndNotInOnePlace() {
        for (int shape = 0; shape < Network.FORMS; shape++) {
            Network n = new Network(new Random(shape));
            java.util.Arrays.fill(n.towers, 0.5f);
            n.show(shape, 1000f);
            for (int i = 0; i < 60 * 14; i++) n.update(1 / 60f, 0.8f, 0.5f, i % 24 == 0, 0.5f, false);
            float apart = 0;
            float crowd = 0;
            int looks = 0;
            int[] at = new int[Network.MAX];
            for (int i = 0; i < 60 * 6; i++) {
                n.update(1 / 60f, 0.8f, 0.5f, i % 24 == 0, 0.5f, false);
                if (i % 20 != 0) continue;
                java.util.Arrays.fill(at, 0);
                java.util.Set<Integer> places = new java.util.HashSet<>();
                int most = 0;
                for (int k = 0; k < n.packets; k++) {
                    places.add(n.packetTo[k]);
                    most = Math.max(most, ++at[n.packetTo[k]]);
                }
                apart += places.size() / (float) n.packets;
                crowd += most;
                looks++;
            }
            assertTrue(shape + " apart " + apart / looks + " crowd " + crowd / looks, apart / looks > 0.55f && crowd / looks < 5f);
        }
    }
}

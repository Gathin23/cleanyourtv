package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class SidesTest {

    private static final int L = Sides.LEFT, M = Sides.MIDDLE, R = Sides.RIGHT, N = Sides.NOTHING;

    /** What a viewer answers to the left, middle and right drops, in this order: LLL MM RRR. */
    private static Sides.Verdict verdict(int... heard) {
        int[] played = {L, L, L, M, M, R, R, R};
        int[][] n = new int[3][4];
        for (int i = 0; i < played.length; i++) n[played[i]][heard[i]]++;
        return Sides.verdict(n);
    }

    @Test
    public void threeLeftThreeRightTwoInTheMiddleInAnyOrder() {
        Random random = new Random(7);
        Set<String> orders = new HashSet<>();
        for (int turn = 0; turn < 300; turn++) {
            Sides sides = new Sides(random);
            int[] n = new int[3];
            StringBuilder order = new StringBuilder();
            for (int i = 0; i < sides.size(); i++) {
                n[sides.played(i)]++;
                order.append(sides.played(i));
            }
            assertEquals("3 2 3", n[L] + " " + n[M] + " " + n[R]);
            orders.add(order.toString());
        }
        assertTrue(orders.size() > 200);
    }

    @Test
    public void sidesRightWithAtMostOneSlip() {
        assertEquals(Sides.Verdict.RIGHT_WAY, verdict(L, L, L, M, M, R, R, R));
        assertEquals(Sides.Verdict.RIGHT_WAY, verdict(L, M, L, M, M, R, R, R));
        assertEquals("the middle depends on the seat", Sides.Verdict.RIGHT_WAY, verdict(L, L, L, L, R, R, R, R));
        assertEquals(Sides.Verdict.UNCLEAR, verdict(L, M, L, M, M, R, M, R));
    }

    @Test
    public void swapped() {
        assertEquals(Sides.Verdict.SWAPPED, verdict(R, R, R, M, M, L, L, L));
        assertEquals("all six, or no word about cables", Sides.Verdict.UNCLEAR, verdict(R, R, R, M, M, L, M, L));
        assertEquals(Sides.Verdict.UNCLEAR, verdict(R, R, L, M, M, L, R, L));
    }

    @Test
    public void everythingInTheMiddle() {
        assertEquals(Sides.Verdict.SAME, verdict(M, M, M, M, M, M, M, M));
        assertEquals(Sides.Verdict.SAME, verdict(M, M, L, M, M, M, M, M));
        assertEquals(Sides.Verdict.UNCLEAR, verdict(M, M, L, M, M, R, M, M));
    }

    @Test
    public void oneSideNeverHeard() {
        assertEquals(Sides.Verdict.LEFT_SILENT, verdict(N, N, N, R, R, R, R, R));
        assertEquals(Sides.Verdict.RIGHT_SILENT, verdict(L, L, L, L, L, N, N, N));
        assertEquals("one loudspeaker can seem to be the middle", Sides.Verdict.LEFT_SILENT, verdict(N, N, N, M, M, M, M, M));
        assertEquals("which speaker is silent is not plain", Sides.Verdict.UNCLEAR, verdict(N, N, N, L, L, L, L, L));
        assertEquals("Left was pressed", Sides.Verdict.UNCLEAR, verdict(N, N, N, L, L, R, R, R));
        assertEquals("Left was pressed", Sides.Verdict.UNCLEAR, verdict(N, N, N, R, R, L, R, R));
        assertEquals("heard once", Sides.Verdict.UNCLEAR, verdict(N, N, L, R, R, M, M, R));
    }

    @Test
    public void nothingAtAll() {
        assertEquals(Sides.Verdict.ALL_SILENT, verdict(N, N, N, N, N, N, N, N));
    }

    @Test
    public void anythingElseIsUnclear() {
        assertEquals(Sides.Verdict.UNCLEAR, verdict(L, R, M, N, L, R, L, M));
    }

    @Test
    public void answersGoWithTheDropsInTheirOrder() {
        Sides sides = new Sides(new Random(9));
        while (!sides.over()) sides.answer(sides.played(sides.count()));
        sides.answer(N);
        assertEquals(8, sides.count());
        assertEquals(Sides.Verdict.RIGHT_WAY, sides.verdict());
    }

    @Test
    public void eachSideAloneButNotBothAtOnce() {
        assertEquals(Sides.Verdict.MIDDLE_SILENT, verdict(L, L, L, N, N, R, R, R));
        assertEquals("one of the two may be missed", Sides.Verdict.RIGHT_WAY, verdict(L, L, L, N, M, R, R, R));
        assertEquals(Sides.Verdict.UNCLEAR, verdict(R, R, R, N, N, L, L, L));
    }

    /** Every way to answer: nothing is said that the answers speak against, and left and right are treated alike. */
    @Test
    public void noVerdictContradictsAnAnswer() {
        int[] other = {R, M, L, N};
        int[] silentThere = {Sides.Verdict.LEFT_SILENT.ordinal(), -1, Sides.Verdict.RIGHT_SILENT.ordinal()};
        for (int code = 0; code < 1 << 16; code++) {
            int[] heard = new int[8], mirrored = new int[8];
            int[] n = new int[4];
            for (int i = 0; i < 8; i++) {
                heard[i] = code >> 2 * i & 3;
                n[heard[i]]++;
                mirrored[7 - i] = other[heard[i]];
            }
            Sides.Verdict is = verdict(heard), mirror = verdict(mirrored);
            if (is == Sides.Verdict.LEFT_SILENT) assertEquals(0, n[L]);
            if (is == Sides.Verdict.RIGHT_SILENT) assertEquals(0, n[R]);
            if (is == Sides.Verdict.RIGHT_WAY) assertTrue(n[N] < 3 && (heard[3] != N || heard[4] != N));
            Sides.Verdict expected = is.ordinal() == silentThere[0] ? Sides.Verdict.RIGHT_SILENT
                    : is.ordinal() == silentThere[2] ? Sides.Verdict.LEFT_SILENT : is;
            assertEquals(expected, mirror);
        }
    }
}

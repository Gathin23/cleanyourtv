package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class MvtTest {
    /**
     * Encoded by hand from the MVT 2.1 spec, not by our own writer: a layer "pts" with a point (25,17) tagged
     * name=hi (the feature comes before the keys and values, which decoders must allow) and the spec's
     * triangle (3,6) (8,12) (20,34), closed.
     */
    private static final byte[] HAND = bytes(
            0x1A, 0x32,
            0x78, 0x02,
            0x0A, 0x03, 'p', 't', 's',
            0x12, 0x0B, 0x12, 0x02, 0x00, 0x00, 0x18, 0x01, 0x22, 0x03, 0x09, 0x32, 0x22,
            0x12, 0x0D, 0x18, 0x03, 0x22, 0x09, 0x09, 0x06, 0x0C, 0x12, 0x0A, 0x0C, 0x18, 0x2C, 0x0F,
            0x1A, 0x04, 'n', 'a', 'm', 'e',
            0x22, 0x04, 0x0A, 0x02, 'h', 'i',
            0x28, 0x80, 0x20);

    @Test
    public void decodesAHandEncodedTile() {
        List<Mvt.Feature> fs = Mvt.decode(HAND);
        assertEquals(2, fs.size());
        Mvt.Feature p = fs.get(0);
        assertEquals("pts", p.layer);
        assertEquals(Mvt.POINT, p.type);
        assertEquals(4096, p.extent);
        assertEquals("hi", p.str("name"));
        assertEquals(1, p.parts.size());
        assertArrayEquals(new int[] {25, 17}, p.parts.get(0));
        Mvt.Feature poly = fs.get(1);
        assertEquals(Mvt.POLYGON, poly.type);
        assertTrue(poly.tags.isEmpty());
        assertArrayEquals(new int[] {3, 6, 8, 12, 20, 34, 3, 6}, poly.parts.get(0));
    }

    @Test
    public void decodesValueTypesLinesAndMultiParts() {
        MvtWriter.LayerW roads = new MvtWriter.LayerW("transportation")
                .feature(Mvt.LINESTRING, MvtWriter.line(2, 2, 2, 10, 10, 10), "class", "minor", "layer", -1L, "oneway", true)
                // Two rings: the cursor carries on from the first ring's last point (10,10), so the hole's
                // MoveTo is the delta (-8,-8) to (2,2).
                .feature(Mvt.POLYGON, concat(MvtWriter.ring(0, 0, 10, 0, 10, 10), new int[] {
                        MvtWriter.cmd(1, 1), MvtWriter.zz(-8), MvtWriter.zz(-8),
                        MvtWriter.cmd(2, 2), MvtWriter.zz(0), MvtWriter.zz(2), MvtWriter.zz(2), MvtWriter.zz(0),
                        MvtWriter.cmd(7, 1)}), "rank", 3.5);
        List<Mvt.Feature> fs = Mvt.decode(MvtWriter.tile(roads));
        assertEquals(2, fs.size());
        Mvt.Feature line = fs.get(0);
        assertEquals("minor", line.str("class"));
        assertEquals(-1, line.num("layer"), 0);
        assertEquals(1, line.num("oneway"), 0);
        assertArrayEquals(new int[] {2, 2, 2, 10, 10, 10}, line.parts.get(0));
        Mvt.Feature poly = fs.get(1);
        assertEquals(3.5, poly.num("rank"), 0);
        assertEquals(2, poly.parts.size());
        assertArrayEquals(new int[] {2, 2, 2, 4, 4, 4, 2, 2}, poly.parts.get(1));
    }

    @Test
    public void skipsLayersNotAskedFor() {
        byte[] t = MvtWriter.tile(new MvtWriter.LayerW("poi").feature(Mvt.POINT, MvtWriter.point(1, 1)),
                new MvtWriter.LayerW("place").feature(Mvt.POINT, MvtWriter.point(5, 5), "class", "town"));
        List<Mvt.Feature> fs = Mvt.decode(t, Collections.singleton("place"));
        assertEquals(1, fs.size());
        assertEquals("town", fs.get(0).str("class"));
    }

    @Test
    public void truncatedInputThrowsInsteadOfReadingPastTheEnd() {
        for (int cut = 1; cut < HAND.length; cut++) {
            byte[] b = new byte[cut];
            System.arraycopy(HAND, 0, b, 0, cut);
            try {
                Mvt.decode(b);
                fail("cut at " + cut + " decoded");
            } catch (IllegalArgumentException expected) {
                // fine
            }
        }
    }

    static int[] concat(int[] a, int[] b) {
        int[] c = new int[a.length + b.length];
        System.arraycopy(a, 0, c, 0, a.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }

    private static byte[] bytes(int... v) {
        byte[] b = new byte[v.length];
        for (int i = 0; i < v.length; i++) b[i] = (byte) v[i];
        return b;
    }
}

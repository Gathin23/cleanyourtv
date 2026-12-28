package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrameTest {
    // The documented example location (London Heathrow), never a real home.
    private static final double LAT = 51.4700, LON = -0.4543;

    @Test
    public void centreIsTheMiddleOfTheScreen() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        float[] p = new float[2];
        f.toScreen(LAT, LON, p);
        assertEquals(960, p[0], 1e-3);
        assertEquals(540, p[1], 1e-3);
    }

    @Test
    public void radiusReachesTheSideEdges() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        assertEquals(20000.0 / 960, f.mpp, 1e-9);
        // 20 km east along the parallel, on the Mercator sphere: the right edge.
        double dLon = Math.toDegrees(20000 / (Frame.EARTH_M * Math.cos(Math.toRadians(LAT))));
        float[] p = new float[2];
        f.toScreen(LAT, LON + dLon, p);
        assertEquals(1920, p[0], 0.5);
        assertEquals(540, p[1], 0.5);
        // North is up: a point north of the centre has a smaller y.
        f.toScreen(LAT + 0.05, LON, p);
        assertTrue(p[1] < 540);
        assertEquals(960, p[0], 1e-3);
    }

    @Test
    public void queryRadiusCoversTheCorners() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        // Half diagonal = hypot(960, 540) * mpp = 22.95 km = 12.39 nm.
        assertEquals(13, f.queryRadiusNm(), 0);
        assertEquals(1, new Frame(LAT, LON, 0.5, 1920, 1080).queryRadiusNm(), 0);
        assertEquals(250, new Frame(LAT, LON, 600, 1920, 1080).queryRadiusNm(), 0);
    }

    @Test
    public void tileZoomFollowsTheScale() {
        assertEquals(13, new Frame(LAT, LON, 20, 1920, 1080).tileZoom());
        assertEquals(12, new Frame(LAT, LON, 40, 1920, 1080).tileZoom());
        assertEquals(10, new Frame(LAT, LON, 125, 1920, 1080).tileZoom());
        assertEquals(14, new Frame(LAT, LON, 5, 1920, 1080).tileZoom());
        assertEquals(6, new Frame(LAT, LON, 5000, 1920, 1080).tileZoom());
    }

    @Test
    public void tileRangeContainsTheCentreAndCoversTheScreen() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        int z = f.tileZoom();
        int[] r = f.tileRange(48);
        int[] c = MvtWriter.locate(LAT, LON, z);
        assertTrue(r[0] <= c[0] && c[0] <= r[2]);
        assertTrue(r[1] <= c[1] && c[1] <= r[3]);
        // A tile at this zoom is world/2^z px wide; the range must span the screen plus both margins.
        double tilePx = f.world / (1 << z);
        assertTrue((r[2] - r[0] + 1) * tilePx >= 1920 + 96);
        assertTrue((r[3] - r[1] + 1) * tilePx >= 1080 + 96);
        assertTrue((r[2] - r[0] + 1) * tilePx <= 1920 + 96 + 2 * tilePx);
        assertArrayEquals(r, f.tileRange(z, 48));
    }

    @Test
    public void keyIsStableAndHidesTheCoordinates() {
        String k = new Frame(LAT, LON, 20, 1920, 1080).key();
        assertEquals(k, new Frame(LAT, LON, 20, 1920, 1080).key());
        assertEquals(k, new Frame(LAT + 1e-7, LON, 20, 1920, 1080).key()); // below 5 dp
        assertNotEquals(k, new Frame(LAT, LON, 30, 1920, 1080).key());
        assertNotEquals(k, new Frame(LAT, LON, 20, 1280, 720).key());
        assertTrue(k.matches("[0-9a-f]{16}"));
    }
}

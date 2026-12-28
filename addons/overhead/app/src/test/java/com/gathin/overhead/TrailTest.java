package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The trail buffer: the short trail as before, seconds and km trimming, the full trail's cap, the min distance. */
public class TrailTest {
    private static final double MPP = 20.0;   // metres per px: 1 km = 50 px

    @Test
    public void theSettingPicksTheKind() {
        assertEquals(Trail.SHORT, Trail.forSetting("short", MPP, 2).kind);
        assertEquals(Trail.SHORT, Trail.forSetting("bogus", MPP, 2).kind);
        assertEquals(Trail.SHORT, Trail.forSetting(null, MPP, 2).kind);
        Trail s = Trail.forSetting("60s", MPP, 2);
        assertEquals(Trail.SECONDS, s.kind);
        assertEquals(60, s.limit, 0);
        Trail k = Trail.forSetting("5km", MPP, 2);
        assertEquals(Trail.LENGTH, k.kind);
        assertEquals(250, k.limit, 1e-3);
        assertEquals(Trail.FULL, Trail.forSetting("full", MPP, 2).kind);
        assertEquals(Trail.LENGTH, k.fresh().kind);
        assertEquals(250, k.fresh().limit, 1e-3);
    }

    @Test
    public void theShortTrailKeepsTheLast180PointsAsBefore() {
        Trail t = Trail.forSetting("short", MPP, 2);
        assertEquals(360, t.xy.length);
        for (int i = 0; i < 200; i++) t.add(i, 0, i * .5);
        assertEquals(180, t.len);
        assertEquals(20, t.xy[0], 0);    // the oldest 20 dropped off the front
        assertEquals(199, t.xy[2 * 179], 0);
        // no minimum distance: a standing aircraft still adds points, as before
        Trail still = Trail.forSetting("short", MPP, 2);
        for (int i = 0; i < 5; i++) still.add(10, 10, i * .5);
        assertEquals(5, still.len);
        // the old fade, by index
        assertEquals(Math.pow((0 + 6.0) / 181, 1.6), t.fade(0, 12, 181, 12, 0), 0);
    }

    @Test
    public void secondsKeepThePointsNoOlderThanTheLimit() {
        Trail t = Trail.forSetting("30s", MPP, 2);
        // 10 px every 0.5 s for 60 s
        for (int i = 0; i <= 120; i++) t.add(i * 10, 0, 100 + i * .5);
        assertEquals(61, t.len);   // ages 0, 0.5 ... 30 s
        assertEquals(600, t.xy[0], 0);
        assertEquals(1200, t.xy[2 * (t.len - 1)], 0);
        // the aircraft stops: no new points while it stands, and the old ones age out then the next tick starts again from one point
        for (int i = 1; i <= 80; i++) {
            t.add(1200, 0, 160 + i * .5);
            for (int j = 0; j < t.len; j++) assertTrue(60 + i * .5 - t.aux[j] <= 30);
        }
        assertEquals(1, t.len);
        assertEquals(1200, t.xy[0], 0);
    }

    @Test
    public void kmKeepTheNewestPointsWithinThePathLength() {
        Trail t = Trail.forSetting("2km", MPP, 2);   // 100 px of path
        for (int i = 0; i <= 100; i++) t.add(i * 7, 0, i * .5);
        float head = t.aux[t.len - 1];
        assertTrue(head - t.aux[0] <= 100);
        assertTrue(t.len >= 2 && head - t.aux[0] > 100 - 7);   // as much as fits
        assertEquals(700, t.xy[2 * (t.len - 1)], 0);
        assertEquals(15, t.len);   // 14 segments of 7 px = 98 px
        // a turn: length is along the path, not straight across
        Trail u = Trail.forSetting("2km", MPP, 2);
        for (int i = 0; i < 10; i++) u.add(0, i * 10, i);        // 90 px down
        for (int i = 1; i <= 3; i++) u.add(i * 10, 90, 9 + i);   // 30 px across
        assertEquals(120 - 100, u.xy[1], 0);   // 20 px of path went, though the start is only 95 px away in a line
    }

    @Test
    public void aPointCloserThanTheMinimumIsSkipped() {
        Trail t = Trail.forSetting("full", MPP, 2);
        t.add(0, 0, 0);
        t.add(1, 1, .5);     // 1.4 px
        t.add(1.5f, 0, 1);   // 1.5 px
        assertEquals(1, t.len);
        t.add(2, 0, 1.5);    // 2 px from the last kept point
        assertEquals(2, t.len);
        assertEquals(2, t.aux[1], 1e-6);
    }

    @Test
    public void theFullTrailGrowsAndThinsItsOldestHalfAtTheCap() {
        Trail t = Trail.forSetting("full", MPP, 2);
        assertEquals(2 * Trail.FIRST, t.xy.length);
        for (int i = 0; i < Trail.CAP; i++) t.add(i * 3, 0, i * .5);
        assertEquals(Trail.CAP, t.len);
        assertEquals(2 * Trail.CAP, t.xy.length);
        t.add(Trail.CAP * 3, 0, Trail.CAP * .5);
        // the oldest half kept every other point, the newer half whole, then the new point
        assertEquals(Trail.CAP / 4 + Trail.CAP / 2 + 1, t.len);
        assertEquals(0, t.xy[0], 0);           // the first point is still there: the tail is not dropped
        assertEquals(6, t.xy[2], 0);
        assertEquals(Trail.CAP * 3, t.xy[2 * (t.len - 1)], 0);
        assertEquals(2 * Trail.CAP, t.xy.length);   // never past the cap
        for (int i = 1; i < t.len; i++) assertTrue(t.xy[2 * i] > t.xy[2 * i - 2]);   // still in order
        // a very long session stays within the cap
        for (int i = 1; i < 20000; i++) t.add(Trail.CAP * 3 + i * 3, 0, 3000 + i * .5);
        assertTrue(t.len <= Trail.CAP);
        assertEquals(0, t.xy[0], 0);
    }

    @Test
    public void theFullTrailFadesGentlyAndNeverBelowTheFloor() {
        Trail t = Trail.forSetting("full", MPP, 2);
        for (int i = 0; i < 100; i++) t.add(i * 10, 0, i * .5);
        int n = t.len + 1;
        float head = t.headAux(990, 0, 50);
        assertEquals(990, head, 1e-3);
        double tail = t.fade(0, 0, n, 12, head);
        assertEquals(Trail.FULL_FLOOR, tail, 1e-6);
        assertEquals(1, t.fade(60, 72, n, 12, head), 0);   // newer than the oldest 30%: full alpha
        double mid = t.fade(10, 10, n, 12, head);
        assertTrue(mid > Trail.FULL_FLOOR && mid < 1);
        // km and seconds fade like the short trail did, down to almost nothing at the tail
        Trail k = Trail.forSetting("40km", MPP, 2);
        for (int i = 0; i < 100; i++) k.add(i * 10, 0, i * .5);
        float kh = k.headAux(990, 0, 50);
        assertTrue(k.fade(0, 0, k.len + 1, 12, kh) < .01);
        assertEquals(1, k.fade(k.len, k.len, k.len + 1, 12, kh), 1e-6);
    }
}

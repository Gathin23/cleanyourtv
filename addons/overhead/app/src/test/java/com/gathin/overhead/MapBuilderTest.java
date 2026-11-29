package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class MapBuilderTest {
    private static final double LAT = 51.4700, LON = -0.4543;

    /** A map of one tile, holding the centre, at the frame's own zoom. */
    private static MapData build(Frame f, MvtWriter.LayerW... layers) {
        int z = f.tileZoom();
        int[] c = MvtWriter.locate(f.lat, f.lon, z);
        MapBuilder b = new MapBuilder(f);
        b.addTile(z, c[0], c[1], MvtWriter.tile(layers));
        return b.build();
    }

    /** In-tile coordinates (at the frame's zoom, in the centre's tile) of a screen point. */
    private static int[] at(Frame f, double x, double y) {
        double[] ll = MvtWriter.latLon(f, x, y);
        int[] c = MvtWriter.locate(f.lat, f.lon, f.tileZoom());
        int[] p = MvtWriter.locate(ll[0], ll[1], f.tileZoom());
        // Same tile as the centre for points near it; offset by whole tiles otherwise.
        return new int[] {p[2] + (p[0] - c[0]) * MvtWriter.EXTENT, p[3] + (p[1] - c[1]) * MvtWriter.EXTENT};
    }

    private static MvtWriter.LayerW places(Frame f) {
        int[] v = at(f, 1000, 560), t = at(f, 900, 500);
        return new MvtWriter.LayerW("place")
                .feature(Mvt.POINT, MvtWriter.point(v[0], v[1]), "class", "village", "name", "Testvillage", "rank", 12L)
                .feature(Mvt.POINT, MvtWriter.point(t[0], t[1]), "class", "town", "name", "Testtown", "name:latin", "Latintown");
    }

    private static Label label(MapData m, String kind) {
        for (Label l : m.labels) if (l.kind.equals(kind)) return l;
        return null;
    }

    @Test
    public void villageLabelsAt20KmButNotAt40() {
        Frame near = new Frame(LAT, LON, 20, 1920, 1080);
        MapData m = build(near, places(near));
        Label v = label(m, "village");
        assertNotNull(v);
        assertEquals("Testvillage", v.name);
        assertEquals(12, v.rank);
        assertEquals(1000, v.x, 1.5);
        assertEquals(560, v.y, 1.5);
        assertNotNull(label(m, "town"));

        Frame far = new Frame(LAT, LON, 40, 1920, 1080);
        m = build(far, places(far));
        assertNull(label(m, "village"));
        assertNotNull(label(m, "town"));
    }

    @Test
    public void prefersTheLocalNameAndShowsAirportsByIata() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        int[] a = at(f, 960, 540), b = at(f, 700, 400);
        MapData m = build(f, places(f),
                new MvtWriter.LayerW("aerodrome_label")
                        .feature(Mvt.POINT, MvtWriter.point(a[0], a[1]), "name", "Example Airport", "iata", "XYZ", "icao", "EXXX")
                        .feature(Mvt.POINT, MvtWriter.point(b[0], b[1]), "name", "Private strip"),
                new MvtWriter.LayerW("place").feature(Mvt.POINT, MvtWriter.point(b[0], b[1]), "class", "city", "name:latin", "Onlylatin"));
        assertEquals("Testtown", label(m, "town").name);
        assertEquals("XYZ", label(m, "airport").name);
        assertEquals("Onlylatin", label(m, "city").name);
        int airports = 0;
        for (Label l : m.labels) if (l.kind.equals("airport")) airports++;
        assertEquals(1, airports);
    }

    @Test
    public void keepsBothAirportCodesAndRunwayCentrelines() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        int[] a = at(f, 960, 540), s = at(f, 400, 300);
        int[] p0 = at(f, 900, 500), p1 = at(f, 960, 540), p2 = at(f, 955, 537), p3 = at(f, 1020, 580);
        int[] q0 = at(f, 880, 520), q1 = at(f, 1000, 600);
        MapData m = build(f,
                new MvtWriter.LayerW("aerodrome_label")
                        .feature(Mvt.POINT, MvtWriter.point(a[0], a[1]), "name", "Example Airport", "iata", "xyz", "icao", "EXXX")
                        .feature(Mvt.POINT, MvtWriter.point(s[0], s[1]), "name", "Example Field", "icao", "EYYY"),
                new MvtWriter.LayerW("aeroway")
                        // One runway in two pieces that overlap, as two tiles cut it; a polygon outline is no centreline.
                        .feature(Mvt.LINESTRING, MvtWriter.line(p0[0], p0[1], p1[0], p1[1]), "class", "runway", "ref", "13/31")
                        .feature(Mvt.LINESTRING, MvtWriter.line(p2[0], p2[1], p3[0], p3[1]), "class", "runway", "ref", "13/31")
                        .feature(Mvt.POLYGON, MvtWriter.ring(q0[0], q0[1], q1[0], q0[1], q1[0], q1[1], q0[0], q1[1]),
                                "class", "runway", "ref", "13/31")
                        .feature(Mvt.LINESTRING, MvtWriter.line(q0[0], q0[1], q1[0], q0[1]), "class", "taxiway"));
        Label airport = label(m, "airport"), field = label(m, "airfield");
        assertEquals("XYZ", airport.name);
        assertEquals("EXXX", airport.icao);
        assertEquals("EYYY", field.name);
        assertEquals("EYYY", field.icao);
        assertEquals(1, m.runways.size());
        Runway r = m.runways.get(0);
        assertEquals("13/31", r.ref);
        assertEquals(900, r.x0, 1.5);
        assertEquals(500, r.y0, 1.5);
        assertEquals(1020, r.x1, 1.5);
        assertEquals(580, r.y1, 1.5);
        assertEquals("ABC", MapBuilder.code(" abc ", 3));
        assertEquals("", MapBuilder.code("AB", 3));
        assertEquals("", MapBuilder.code("A-BC", 4));
        assertEquals("", MapBuilder.code(null, 4));
    }

    @Test
    public void duplicateLabelsFromNeighbourTilesAreKeptOnce() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        int z = f.tileZoom();
        int[] c = MvtWriter.locate(f.lat, f.lon, z);
        MapBuilder b = new MapBuilder(f);
        b.addTile(z, c[0], c[1], MvtWriter.tile(places(f)));
        b.addTile(z, c[0], c[1], MvtWriter.tile(places(f)));
        assertEquals(2, b.build().labels.size());
    }

    @Test
    public void minorRoadsFollowTheScaleAndTunnelsAreSkipped() {
        Frame near = new Frame(LAT, LON, 20, 1920, 1080);
        MapData m = build(near, roads(near));
        assertEquals(1, m.geom.get(Layer.MINOR).size());
        assertEquals(1, m.geom.get(Layer.MOTORWAY).size()); // the tunnel one is not there
        Frame far = new Frame(LAT, LON, 60, 1920, 1080); // mpp 62.5: no minor roads
        m = build(far, roads(far));
        assertNull(m.geom.get(Layer.MINOR));
        assertNotNull(m.geom.get(Layer.MOTORWAY));
    }

    private static MvtWriter.LayerW roads(Frame f) {
        int[] a = at(f, 100, 300), b = at(f, 1800, 320), c = at(f, 960, 100), d = at(f, 960, 900);
        return new MvtWriter.LayerW("transportation")
                .feature(Mvt.LINESTRING, MvtWriter.line(a[0], a[1], b[0], b[1]), "class", "minor")
                .feature(Mvt.LINESTRING, MvtWriter.line(c[0], c[1], d[0], d[1]), "class", "motorway")
                .feature(Mvt.LINESTRING, MvtWriter.line(a[0], a[1], d[0], d[1]), "class", "motorway", "brunnel", "tunnel");
    }

    @Test
    public void areasOffScreenOrTooSmallAreDroppedAndLinesAreSimplified() {
        Frame f = new Frame(LAT, LON, 20, 1920, 1080);
        int[] p0 = at(f, 400, 400), p1 = at(f, 700, 400), p2 = at(f, 700, 700), p3 = at(f, 400, 700);
        int[] s0 = at(f, 1000, 1000), s1 = at(f, 1003, 1000), s2 = at(f, 1003, 1003);
        int[] o0 = at(f, -400, -400), o1 = at(f, -100, -400), o2 = at(f, -100, -100);
        // A straight road through many collinear points ends up as its two ends.
        int[] r0 = at(f, 100, 800), r1 = at(f, 500, 800), r2 = at(f, 900, 800), r3 = at(f, 1300, 800);
        MapData m = build(f,
                new MvtWriter.LayerW("landcover")
                        .feature(Mvt.POLYGON, MvtWriter.ring(p0[0], p0[1], p1[0], p1[1], p2[0], p2[1], p3[0], p3[1]), "class", "wood")
                        .feature(Mvt.POLYGON, MvtWriter.ring(s0[0], s0[1], s1[0], s1[1], s2[0], s2[1]), "class", "wood")
                        .feature(Mvt.POLYGON, MvtWriter.ring(o0[0], o0[1], o1[0], o1[1], o2[0], o2[1]), "class", "wood"),
                new MvtWriter.LayerW("transportation")
                        .feature(Mvt.LINESTRING, MvtWriter.line(r0[0], r0[1], r1[0], r1[1], r2[0], r2[1], r3[0], r3[1]), "class", "primary"),
                new MvtWriter.LayerW("water")
                        .feature(Mvt.POLYGON, MvtWriter.ring(p0[0], p0[1], p1[0], p1[1], p2[0], p2[1]), "class", "swimming_pool"));
        List<float[]> wood = m.geom.get(Layer.WOOD);
        assertEquals(1, wood.size());
        float[] ring = wood.get(0);
        assertEquals(10, ring.length); // four corners and the closing point
        assertEquals(ring[0], ring[8], 1e-3);
        assertEquals(400, ring[0], 1.5);
        assertEquals(4, m.geom.get(Layer.PRIMARY).get(0).length);
        assertFalse(m.geom.containsKey(Layer.WATER));
        assertTrue(Layer.WOOD.area());
        assertFalse(Layer.PRIMARY.area());
    }
}

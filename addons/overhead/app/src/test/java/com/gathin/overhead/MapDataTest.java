package com.gathin.overhead;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

import org.junit.Test;

public class MapDataTest {
    private static MapData sample() {
        EnumMap<Layer, List<float[]>> geom = new EnumMap<>(Layer.class);
        geom.put(Layer.WATER, new ArrayList<>(Arrays.asList(new float[] {1, 2, 3, 4, 5, 6, 1, 2})));
        geom.put(Layer.MOTORWAY, new ArrayList<>(Arrays.asList(new float[] {-10.5f, 0, 2000.25f, 1080}, new float[] {0, 0, 1, 1})));
        List<Label> labels = new ArrayList<>();
        labels.add(new Label("city", "Testcity", 100, 200, 3));
        labels.add(new Label("airport", "XYZ", "EXXX", 960, 540, 0));
        labels.add(new Label("village", "Ő-falva", -5, 1100, 14));
        List<Runway> runways = new ArrayList<>();
        runways.add(new Runway("13L/31R", 900.5f, 500, 1020, 580.25f));
        runways.add(new Runway("", 0, 0, 10, 10));
        return new MapData(geom, labels, runways);
    }

    private static byte[] bytes(MapData m) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(b)) {
            m.write(out);
        }
        return b.toByteArray();
    }

    @Test
    public void airportNearOnlyCountsAirportsInRange() {
        List<Label> labels = new ArrayList<>();
        labels.add(new Label("city", "Testcity", 960, 540, 3));
        assertFalse(MapData.airportNear(labels, 960, 540, 100));
        labels.add(new Label("airport", "XYZ", 1060, 540, 0));
        assertTrue(MapData.airportNear(labels, 960, 540, 100));
        assertTrue(MapData.airportNear(labels, 960, 540, 150));
        assertFalse(MapData.airportNear(labels, 960, 540, 99));
        assertFalse(MapData.airportNear(new ArrayList<>(), 960, 540, 100));
    }

    @Test
    public void roundTrip() throws IOException {
        MapData m = sample();
        MapData r = MapData.read(new DataInputStream(new ByteArrayInputStream(bytes(m))));
        assertEquals(m.geom.keySet(), r.geom.keySet());
        for (Layer l : m.geom.keySet()) {
            assertEquals(m.geom.get(l).size(), r.geom.get(l).size());
            for (int i = 0; i < m.geom.get(l).size(); i++) assertArrayEquals(m.geom.get(l).get(i), r.geom.get(l).get(i), 0);
        }
        assertEquals(m.labels.size(), r.labels.size());
        for (int i = 0; i < m.labels.size(); i++) {
            Label a = m.labels.get(i), b = r.labels.get(i);
            assertEquals(a.kind, b.kind);
            assertEquals(a.name, b.name);
            assertEquals(a.x, b.x, 0);
            assertEquals(a.y, b.y, 0);
            assertEquals(a.rank, b.rank);
            assertEquals(a.icao, b.icao);
        }
        assertEquals(2, r.runways.size());
        for (int i = 0; i < 2; i++) {
            Runway a = m.runways.get(i), b = r.runways.get(i);
            assertEquals(a.ref, b.ref);
            assertArrayEquals(new float[] {a.x0, a.y0, a.x1, a.y1}, new float[] {b.x0, b.y0, b.x1, b.y1}, 0);
        }
        assertEquals(2, MapData.VERSION);   // raised for the ICAO codes and runways: version 1 cache files are rebuilt
    }

    @Test
    public void rejectsOtherVersionsAndDamage() throws IOException {
        byte[] b = bytes(sample());
        byte[] wrongVersion = b.clone();
        wrongVersion[7]++;
        assertRejected(wrongVersion);
        byte[] oldVersion = b.clone();
        oldVersion[7]--;   // a version 1 cache file, from before the runways
        assertRejected(oldVersion);
        assertRejected(Arrays.copyOf(b, b.length / 2));
        byte[] hugeCount = b.clone();
        // First layer's part count (after magic, version, layer count, layer ordinal) set to 0x7f000000.
        hugeCount[10] = 0x7f;
        assertRejected(hugeCount);
    }

    private static void assertRejected(byte[] b) {
        try {
            MapData.read(new DataInputStream(new ByteArrayInputStream(b)));
            fail("read a damaged map");
        } catch (IOException expected) {
            // fine
        }
    }
}

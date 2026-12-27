package com.gathin.overhead;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tiles against a fake server: TileJSON, gzip, empty tiles, the caches and their clean-up. */
public class TilesTest {
    private static final String TPL = "https://tiles.example/planet/20261122_124456_pt/{z}/{x}/{y}.pbf";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static byte[] gzip(byte[] b) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream g = new GZIPOutputStream(out)) {
            g.write(b);
        }
        return out.toByteArray();
    }

    @Test
    public void versionIsThePathSegmentBeforeZoom() throws IOException {
        assertEquals("20261122_124456_pt", Tiles.version(TPL));
    }

    @Test(expected = IOException.class)
    public void aVersionThatCouldLeaveTheCacheIsRefused() throws IOException {
        Tiles.version("https://tiles.example/planet/a b/{z}/{x}/{y}.pbf");
    }

    @Test
    public void aVisitedPlaceKeepsItsMapAndNotItsTiles() throws Exception {
        File dir = tmp.newFolder();
        Frame f = new Frame(25.2532, 55.3657, 20, 1920, 1080);
        Http.Getter fake = (url, accept, max) -> {
            if (url.equals(Tiles.TILEJSON)) return ("{\"tiles\":[\"" + TPL + "\"]}").getBytes(StandardCharsets.UTF_8);
            throw new HttpStatus(404);
        };
        new Tiles(dir, fake).load(f, null, false);
        assertTrue(new File(dir, "map-" + f.key() + ".bin").isFile());
        assertFalse(new File(dir, "visit").exists());
        assertFalse(new File(dir, "tiles").exists());
    }

    @Test
    public void buildsCachesAndCleansUp() throws Exception {
        File dir = tmp.newFolder();
        File oldTiles = new File(dir, "tiles/20250101_000000_pt");
        assertTrue(oldTiles.mkdirs());
        new FileOutputStream(new File(oldTiles, "1-0-0.pbf")).close();
        File newer = new File(dir, "tiles/20991231_000000_pt");
        assertTrue(newer.mkdirs());
        // One older map more than is kept beside the new one: the oldest goes.
        File oldMap = new File(dir, "map-0000000000000000.bin");
        new FileOutputStream(oldMap).close();
        oldMap.setLastModified(System.currentTimeMillis() - 3_000_000);
        File keptA = new File(dir, "map-000000000000000a.bin");
        new FileOutputStream(keptA).close();
        keptA.setLastModified(System.currentTimeMillis() - 2_000_000);
        for (int i = 1; i < Tiles.KEPT_MAPS; i++) {
            File kept = new File(dir, "map-00000000000000" + (10 + i) + ".bin");
            new FileOutputStream(kept).close();
            kept.setLastModified(System.currentTimeMillis() - 1_000_000);
        }

        Frame f = new Frame(51.4700, -0.4543, 20, 1920, 1080);
        int z = f.tileZoom();
        int[] c = MvtWriter.locate(f.lat, f.lon, z);
        byte[] centre = gzip(MvtWriter.tile(new MvtWriter.LayerW("place")
                .feature(Mvt.POINT, MvtWriter.point(c[2], c[3]), "class", "town", "name", "Middletown")));
        String centreUrl = TPL.replace("{z}", "" + z).replace("{x}", "" + c[0]).replace("{y}", "" + c[1]);
        List<String> asked = new ArrayList<>();
        Http.Getter fake = (url, accept, max) -> {
            asked.add(url);
            if (url.equals(Tiles.TILEJSON)) return ("{\"tiles\":[\"" + TPL + "\"],\"maxzoom\":14}").getBytes(StandardCharsets.UTF_8);
            if (url.equals(centreUrl)) return centre;
            throw new HttpStatus(404);
        };
        List<Integer> progress = new ArrayList<>();
        MapData m = new Tiles(dir, fake).load(f, progress::add);
        assertEquals(1, m.labels.size());
        assertEquals("Middletown", m.labels.get(0).name);
        assertEquals(960, m.labels.get(0).x, 1);
        int[] r = f.tileRange(48);
        int tiles = (r[2] - r[0] + 1) * (r[3] - r[1] + 1);
        assertEquals(1 + tiles, asked.size());
        assertTrue(tiles <= Tiles.MAX_TILES);
        assertEquals(Integer.valueOf(100), progress.get(progress.size() - 1));

        assertTrue(new File(dir, "map-" + f.key() + ".bin").isFile());
        assertFalse(oldMap.exists());
        assertTrue(keptA.exists());
        assertEquals(Tiles.KEPT_MAPS + 1, dir.listFiles((d, n) -> n.startsWith("map-")).length);
        assertFalse(oldTiles.exists());
        assertTrue(newer.exists());
        assertTrue(new File(dir, "tiles/20261122_124456_pt/" + z + "-" + c[0] + "-" + c[1] + ".pbf").isFile());

        // Offline now: the built map comes from the cache.
        Http.Getter offline = (url, accept, max) -> {
            throw new IOException("offline");
        };
        m = new Tiles(dir, offline).load(f, null);
        assertEquals("Middletown", m.labels.get(0).name);

        // Another radius needs the TileJSON (offline: fails, and says so) ...
        Frame wider = new Frame(51.4700, -0.4543, 30, 1920, 1080);
        try {
            new Tiles(dir, offline).load(wider, null);
            throw new AssertionError("loaded offline");
        } catch (IOException expected) {
            // fine
        }
    }

    @Test
    public void aHugeAreaStepsDownToFewerTiles() throws Exception {
        File dir = tmp.newFolder();
        List<String> asked = new ArrayList<>();
        Http.Getter fake = (url, accept, max) -> {
            asked.add(url);
            if (url.equals(Tiles.TILEJSON)) return ("{\"tiles\":[\"" + TPL + "\"]}").getBytes(StandardCharsets.UTF_8);
            return new byte[0];
        };
        // A 4K-wide frame at a fine scale: its own zoom would need far more than 400 tiles.
        Frame f = new Frame(51.4700, -0.4543, 50, 7680, 4320);
        int[] r = f.tileRange(48);
        assertTrue((r[2] - r[0] + 1) * (r[3] - r[1] + 1) > Tiles.MAX_TILES);
        new Tiles(dir, fake).load(f, null);
        assertTrue(asked.size() - 1 <= Tiles.MAX_TILES);
        assertTrue(asked.get(1).contains("/" + (f.tileZoom() - 1) + "/") || asked.get(1).contains("/" + (f.tileZoom() - 2) + "/"));
    }
}

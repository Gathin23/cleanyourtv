package com.gathin.overhead;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

/**
 * The map for a frame: from the built-map cache when there is a fresh one, else from OpenFreeMap's vector tiles
 * (each tile cached on disk too, so a changed radius or a retry after a failed download costs little).
 * Blocking and single-use per call: run it on a worker thread.
 */
final class Tiles {
    static final String TILEJSON = "https://tiles.openfreemap.org/planet";
    static final long MAP_MAX_AGE_MS = 30L * 24 * 3600 * 1000;
    static final int MAX_TILES = 400;
    /** Built maps kept besides the one just made. */
    static final int KEPT_MAPS = 2 + Places.AT.length;
    private static final int MAX_JSON = 2 * 1024 * 1024;
    private static final int MAX_TILE = 4 * 1024 * 1024;
    // The version names a folder: letters, digits and _ . - only, so a strange answer can't escape the cache.
    private static final Pattern VERSION = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

    private final File dir;
    private final Http.Getter http;

    Tiles(File cacheDir, String userAgent) {
        this(cacheDir, Http.of(userAgent));
    }

    Tiles(File cacheDir, Http.Getter http) {
        this.dir = cacheDir;
        this.http = http;
    }

    MapData load(Frame f, IntConsumer progressPercent) throws IOException {
        return load(f, progressPercent, true);
    }

    /** Without keepTiles the downloaded tiles go once the map is built: a place only visited needs no more. */
    MapData load(Frame f, IntConsumer progressPercent, boolean keepTiles) throws IOException {
        File map = new File(dir, "map-" + f.key() + ".bin");
        if (map.isFile() && System.currentTimeMillis() - map.lastModified() < MAP_MAX_AGE_MS) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(map)))) {
                MapData data = MapData.read(in);
                report(progressPercent, 100);
                return data;
            } catch (IOException e) {
                // Damaged or from an older version: build it again below.
            }
        }
        String template = template();
        String version = version(template);
        File tiles = new File(new File(dir, keepTiles ? "tiles" : "visit"), version);
        if (!tiles.isDirectory() && !tiles.mkdirs()) throw new IOException("cannot create " + tiles);

        // A big radius at a fine zoom would be thousands of tiles: step down until it fits.
        int z = f.tileZoom();
        int[] r = f.tileRange(z, MapBuilder.MARGIN);
        while (z > 0 && count(r) > MAX_TILES) r = f.tileRange(--z, MapBuilder.MARGIN);

        MapBuilder builder = new MapBuilder(f);
        int total = count(r), done = 0;
        report(progressPercent, 0);
        for (int x = r[0]; x <= r[2]; x++) {
            for (int y = r[1]; y <= r[3]; y++) {
                if (Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
                builder.addTile(z, x, y, tile(tiles, template, z, x, y));
                report(progressPercent, ++done * 100 / total);
            }
        }
        MapData data = builder.build();
        save(map, data);
        clean(map.getName(), version);
        if (!keepTiles) deleteTree(tiles.getParentFile());
        return data;
    }

    /** The tile URL template from OpenFreeMap's TileJSON; it names the current planet build. */
    private String template() throws IOException {
        try {
            JSONObject o = new JSONObject(new String(http.get(TILEJSON, "application/json", MAX_JSON), StandardCharsets.UTF_8));
            JSONArray t = o.getJSONArray("tiles");
            String tpl = t.getString(0);
            if (!tpl.startsWith("https://") || !tpl.contains("{z}") || !tpl.contains("{x}") || !tpl.contains("{y}")) {
                throw new IOException("unexpected tile template");
            }
            return tpl;
        } catch (JSONException e) {
            throw new IOException("bad TileJSON: " + e.getMessage());
        }
    }

    /** The path segment before {z}: ".../planet/20261122_124456_pt/{z}/{x}/{y}.pbf" gives "20261122_124456_pt". */
    static String version(String template) throws IOException {
        int z = template.indexOf("/{z}");
        int s = z > 0 ? template.lastIndexOf('/', z - 1) : -1;
        String v = s >= 0 ? template.substring(s + 1, z) : "";
        if (!VERSION.matcher(v).matches()) throw new IOException("no version in tile template");
        return v;
    }

    private byte[] tile(File tiles, String template, int z, int x, int y) throws IOException {
        File file = new File(tiles, z + "-" + x + "-" + y + ".pbf");
        if (file.isFile()) {
            try (InputStream in = new FileInputStream(file)) {
                return Http.readCapped(in, MAX_TILE);
            }
        }
        String url = template.replace("{z}", Integer.toString(z)).replace("{x}", Integer.toString(x)).replace("{y}", Integer.toString(y));
        byte[] b;
        try {
            b = Http.gunzipIfNeeded(http.get(url, "application/x-protobuf", MAX_TILE), MAX_TILE);
        } catch (HttpStatus e) {
            // Open sea and empty land have no tile: nothing to draw, and nothing to ask again.
            if (e.code != 204 && e.code != 404) throw e;
            b = new byte[0];
        }
        writeAtomically(file, b);
        return b;
    }

    private static void save(File map, MapData data) throws IOException {
        File tmp = new File(map.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            data.write(out);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
        if (!tmp.renameTo(map)) {
            tmp.delete();
            throw new IOException("cannot write " + map);
        }
    }

    private static void writeAtomically(File file, byte[] b) throws IOException {
        File tmp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(b);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
        if (!tmp.renameTo(file)) tmp.delete();
    }

    /**
     * The newest built maps are kept: three for the chosen centre (the card and the screensaver may differ in size by
     * a few pixels, and each size is its own map) and one for each busy place. Only the current planet build's tiles.
     */
    private void clean(String keepMap, String version) {
        File[] maps = dir.listFiles((d, n) -> n.startsWith("map-") && n.endsWith(".bin") && !n.equals(keepMap));
        if (maps != null && maps.length > KEPT_MAPS) {
            java.util.Arrays.sort(maps, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            for (int i = KEPT_MAPS; i < maps.length; i++) maps[i].delete();
        }
        File[] versions = new File(dir, "tiles").listFiles();
        if (versions == null) return;
        for (File v : versions) {
            if (v.isDirectory() && v.getName().compareTo(version) < 0) deleteTree(v);
        }
    }

    private static void deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    private static int count(int[] r) {
        return (r[2] - r[0] + 1) * (r[3] - r[1] + 1);
    }

    private static void report(IntConsumer p, int percent) {
        if (p != null) p.accept(percent);
    }
}

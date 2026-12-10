package com.gathin.overhead;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * The visible area: a Web Mercator view centred on one point, in screen pixels with the origin top-left. The
 * radius is the distance from the centre to the left and right edges, so the area is (2 r) x (2 r h / w).
 * Everything else (map tiles, aircraft, the query radius) is worked out from this one object.
 */
final class Frame {
    /** Earth radius of the Web Mercator sphere, in metres. */
    static final double EARTH_M = 6378137.0;
    private static final double MAX_LAT = 85.05112878;

    final double lat, lon, radiusKm;
    /** Metres per screen pixel at the centre. */
    final double mpp;
    final int w, h;
    /** The centre in Mercator units (0..1 across the world, y down) and the world's width in screen pixels. */
    final double cx, cy, world;

    Frame(double lat, double lon, double radiusKm, int w, int h) {
        if (w <= 0 || h <= 0 || !(radiusKm > 0)) throw new IllegalArgumentException("bad frame");
        this.lat = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        this.lon = lon;
        this.radiusKm = radiusKm;
        this.w = w;
        this.h = h;
        this.mpp = radiusKm * 1000 / (w / 2.0);
        this.cx = mercX(lon);
        this.cy = mercY(this.lat);
        // Mercator stretches by 1/cos(lat): at the centre's latitude one pixel is `mpp` metres in both directions.
        this.world = 2 * Math.PI * EARTH_M * Math.cos(Math.toRadians(this.lat)) / mpp;
    }

    static double mercX(double lon) {
        return (lon + 180) / 360;
    }

    static double mercY(double lat) {
        double r = Math.toRadians(Math.max(-MAX_LAT, Math.min(MAX_LAT, lat)));
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2;
    }

    void toScreen(double lat, double lon, float[] out2) {
        out2[0] = (float) ((mercX(lon) - cx) * world + w / 2.0);
        out2[1] = (float) ((mercY(lat) - cy) * world + h / 2.0);
    }

    /** Mercator units (as {@link #cx}) to screen pixels, for tile coordinates. */
    float screenX(double mx) {
        return (float) ((mx - cx) * world + w / 2.0);
    }

    float screenY(double my) {
        return (float) ((my - cy) * world + h / 2.0);
    }

    /** The provider query: a circle through the corners, so the whole screen is covered. */
    double queryRadiusNm() {
        double halfDiagM = Math.hypot(w / 2.0, h / 2.0) * mpp;
        return Math.max(1, Math.min(250, Math.ceil(halfDiagM / 1852)));
    }

    /** The first tile level whose own resolution is at least as fine as the screen's, 6..14. */
    int tileZoom() {
        double z = Math.ceil(Math.log(156543.03 * Math.cos(Math.toRadians(lat)) / mpp) / Math.log(2));
        return (int) Math.max(6, Math.min(14, z));
    }

    int[] tileRange(float marginPx) {
        return tileRange(tileZoom(), marginPx);
    }

    /**
     * Tiles {x0, y0, x1, y1}, inclusive, that cover the screen plus a margin, at zoom z. Clamped to the world:
     * a view across the antimeridian shows only its eastern half, which no TV in practice needs.
     */
    int[] tileRange(int z, float marginPx) {
        int n = 1 << z;
        double hw = (w / 2.0 + marginPx) / world, hh = (h / 2.0 + marginPx) / world;
        return new int[] {
            clampTile((int) Math.floor((cx - hw) * n), n), clampTile((int) Math.floor((cy - hh) * n), n),
            clampTile((int) Math.floor((cx + hw) * n), n), clampTile((int) Math.floor((cy + hh) * n), n)
        };
    }

    private static int clampTile(int t, int n) {
        return Math.max(0, Math.min(n - 1, t));
    }

    /**
     * A stable cache key for this frame. Hashed, so the coordinates never appear in a file name (and so in a log
     * line or a bug report that lists the cache folder).
     */
    String key() {
        String s = String.format(Locale.ROOT, "%.5f,%.5f,%s,%dx%d", lat, lon, Double.toString(radiusKm), w, h);
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(String.format(Locale.ROOT, "%02x", d[i] & 0xff));
            return b.toString();
        } catch (NoSuchAlgorithmException e) {
            // Every JVM and Android has SHA-256; this is unreachable.
            return Integer.toHexString(s.hashCode());
        }
    }
}

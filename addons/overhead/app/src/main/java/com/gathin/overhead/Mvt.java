package com.gathin.overhead;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A minimal Mapbox Vector Tile (protobuf) decoder: layers, tags and geometry, nothing else. Written by hand
 * because the launcher's rule is no new dependencies, and the format needs only varints and length-delimited
 * fields. Malformed input throws {@link IllegalArgumentException}, never reads out of bounds.
 */
final class Mvt {
    static final int POINT = 1, LINESTRING = 2, POLYGON = 3;

    /** One feature, with its geometry in tile coordinates (0..extent): each part is x0,y0,x1,y1,... */
    static final class Feature {
        final String layer;
        final Map<String, Object> tags;
        final int type;
        final List<int[]> parts;
        final int extent;

        Feature(String layer, Map<String, Object> tags, int type, List<int[]> parts, int extent) {
            this.layer = layer;
            this.tags = tags;
            this.type = type;
            this.parts = parts;
            this.extent = extent;
        }

        String str(String key) {
            Object v = tags.get(key);
            return v instanceof String ? (String) v : null;
        }

        /** A numeric tag (int, float or bool as 0/1), or NaN. */
        double num(String key) {
            Object v = tags.get(key);
            if (v instanceof Number) return ((Number) v).doubleValue();
            if (v instanceof Boolean) return (Boolean) v ? 1 : 0;
            return Double.NaN;
        }
    }

    private Mvt() {}

    static List<Feature> decode(byte[] pbf) {
        return decode(pbf, null);
    }

    /** Only the named layers (all when null): skipping the rest saves most of the work on a city tile. */
    static List<Feature> decode(byte[] pbf, Set<String> layers) {
        List<Feature> out = new ArrayList<>();
        Reader r = new Reader(pbf, 0, pbf.length);
        while (r.more()) {
            int key = (int) r.varint();
            if (key == ((3 << 3) | 2)) {
                int len = r.length();
                layer(pbf, r.pos, r.pos + len, layers, out);
                r.pos += len;
            } else {
                r.skip(key & 7);
            }
        }
        return out;
    }

    private static void layer(byte[] b, int from, int to, Set<String> wanted, List<Feature> out) {
        String name = null;
        int extent = 4096;
        List<String> keys = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        List<int[]> features = new ArrayList<>(); // {start, end}: decoded after keys and values are known
        Reader r = new Reader(b, from, to);
        while (r.more()) {
            int key = (int) r.varint();
            int field = key >>> 3, wire = key & 7;
            if (wire == 2 && field >= 1 && field <= 4) {
                int len = r.length();
                int s = r.pos;
                r.pos += len;
                if (field == 1) name = new String(b, s, len, StandardCharsets.UTF_8);
                else if (field == 2) features.add(new int[] {s, s + len});
                else if (field == 3) keys.add(new String(b, s, len, StandardCharsets.UTF_8));
                else values.add(value(b, s, s + len));
            } else if (field == 5 && wire == 0) {
                extent = (int) r.varint();
            } else {
                r.skip(wire);
            }
        }
        if (name == null || (wanted != null && !wanted.contains(name)) || extent <= 0) return;
        for (int[] f : features) out.add(feature(b, f[0], f[1], name, extent, keys, values));
    }

    private static Object value(byte[] b, int from, int to) {
        Reader r = new Reader(b, from, to);
        Object v = null;
        while (r.more()) {
            int key = (int) r.varint();
            switch (key) {
                case (1 << 3) | 2: { int len = r.length(); v = new String(b, r.pos, len, StandardCharsets.UTF_8); r.pos += len; break; }
                case (2 << 3) | 5: v = (double) Float.intBitsToFloat(r.fixed32()); break;
                case (3 << 3) | 1: v = Double.longBitsToDouble(r.fixed64()); break;
                case (4 << 3): case (5 << 3): v = r.varint(); break;
                case (6 << 3): { long z = r.varint(); v = (z >>> 1) ^ -(z & 1); break; }
                case (7 << 3): v = r.varint() != 0; break;
                default: r.skip(key & 7);
            }
        }
        return v;
    }

    private static Feature feature(byte[] b, int from, int to, String layer, int extent, List<String> keys, List<Object> values) {
        Map<String, Object> tags = Collections.emptyMap();
        int type = 0;
        int[] geom = null;
        int geomLen = 0;
        Reader r = new Reader(b, from, to);
        while (r.more()) {
            int key = (int) r.varint();
            if (key == ((2 << 3) | 2)) {
                int end = r.length() + r.pos;
                tags = new HashMap<>();
                while (r.pos < end) {
                    int k = (int) r.varint();
                    if (r.pos >= end) break;
                    int v = (int) r.varint();
                    if (k >= 0 && k < keys.size() && v >= 0 && v < values.size() && values.get(v) != null) {
                        tags.put(keys.get(k), values.get(v));
                    }
                }
                r.pos = end;
            } else if (key == (3 << 3)) {
                type = (int) r.varint();
            } else if (key == ((4 << 3) | 2)) {
                int end = r.length() + r.pos;
                geom = new int[Math.max(0, end - r.pos)]; // a varint is at least one byte
                geomLen = 0;
                while (r.pos < end) geom[geomLen++] = (int) r.varint();
                r.pos = end;
            } else {
                r.skip(key & 7);
            }
        }
        return new Feature(layer, tags, type, geometry(geom, geomLen), extent);
    }

    /** MoveTo starts a part, LineTo extends it, ClosePath repeats its first point (as the prototype does). */
    private static List<int[]> geometry(int[] c, int n) {
        List<int[]> parts = new ArrayList<>();
        if (c == null) return parts;
        int i = 0, x = 0, y = 0;
        int[] cur = null;
        int curLen = 0;
        while (i < n) {
            int cmd = c[i++], op = cmd & 7, count = cmd >>> 3;
            if (op == 7) {
                if (cur != null && curLen >= 2) {
                    cur = grow(cur, curLen + 2);
                    cur[curLen] = cur[0];
                    cur[curLen + 1] = cur[1];
                    curLen += 2;
                }
                continue;
            }
            if (op != 1 && op != 2) throw new IllegalArgumentException("bad geometry command " + op);
            for (int k = 0; k < count; k++) {
                if (i + 1 >= n) throw new IllegalArgumentException("truncated geometry");
                int dx = c[i++], dy = c[i++];
                x += (dx >>> 1) ^ -(dx & 1);
                y += (dy >>> 1) ^ -(dy & 1);
                if (op == 1) {
                    if (cur != null) parts.add(trim(cur, curLen));
                    cur = new int[8];
                    curLen = 0;
                } else if (cur == null) {
                    throw new IllegalArgumentException("LineTo before MoveTo");
                }
                cur = grow(cur, curLen + 2);
                cur[curLen++] = x;
                cur[curLen++] = y;
            }
        }
        if (cur != null) parts.add(trim(cur, curLen));
        return parts;
    }

    private static int[] grow(int[] a, int need) {
        if (need <= a.length) return a;
        int[] b = new int[Math.max(need, a.length * 2)];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }

    private static int[] trim(int[] a, int len) {
        if (len == a.length) return a;
        int[] b = new int[len];
        System.arraycopy(a, 0, b, 0, len);
        return b;
    }

    /** Bounds-checked protobuf reader over b[pos, end). */
    private static final class Reader {
        final byte[] b;
        int pos;
        final int end;

        Reader(byte[] b, int from, int to) {
            if (from < 0 || to > b.length || from > to) throw new IllegalArgumentException("bad range");
            this.b = b;
            this.pos = from;
            this.end = to;
        }

        boolean more() {
            return pos < end;
        }

        long varint() {
            long v = 0;
            for (int s = 0; s < 64; s += 7) {
                if (pos >= end) throw new IllegalArgumentException("truncated varint");
                int c = b[pos++] & 0xff;
                v |= (long) (c & 0x7f) << s;
                if (c < 0x80) return v;
            }
            throw new IllegalArgumentException("varint too long");
        }

        int length() {
            long len = varint();
            if (len < 0 || len > end - pos) throw new IllegalArgumentException("bad length");
            return (int) len;
        }

        int fixed32() {
            if (end - pos < 4) throw new IllegalArgumentException("truncated fixed32");
            int v = (b[pos] & 0xff) | (b[pos + 1] & 0xff) << 8 | (b[pos + 2] & 0xff) << 16 | (b[pos + 3] & 0xff) << 24;
            pos += 4;
            return v;
        }

        long fixed64() {
            long lo = fixed32() & 0xffffffffL, hi = fixed32() & 0xffffffffL;
            return lo | hi << 32;
        }

        void skip(int wire) {
            switch (wire) {
                case 0: varint(); break;
                case 1: if (end - pos < 8) throw new IllegalArgumentException("truncated"); pos += 8; break;
                case 2: pos += length(); break;
                case 5: if (end - pos < 4) throw new IllegalArgumentException("truncated"); pos += 4; break;
                default: throw new IllegalArgumentException("bad wire type " + wire);
            }
        }
    }
}

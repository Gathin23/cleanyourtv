package com.gathin.overhead;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Test helper: encodes small vector tiles, so MapBuilder and Tiles tests can build exact fixtures. */
final class MvtWriter {
    static final int EXTENT = 4096;

    static final class LayerW {
        final String name;
        final List<String> keys = new ArrayList<>();
        final List<Object> values = new ArrayList<>();
        final List<byte[]> features = new ArrayList<>();

        LayerW(String name) {
            this.name = name;
        }

        /** tags as alternating key, value. */
        LayerW feature(int type, int[] geometry, Object... tags) {
            Buf tagBuf = new Buf();
            for (int i = 0; i + 1 < tags.length; i += 2) {
                tagBuf.varint(index(keys, tags[i]));
                tagBuf.varint(index(values, tags[i + 1]));
            }
            Buf geom = new Buf();
            for (int c : geometry) geom.varint(c & 0xffffffffL);
            Buf f = new Buf();
            if (tags.length > 0) f.bytes(2, tagBuf.out.toByteArray());
            f.key(3, 0);
            f.varint(type);
            f.bytes(4, geom.out.toByteArray());
            features.add(f.out.toByteArray());
            return this;
        }

        @SuppressWarnings("unchecked")
        private static int index(List<?> list, Object v) {
            int i = list.indexOf(v);
            if (i >= 0) return i;
            ((List<Object>) list).add(v);
            return list.size() - 1;
        }

        byte[] encode() {
            Buf b = new Buf();
            b.key(15, 0);
            b.varint(2);
            b.bytes(1, name.getBytes(StandardCharsets.UTF_8));
            for (byte[] f : features) b.bytes(2, f);
            for (String k : keys) b.bytes(3, k.getBytes(StandardCharsets.UTF_8));
            for (Object v : values) b.bytes(4, value(v));
            b.key(5, 0);
            b.varint(EXTENT);
            return b.out.toByteArray();
        }

        private static byte[] value(Object v) {
            Buf b = new Buf();
            if (v instanceof String) {
                b.bytes(1, ((String) v).getBytes(StandardCharsets.UTF_8));
            } else if (v instanceof Double) {
                b.key(3, 1);
                long bits = Double.doubleToLongBits((Double) v);
                for (int i = 0; i < 8; i++) b.out.write((int) (bits >>> (8 * i)) & 0xff);
            } else if (v instanceof Boolean) {
                b.key(7, 0);
                b.varint((Boolean) v ? 1 : 0);
            } else {
                long n = ((Number) v).longValue();
                b.key(6, 0);
                b.varint((n << 1) ^ (n >> 63));
            }
            return b.out.toByteArray();
        }
    }

    static byte[] tile(LayerW... layers) {
        Buf b = new Buf();
        for (LayerW l : layers) b.bytes(3, l.encode());
        return b.out.toByteArray();
    }

    static int cmd(int id, int count) {
        return (id & 7) | (count << 3);
    }

    static int zz(int n) {
        return (n << 1) ^ (n >> 31);
    }

    static int[] point(int x, int y) {
        return new int[] {cmd(1, 1), zz(x), zz(y)};
    }

    static int[] line(int... xy) {
        return path(false, xy);
    }

    /** One ring, given without repeating the first point. */
    static int[] ring(int... xy) {
        return path(true, xy);
    }

    private static int[] path(boolean close, int... xy) {
        int n = xy.length / 2;
        int[] c = new int[3 + 1 + 2 * (n - 1) + (close ? 1 : 0)];
        int i = 0, px = 0, py = 0;
        c[i++] = cmd(1, 1);
        c[i++] = zz(xy[0] - px);
        c[i++] = zz(xy[1] - py);
        px = xy[0];
        py = xy[1];
        c[i++] = cmd(2, n - 1);
        for (int k = 1; k < n; k++) {
            c[i++] = zz(xy[2 * k] - px);
            c[i++] = zz(xy[2 * k + 1] - py);
            px = xy[2 * k];
            py = xy[2 * k + 1];
        }
        if (close) c[i++] = cmd(7, 1);
        return c;
    }

    /** Tile and in-tile position of a place at zoom z: {tx, ty, px, py}. */
    static int[] locate(double lat, double lon, int z) {
        double n = 1 << z;
        double mx = Frame.mercX(lon) * n, my = Frame.mercY(lat) * n;
        int tx = (int) Math.floor(mx), ty = (int) Math.floor(my);
        return new int[] {tx, ty, (int) Math.round((mx - tx) * EXTENT), (int) Math.round((my - ty) * EXTENT)};
    }

    /** Inverse of Frame.toScreen: {lat, lon} of a screen point. */
    static double[] latLon(Frame f, double x, double y) {
        double mx = (x - f.w / 2.0) / f.world + f.cx, my = (y - f.h / 2.0) / f.world + f.cy;
        double lon = mx * 360 - 180;
        double lat = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * my))));
        return new double[] {lat, lon};
    }

    static Map<String, Object> tags(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static final class Buf {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        void varint(long v) {
            while ((v & ~0x7fL) != 0) {
                out.write((int) ((v & 0x7f) | 0x80));
                v >>>= 7;
            }
            out.write((int) v);
        }

        void key(int field, int wire) {
            varint((field << 3) | wire);
        }

        void bytes(int field, byte[] b) {
            key(field, 2);
            varint(b.length);
            out.write(b, 0, b.length);
        }
    }
}

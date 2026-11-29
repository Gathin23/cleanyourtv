package com.gathin.overhead;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/**
 * A built map for one {@link Frame}: per layer, polylines (and polygon rings) in screen pixels as
 * x0,y0,x1,y1,..., plus place labels and runway centrelines. Rings keep the tile's winding (outer rings clockwise on screen, holes
 * anticlockwise), so one Path per layer filled with the non-zero rule shows lakes inside parks correctly.
 * Built once per place and kept on disk, so the screensaver starts without the network.
 */
final class MapData {
    private static final int MAGIC = 0x4f564d50; // "OVMP"
    /** Raise when the file layout or {@link MapBuilder}'s output changes, so old cache files are rebuilt. */
    static final int VERSION = 2;   // 2: aerodrome ICAO codes and runway centrelines
    // Limits against a damaged file: far above any real map, far below what would exhaust a 1 GB TV.
    private static final int MAX_PARTS = 2_000_000;
    private static final int MAX_FLOATS = 8_000_000;
    private static final int MAX_LABELS = 100_000;
    private static final int MAX_RUNWAYS = 10_000;

    final EnumMap<Layer, List<float[]>> geom;
    final List<Label> labels;
    final List<Runway> runways;

    /**
     * Whether an airport's label lies within maxPx of (cx, cy): the centre mark and the compass only mean something
     * when the centre is an airport, not when it was chosen to frame a home and an airport in two corners.
     */
    static boolean airportNear(List<Label> labels, float cx, float cy, float maxPx) {
        for (int i = 0, n = labels.size(); i < n; i++) {
            Label l = labels.get(i);
            if ("airport".equals(l.kind) && Math.hypot(l.x - cx, l.y - cy) <= maxPx) return true;
        }
        return false;
    }

    MapData(EnumMap<Layer, List<float[]>> geom, List<Label> labels) {
        this(geom, labels, new ArrayList<>());
    }

    MapData(EnumMap<Layer, List<float[]>> geom, List<Label> labels, List<Runway> runways) {
        this.geom = geom;
        this.labels = labels;
        this.runways = runways;
    }

    static MapData read(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC || in.readInt() != VERSION) throw new IOException("not a map file of this version");
        Layer[] all = Layer.values();
        EnumMap<Layer, List<float[]>> geom = new EnumMap<>(Layer.class);
        int layers = in.readUnsignedByte();
        long parts = 0, floats = 0;
        for (int l = 0; l < layers; l++) {
            int ord = in.readUnsignedByte();
            if (ord >= all.length) throw new IOException("bad layer");
            int n = in.readInt();
            parts += n;
            if (n < 0 || parts > MAX_PARTS) throw new IOException("bad part count");
            List<float[]> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                int len = in.readInt();
                floats += len;
                if (len < 0 || (len & 1) != 0 || floats > MAX_FLOATS) throw new IOException("bad part");
                float[] pts = new float[len];
                for (int j = 0; j < len; j++) pts[j] = in.readFloat();
                list.add(pts);
            }
            geom.put(all[ord], list);
        }
        int n = in.readInt();
        if (n < 0 || n > MAX_LABELS) throw new IOException("bad label count");
        List<Label> labels = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            labels.add(new Label(in.readUTF(), in.readUTF(), in.readUTF(), in.readFloat(), in.readFloat(), in.readInt()));
        }
        n = in.readInt();
        if (n < 0 || n > MAX_RUNWAYS) throw new IOException("bad runway count");
        List<Runway> runways = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            runways.add(new Runway(in.readUTF(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()));
        }
        return new MapData(geom, labels, runways);
    }

    void write(DataOutputStream out) throws IOException {
        out.writeInt(MAGIC);
        out.writeInt(VERSION);
        out.writeByte(geom.size());
        for (java.util.Map.Entry<Layer, List<float[]>> e : geom.entrySet()) {
            out.writeByte(e.getKey().ordinal());
            out.writeInt(e.getValue().size());
            for (float[] pts : e.getValue()) {
                out.writeInt(pts.length);
                for (float v : pts) out.writeFloat(v);
            }
        }
        out.writeInt(labels.size());
        for (Label l : labels) {
            out.writeUTF(l.kind);
            out.writeUTF(l.name);
            out.writeUTF(l.icao);
            out.writeFloat(l.x);
            out.writeFloat(l.y);
            out.writeInt(l.rank);
        }
        out.writeInt(runways.size());
        for (Runway r : runways) {
            out.writeUTF(r.ref);
            out.writeFloat(r.x0);
            out.writeFloat(r.y0);
            out.writeFloat(r.x1);
            out.writeFloat(r.y1);
        }
    }
}

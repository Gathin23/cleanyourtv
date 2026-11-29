package com.gathin.overhead;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns OpenMapTiles vector tiles into the few screen-space layers the screensaver draws (a port of the
 * prototype's simplify.py). Detail follows the scale: a 20 km view shows villages and minor roads, an 80 km one
 * only towns and main roads, so the map never turns into noise. Lines are simplified to under a pixel, which
 * keeps the bitmap identical and the file small.
 */
final class MapBuilder {
    /** Features are kept up to this far outside the screen, as the painter's bitmap is that much larger. */
    static final float MARGIN = 48;
    private static final Set<String> LAYERS = new HashSet<>(Arrays.asList(
            "water", "waterway", "landcover", "park", "landuse", "transportation", "aeroway", "boundary",
            "place", "aerodrome_label"));

    private final Frame f;
    private final boolean villages, minor, tertiary;
    private final EnumMap<Layer, List<float[]>> geom = new EnumMap<>(Layer.class);
    private final Map<String, Label> labels = new LinkedHashMap<>();
    /** Runway centreline pieces as the tiles cut them, joined in {@link #build}. */
    private final List<Runway> runwayParts = new ArrayList<>();

    MapBuilder(Frame f) {
        this.f = f;
        villages = f.mpp < 30;
        minor = f.mpp < 60;
        tertiary = f.mpp < 90;
    }

    void addTile(int z, int x, int y, byte[] pbf) {
        if (pbf == null || pbf.length == 0) return;
        double n = 1 << z;
        for (Mvt.Feature ft : Mvt.decode(pbf, LAYERS)) {
            if (ft.parts.isEmpty()) continue;
            double sx = 1.0 / (ft.extent * n);
            if (ft.type == Mvt.POINT) {
                int[] p = ft.parts.get(0);
                label(ft, f.screenX((x + 0.0) / n + p[0] * sx), f.screenY((y + 0.0) / n + p[1] * sx));
                continue;
            }
            Layer layer = layerOf(ft);
            if (layer == null || (layer.area() && ft.type != Mvt.POLYGON)) continue;
            List<float[]> screen = new ArrayList<>(ft.parts.size());
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int[] part : ft.parts) {
                float[] s = new float[part.length];
                for (int i = 0; i + 1 < part.length; i += 2) {
                    s[i] = f.screenX(x / n + part[i] * sx);
                    s[i + 1] = f.screenY(y / n + part[i + 1] * sx);
                    minX = Math.min(minX, s[i]);
                    maxX = Math.max(maxX, s[i]);
                    minY = Math.min(minY, s[i + 1]);
                    maxY = Math.max(maxY, s[i + 1]);
                }
                screen.add(s);
            }
            // Off screen (beyond the margin), or too small to see at this scale.
            if (maxX <= -MARGIN || minX >= f.w + MARGIN || maxY <= -MARGIN || minY >= f.h + MARGIN) continue;
            if (Math.max(maxX - minX, maxY - minY) < minExtent(layer)) continue;
            if (layer == Layer.RUNWAY && ft.type == Mvt.LINESTRING) {
                String ref = ft.str("ref");
                for (float[] s : screen) {
                    int last = s.length - 2;
                    if (last >= 2) runwayParts.add(new Runway(ref, s[0], s[1], s[last], s[last + 1]));
                }
            }
            float eps = eps(layer);
            int minPoints = layer.area() ? 3 : 2;
            List<float[]> out = geom.get(layer);
            for (float[] s : screen) {
                float[] d = Simplify.dp(s, eps);
                if (d.length / 2 < minPoints) continue;
                if (out == null) geom.put(layer, out = new ArrayList<>());
                out.add(d);
            }
        }
    }

    MapData build() {
        return new MapData(geom, new ArrayList<>(labels.values()), joinRunways(runwayParts, f.mpp));
    }

    /**
     * A runway crosses tile edges, and each tile holds its piece (plus an overlap): pieces on one line, with the same
     * ref or none, that overlap or nearly touch become one runway from end to end.
     */
    static List<Runway> joinRunways(List<Runway> parts, double mpp) {
        List<Runway> out = new ArrayList<>(parts);
        float side = (float) Math.max(1.5, 40 / mpp), gap = (float) Math.max(2, 150 / mpp);
        boolean joined = true;
        while (joined) {
            joined = false;
            for (int i = 0; i < out.size() && !joined; i++) {
                for (int j = i + 1; j < out.size() && !joined; j++) {
                    Runway m = join(out.get(i), out.get(j), side, gap);
                    if (m != null) {
                        out.set(i, m);
                        out.remove(j);
                        joined = true;
                    }
                }
            }
        }
        return out;
    }

    /** a and b as one runway, or null when they are not pieces of one. */
    private static Runway join(Runway a, Runway b, float side, float gap) {
        if (!a.ref.isEmpty() && !b.ref.isEmpty() && !a.ref.equals(b.ref)) return null;
        float la = a.length(), lb = b.length();
        if (la <= 0 || lb <= 0) return null;
        float ux = (a.x1 - a.x0) / la, uy = (a.y1 - a.y0) / la;
        float vx = (b.x1 - b.x0) / lb, vy = (b.y1 - b.y0) / lb;
        if (Math.abs(ux * vy - uy * vx) > 0.05f) return null;   // more than 3 degrees apart
        // b's ends: across a's line, and along it from a's first end.
        float c0 = (b.x0 - a.x0) * uy - (b.y0 - a.y0) * ux, c1 = (b.x1 - a.x0) * uy - (b.y1 - a.y0) * ux;
        if (Math.abs(c0) > side || Math.abs(c1) > side) return null;
        float t0 = (b.x0 - a.x0) * ux + (b.y0 - a.y0) * uy, t1 = (b.x1 - a.x0) * ux + (b.y1 - a.y0) * uy;
        float lo = Math.min(t0, t1), hi = Math.max(t0, t1);
        if (lo > la + gap || hi < -gap) return null;
        float from = Math.min(0, lo), to = Math.max(la, hi);
        return new Runway(a.ref.isEmpty() ? b.ref : a.ref,
                a.x0 + ux * from, a.y0 + uy * from, a.x0 + ux * to, a.y0 + uy * to);
    }

    private void label(Mvt.Feature ft, float px, float py) {
        if (!(px > -MARGIN && px < f.w + MARGIN && py > -MARGIN && py < f.h + MARGIN)) return;
        String cls = ft.str("class");
        // The local name, in its own script: a Hungarian TV near Vienna should say Wien, as the signs do.
        String name = ft.str("name");
        if (name == null || name.isEmpty()) name = ft.str("name:latin");
        String kind = null, icao = "";
        if ("place".equals(ft.layer)) {
            if ("city".equals(cls) || "town".equals(cls)) kind = cls;
            else if ("village".equals(cls) && villages) kind = "village";
            else if (("suburb".equals(cls) || "quarter".equals(cls)) && villages) kind = "suburb";
        } else if ("aerodrome_label".equals(ft.layer)) {
            String iata = code(ft.str("iata"), 3);
            icao = code(ft.str("icao"), 4);
            if (!iata.isEmpty()) {
                kind = "airport";
                name = iata;
            } else if (!icao.isEmpty()) {
                // Not drawn (the painter draws IATA airports only), but the runway line may be about it.
                kind = "airfield";
                name = icao;
            }
        }
        if (kind == null || name == null || name.isEmpty()) return;
        double rank = ft.num("rank");
        String key = kind + '\u0000' + name;
        // A place sits in the buffer of its neighbour tiles too: the first copy wins.
        if (!labels.containsKey(key)) {
            labels.put(key, new Label(kind, name, icao, Math.round(px), Math.round(py), Double.isNaN(rank) ? 0 : (int) rank));
        }
    }

    /** An airport code of n letters or digits, upper case, or "" (missing, or something else in the tag). */
    static String code(String v, int n) {
        if (v == null) return "";
        String c = v.trim().toUpperCase(java.util.Locale.ROOT);
        if (c.length() != n) return "";
        for (int i = 0; i < n; i++) {
            char ch = c.charAt(i);
            if (!((ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9'))) return "";
        }
        return c;
    }

    private Layer layerOf(Mvt.Feature ft) {
        String l = ft.layer, c = ft.str("class");
        if (c == null) c = "";
        switch (l) {
            case "water":
                return "swimming_pool".equals(c) ? null : Layer.WATER;
            case "waterway":
                return "river".equals(c) ? Layer.RIVER : "canal".equals(c) ? Layer.CANAL : null;
            case "landcover":
                if ("wood".equals(c)) return Layer.WOOD;
                return "grass".equals(c) || "wetland".equals(c) ? Layer.GRASS : null;
            case "park":
                return Layer.PARK;
            case "landuse":
                switch (c) {
                    case "residential": case "suburb": case "quarter": case "neighbourhood": return Layer.URBAN;
                    case "industrial": case "commercial": case "retail": case "railway": return Layer.INDUSTRIAL;
                    default: return null;
                }
            case "transportation":
                // Tunnels are underground: drawing them would put a motorway through a lake.
                if ("tunnel".equals(ft.str("brunnel"))) return null;
                switch (c) {
                    case "motorway": return Layer.MOTORWAY;
                    case "trunk": return Layer.TRUNK;
                    case "primary": return Layer.PRIMARY;
                    case "secondary": return Layer.SECONDARY;
                    case "tertiary": return tertiary ? Layer.TERTIARY : null;
                    case "minor": return minor ? Layer.MINOR : null;
                    case "rail": return Layer.RAIL;
                    default: return null;
                }
            case "aeroway":
                if ("runway".equals(c)) return Layer.RUNWAY;
                if ("taxiway".equals(c)) return Layer.TAXIWAY;
                return "aerodrome".equals(c) || "apron".equals(c) ? Layer.AERODROME : null;
            case "boundary": {
                double admin = ft.num("admin_level"), maritime = ft.num("maritime");
                boolean sea = !Double.isNaN(maritime) && maritime != 0;
                return !Double.isNaN(admin) && admin <= 6 && !sea ? Layer.BOUNDARY : null;
            }
            default:
                return null;
        }
    }

    /** Smallest drawn size in px (width or height of the feature's box), from the prototype. */
    private static float minExtent(Layer l) {
        switch (l) {
            case WATER: case MINOR: case AERODROME: return 3;
            case WOOD: return 6;
            case GRASS: case PARK: return 8;
            case URBAN: return 4;
            case INDUSTRIAL: return 5;
            default: return 0;
        }
    }

    /** Simplification tolerance in px: looser for soft areas, tight for roads people recognise. */
    private static float eps(Layer l) {
        switch (l) {
            case MINOR: case URBAN: case INDUSTRIAL: return 0.8f;
            case TERTIARY: return 0.7f;
            case WOOD: case GRASS: case PARK: return 0.9f;
            default: return 0.5f;
        }
    }
}

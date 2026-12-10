package com.gathin.overhead;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The map as one bitmap, (w + 96) x (h + 96) so it can drift 48 px each way: a port of the mockup's mapCanvas and
 * drawLabels. Drawn once per style and map on a worker thread (a software canvas), never per frame. Every style
 * has an opaque background, so the bitmap is RGB_565 (half the memory of ARGB), with dithering against banding.
 */
final class MapPainter {
    /** The margin round the screen, px. */
    static final int M = 48;

    private MapPainter() {}

    /** The map for {@code data} (null: just the background and grid, while the map loads) in style {@code s}. */
    static Bitmap paint(MapData data, Styles.Style s, int w, int h) {
        float k = h / 1080f;
        Bitmap bmp = Bitmap.createBitmap(w + 2 * M, h + 2 * M, Bitmap.Config.RGB_565);
        Canvas g = new Canvas(bmp);
        g.translate(M, M);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        if (s.aurora) {
            p.setShader(new LinearGradient(0, -M, 0, h + M, Styles.c("#060818"), Styles.c("#0b1233"),
                    Shader.TileMode.CLAMP));
        } else {
            p.setColor(s.bg);
        }
        g.drawRect(-M, -M, w + M, h + M, p);
        p.setShader(null);

        if (s.grid != 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(s.grid);
            float step = 80 * k;
            for (int i = 0; -M + i * step <= w + M; i++) {
                float x = -M + i * step;
                // As the mockup: a line every 400 px of its own frame would be thicker, and none falls on one.
                p.setStrokeWidth((Math.round(x / k) % 400 == 0 ? 1.6f : .8f) * k);
                g.drawLine(x, -M, x, h + M, p);
            }
            for (int i = 0; -M + i * step <= h + M; i++) {
                float y = -M + i * step;
                p.setStrokeWidth((Math.round(y / k) % 400 == 0 ? 1.6f : .8f) * k);
                g.drawLine(-M, y, w + M, y, p);
            }
        }

        if (data != null) {
            Path path = new Path();
            p.setStyle(Paint.Style.FILL);
            Layer[] areas = {Layer.GRASS, Layer.PARK, Layer.WOOD, Layer.URBAN, Layer.INDUSTRIAL, Layer.AERODROME};
            for (Layer l : areas) {
                int fill = s.fill[l.ordinal()];
                if (fill == 0 || !build(path, data, l, true)) continue;
                p.setColor(fill);
                g.drawPath(path, p);
            }
            if (build(path, data, Layer.WATER, true)) {
                if (!s.outlineWater && s.fill[Layer.WATER.ordinal()] != 0) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(s.fill[Layer.WATER.ordinal()]);
                    g.drawPath(path, p);
                }
                if (s.waterStroke != 0) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(s.waterStroke);
                    p.setStrokeWidth((s.outlineWater ? 1.3f : .9f) * k);
                    g.drawPath(path, p);
                }
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            stroke(g, p, path, data, Layer.CANAL, s.river, 1.2f * k);
            stroke(g, p, path, data, Layer.RIVER, s.river, 2f * k);
            Layer[] roads = {Layer.MINOR, Layer.TERTIARY, Layer.SECONDARY, Layer.PRIMARY, Layer.TRUNK, Layer.MOTORWAY};
            for (Layer l : roads) stroke(g, p, path, data, l, s.line[l.ordinal()], s.width[l.ordinal()] * k);
            p.setPathEffect(new DashPathEffect(new float[] {5 * k, 4 * k}, 0));
            stroke(g, p, path, data, Layer.RAIL, s.line[Layer.RAIL.ordinal()], s.width[Layer.RAIL.ordinal()] * k);
            p.setPathEffect(new DashPathEffect(new float[] {10 * k, 5 * k, 2 * k, 5 * k}, 0));
            stroke(g, p, path, data, Layer.BOUNDARY, s.line[Layer.BOUNDARY.ordinal()],
                    s.width[Layer.BOUNDARY.ordinal()] * k);
            p.setPathEffect(null);
            stroke(g, p, path, data, Layer.TAXIWAY, s.line[Layer.TAXIWAY.ordinal()],
                    s.width[Layer.TAXIWAY.ordinal()] * k);
            if (build(path, data, Layer.RUNWAY, false)) {
                p.setStrokeCap(Paint.Cap.BUTT);
                p.setColor(s.line[Layer.RUNWAY.ordinal()]);
                p.setStrokeWidth(s.width[Layer.RUNWAY.ordinal()] * k);
                g.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                g.drawPath(path, p);
            }
            labels(g, data, s, w, h, k);
        }
        return bmp;
    }

    private static void stroke(Canvas g, Paint p, Path path, MapData data, Layer l, int colour, float width) {
        if (colour == 0 || !build(path, data, l, false)) return;
        p.setColor(colour);
        p.setStrokeWidth(width);
        g.drawPath(path, p);
    }

    /** All of a layer's parts in one path; false when the layer is empty. Rings fill by their winding. */
    private static boolean build(Path path, MapData data, Layer l, boolean close) {
        path.rewind();
        path.setFillType(Path.FillType.WINDING);
        List<float[]> parts = data.geom.get(l);
        if (parts == null || parts.isEmpty()) return false;
        for (float[] pts : parts) {
            if (pts.length < 4) continue;
            path.moveTo(pts[0], pts[1]);
            for (int i = 2; i + 1 < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
            if (close) path.close();
        }
        return !path.isEmpty();
    }

    private static int priority(String kind) {
        switch (kind) {
            case "city": return 0;
            case "airport": return 1;
            case "town": return 2;
            case "suburb": return 3;
            case "village": return 4;
            default: return -1;
        }
    }

    /**
     * Place names, most important first; one that would touch an earlier one (with the mockup's spacing pads: town
     * 60, suburb and village 46) or the screen edge is left out, so the map never gets busier at small radii.
     */
    private static void labels(Canvas g, MapData data, Styles.Style s, int w, int h, float k) {
        List<Label> list = new ArrayList<>();
        for (Label l : data.labels) if (l.kind != null && l.name != null && priority(l.kind) >= 0) list.add(l);
        Collections.sort(list, (a, b) -> {
            int d = priority(a.kind) - priority(b.kind);
            return d != 0 ? d : Integer.compare(a.rank, b.rank);
        });
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        Path plane = Shapes.plane();
        List<float[]> boxes = new ArrayList<>();
        float big = s.big * k;
        for (Label l : list) {
            float size;
            boolean bold = false, dot = true, airport = false;
            int col = s.label;
            float spacing = 0;
            String txt = s.upper ? l.name.toUpperCase(Locale.ROOT) : l.name;
            switch (l.kind) {
                case "city":
                    size = 34; bold = true; spacing = s.light ? .18f : .08f; dot = false;
                    txt = l.name.toUpperCase(Locale.ROOT);
                    break;
                case "airport":
                    size = 17; bold = true; airport = true;
                    break;
                case "town":
                    size = 14; col = s.labelDim;
                    break;
                case "suburb":
                    size = 12.5f; col = s.labelDim; dot = false;
                    break;
                default:
                    size = 12; col = s.labelDim;
                    break;
            }
            size *= big;
            p.setTypeface(bold ? s.bold : s.regular);
            p.setTextSize(size);
            p.setLetterSpacing(spacing);
            // The mockup's "✈ " prefix, drawn as the plane shape: the TV's fonts would pick a colour emoji.
            float icon = airport ? size * 1.25f : 0;
            float tw = p.measureText(txt) + icon;
            float x = dot ? l.x + 8 * k : l.x - tw / 2, y = l.y + size * .35f;
            float pad = ("town".equals(l.kind) ? 60 : "suburb".equals(l.kind) || "village".equals(l.kind) ? 46 : 12) * k;
            float[] b = {x - pad, y - size - pad / 2, x + tw + pad, y + 6 * k + pad / 2};
            if (b[2] < 10 * k || b[0] > w - 10 * k || b[1] < 10 * k || b[3] > h - 10 * k) continue;
            boolean hit = false;
            for (float[] o : boxes) {
                if (b[0] < o[2] && b[2] > o[0] && b[1] < o[3] && b[3] > o[1]) { hit = true; break; }
            }
            if (hit) continue;
            boxes.add(b);
            p.setColor(Styles.alpha(col, "city".equals(l.kind) ? .75f : .8f));
            p.setStyle(Paint.Style.FILL);
            if (dot) g.drawCircle(l.x, l.y, ("town".equals(l.kind) ? 3 : 2.2f) * k, p);
            if (airport) {
                g.save();
                g.translate(x + size * .45f, y - size * .35f);
                g.rotate(90);
                float sc = size / 26f;
                g.scale(sc, sc);
                g.drawPath(plane, p);
                g.restore();
            }
            g.drawText(txt, x + icon, y, p);
        }
    }
}

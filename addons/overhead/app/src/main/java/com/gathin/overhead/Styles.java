package com.gathin.overhead;

import android.graphics.Typeface;

/**
 * The six looks, ported from the approved mockup's STYLES. Colours are ARGB ints; widths and sizes are in mockup
 * pixels (a 1920x1080 frame) and get multiplied by the screen's height / 1080 where they are drawn.
 * The mockup's web fonts are approximated with the TV's own: monospace for radar and retro, sans-serif for the rest.
 */
final class Styles {
    static final int ICON_BLIP = 0, ICON_PLANE = 1, ICON_TRI = 2;

    static final class Style {
        final String id;
        int bg;
        int icon = ICON_PLANE;
        boolean light, upper, outlineWater, rings, scan, compass, aurora, wideTrail;
        /** Text size factor: retro and aurora have bigger type. */
        float big = 1;
        /** 0: no grid. */
        int grid;
        /** Fill per Layer ordinal, 0: not filled. */
        final int[] fill = new int[Layer.values().length];
        /** Stroke colour and width per Layer ordinal, for the line layers. */
        final int[] line = new int[Layer.values().length];
        final float[] width = new float[Layer.values().length];
        /** 0: no outline round the water. */
        int waterStroke;
        int river;
        int label, labelDim, halo, hud, hudBg, ring, sweep;
        /** Colours by altitude, low to high (one colour: all the same). */
        int[] alt;
        /** Glow radius in mockup px, 0: none. */
        float glow;
        Typeface regular, bold, thin;

        Style(String id) { this.id = id; }

        void road(Layer layer, int colour, float w) {
            line[layer.ordinal()] = colour;
            width[layer.ordinal()] = w;
        }

        void fill(Layer layer, int colour) {
            fill[layer.ordinal()] = colour;
        }

        /** The label colour for planes: dark on the light style, white on chart and aurora, else the HUD colour. */
        int planeLabel() {
            if (light) return 0xFF111111;
            if ("chart".equals(id) || "aurora".equals(id)) return 0xFFFFFFFF;
            return hud;
        }

        /** The colour for an altitude in feet, as the mockup's altColor: 0 to 40,000 ft across the ramp. */
        int altColour(double ft) {
            int n = alt.length;
            if (n == 1) return alt[0];
            double t = clamp(ft / 40000, 0, 1) * (n - 1);
            int i = Math.min(n - 2, (int) Math.floor(t));
            double f = t - i;
            int a = alt[i], b = alt[i + 1];
            int r = mix((a >> 16) & 255, (b >> 16) & 255, f);
            int g = mix((a >> 8) & 255, (b >> 8) & 255, f);
            int bl = mix(a & 255, b & 255, f);
            return 0xFF000000 | (r << 16) | (g << 8) | bl;
        }
    }

    static final Style[] ALL = build();

    private Styles() {}

    /** The style with this id, the first (radar) when it is unknown. */
    static Style get(String id) {
        for (Style s : ALL) if (s.id.equals(id)) return s;
        return ALL[0];
    }

    private static Style[] build() {
        Typeface mono = Typeface.MONOSPACE;
        Typeface monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        Typeface sans = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface sansMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        Typeface sansLight = Typeface.create("sans-serif-light", Typeface.NORMAL);

        Style radar = new Style("radar");
        radar.bg = c("#03110c");
        radar.icon = ICON_BLIP;
        radar.fill(Layer.URBAN, c("#05190f"));
        radar.fill(Layer.INDUSTRIAL, c("#061a12"));
        radar.fill(Layer.WOOD, c("#041510"));
        radar.fill(Layer.GRASS, c("#041510"));
        radar.fill(Layer.PARK, c("#041510"));
        radar.fill(Layer.AERODROME, c("#062418"));
        radar.fill(Layer.WATER, c("#06281d"));
        radar.waterStroke = c("#0d4a34");
        radar.river = c("#0b4430");
        radar.road(Layer.MINOR, c("#082419"), .5f);
        radar.road(Layer.TERTIARY, c("#0a2c1f"), .8f);
        radar.road(Layer.SECONDARY, c("#0b3626"), 1.1f);
        radar.road(Layer.PRIMARY, c("#0e4231"), 1.5f);
        radar.road(Layer.TRUNK, c("#105036"), 2f);
        radar.road(Layer.MOTORWAY, c("#13603f"), 2.4f);
        radar.road(Layer.RAIL, c("#0b3626"), 1f);
        radar.road(Layer.RUNWAY, c("#3fae7d"), 5f);
        radar.road(Layer.TAXIWAY, c("#1b6b48"), 1.2f);
        radar.road(Layer.BOUNDARY, c("#0f5b3f"), 1.2f);
        radar.label = c("#3fae7d");
        radar.labelDim = c("#22704f");
        radar.hud = c("#2bff9a");
        radar.hudBg = rgba(3, 17, 12, .78f);
        radar.ring = c("#0f5b3f");
        radar.sweep = c("#2bff9a");
        radar.alt = new int[] {c("#2bff9a")};
        radar.glow = 12;
        radar.rings = true;
        fonts(radar, mono, monoBold, mono);

        Style minimal = new Style("minimal");
        minimal.bg = c("#f3f1ec");
        minimal.light = true;
        minimal.fill(Layer.URBAN, c("#ebe8e1"));
        minimal.fill(Layer.INDUSTRIAL, c("#e6e2d9"));
        minimal.fill(Layer.WOOD, c("#e2e6da"));
        minimal.fill(Layer.GRASS, c("#e6e9df"));
        minimal.fill(Layer.PARK, c("#e4e8dc"));
        minimal.fill(Layer.AERODROME, c("#e4e0d6"));
        minimal.fill(Layer.WATER, c("#cbd9e8"));
        minimal.river = c("#cbd9e8");
        minimal.road(Layer.MINOR, c("#e3dfd6"), .6f);
        minimal.road(Layer.TERTIARY, c("#dcd7cc"), .9f);
        minimal.road(Layer.SECONDARY, c("#d4cec1"), 1.3f);
        minimal.road(Layer.PRIMARY, c("#cac2b3"), 1.8f);
        minimal.road(Layer.TRUNK, c("#c0b7a6"), 2.2f);
        minimal.road(Layer.MOTORWAY, c("#b4aa96"), 2.8f);
        minimal.road(Layer.RAIL, c("#c7c1b5"), 1f);
        minimal.road(Layer.RUNWAY, c("#8a8478"), 5f);
        minimal.road(Layer.TAXIWAY, c("#c4bdb0"), 1.2f);
        minimal.road(Layer.BOUNDARY, c("#c9c3b8"), 1.2f);
        minimal.label = c("#7d776b");
        minimal.labelDim = c("#a39d91");
        minimal.hud = c("#1d1d1d");
        minimal.hudBg = rgba(255, 255, 255, .88f);
        minimal.ring = minimal.label;
        minimal.sweep = minimal.hud;
        minimal.alt = new int[] {c("#1d1d1d")};
        fonts(minimal, sans, sansMedium, sansLight);

        // The dark minimal: the same flat drawing and fonts, muted slate and low contrast, no glow. light = false, so
        // trails are solid fading lines and the card has a faint outline; nothing on the map passes about 35% luminance.
        Style dusk = new Style("dusk");
        dusk.bg = c("#24272c");
        dusk.fill(Layer.URBAN, c("#2a2d33"));
        dusk.fill(Layer.INDUSTRIAL, c("#2c2e33"));
        dusk.fill(Layer.WOOD, c("#262c29"));
        dusk.fill(Layer.GRASS, c("#272c2a"));
        dusk.fill(Layer.PARK, c("#262d2a"));
        dusk.fill(Layer.AERODROME, c("#2d3036"));
        dusk.fill(Layer.WATER, c("#26303b"));
        dusk.river = c("#2c3743");
        dusk.road(Layer.MINOR, c("#2f3238"), .6f);
        dusk.road(Layer.TERTIARY, c("#34383e"), .9f);
        dusk.road(Layer.SECONDARY, c("#3a3e45"), 1.3f);
        dusk.road(Layer.PRIMARY, c("#42464e"), 1.8f);
        dusk.road(Layer.TRUNK, c("#4a4f57"), 2.2f);
        dusk.road(Layer.MOTORWAY, c("#535861"), 2.8f);
        dusk.road(Layer.RAIL, c("#3b3f46"), 1f);
        dusk.road(Layer.RUNWAY, c("#585d66"), 5f);
        dusk.road(Layer.TAXIWAY, c("#3d4148"), 1.2f);
        dusk.road(Layer.BOUNDARY, c("#3a3e45"), 1.2f);
        dusk.label = c("#7f858f");
        dusk.labelDim = c("#5d636c");
        dusk.hud = c("#d8d4cb");
        dusk.hudBg = rgba(36, 39, 44, .88f);
        dusk.ring = dusk.label;
        dusk.sweep = dusk.hud;
        dusk.alt = new int[] {c("#d8d4cb")};
        fonts(dusk, sans, sansMedium, sansLight);

        Style retro = new Style("retro");
        retro.bg = c("#0b0702");
        retro.icon = ICON_TRI;
        retro.big = 1.3f;
        retro.upper = true;
        retro.grid = c("#1e1304");
        retro.waterStroke = c("#a8640f");
        retro.river = c("#8a520c");
        retro.outlineWater = true;
        retro.road(Layer.MINOR, c("#1c1104"), .6f);
        retro.road(Layer.TERTIARY, c("#261805"), .8f);
        retro.road(Layer.SECONDARY, c("#352106"), 1.1f);
        retro.road(Layer.PRIMARY, c("#4a2c07"), 1.4f);
        retro.road(Layer.TRUNK, c("#5e3909"), 1.8f);
        retro.road(Layer.MOTORWAY, c("#7a4a0c"), 2.2f);
        retro.road(Layer.RAIL, c("#352106"), 1f);
        retro.road(Layer.RUNWAY, c("#d98b1c"), 4f);
        retro.road(Layer.TAXIWAY, c("#5e3909"), 1f);
        retro.road(Layer.BOUNDARY, c("#3a2406"), 1.2f);
        retro.label = c("#d98b1c");
        retro.labelDim = c("#8a560f");
        retro.hud = c("#ffb02e");
        retro.hudBg = rgba(11, 7, 2, .84f);
        retro.ring = retro.labelDim;
        retro.sweep = retro.hud;
        retro.alt = new int[] {c("#ffb02e")};
        retro.glow = 8;
        retro.scan = true;
        fonts(retro, mono, monoBold, mono);

        Style chart = new Style("chart");
        chart.bg = c("#0d2b52");
        chart.grid = c("#17406f");
        chart.fill(Layer.URBAN, c("#0f3160"));
        chart.fill(Layer.INDUSTRIAL, c("#103362"));
        chart.fill(Layer.WOOD, c("#0e3059"));
        chart.fill(Layer.GRASS, c("#0e3059"));
        chart.fill(Layer.PARK, c("#0e3059"));
        chart.fill(Layer.AERODROME, c("#15406f"));
        chart.fill(Layer.WATER, c("#123a6b"));
        chart.waterStroke = c("#5d8fd0");
        chart.river = c("#3f74b8");
        chart.road(Layer.MINOR, c("#163d6b"), .5f);
        chart.road(Layer.TERTIARY, c("#1b4677"), .8f);
        chart.road(Layer.SECONDARY, c("#235086"), 1.1f);
        chart.road(Layer.PRIMARY, c("#2c5a92"), 1.5f);
        chart.road(Layer.TRUNK, c("#3a6aa6"), 1.9f);
        chart.road(Layer.MOTORWAY, c("#4a7bbd"), 2.4f);
        chart.road(Layer.RAIL, c("#2c5a92"), 1f);
        chart.road(Layer.RUNWAY, c("#cfe2ff"), 5f);
        chart.road(Layer.TAXIWAY, c("#5d8fd0"), 1.2f);
        chart.road(Layer.BOUNDARY, c("#4a7bbd"), 1.3f);
        chart.label = c("#a9c8f0");
        chart.labelDim = c("#6f95c7");
        chart.hud = c("#ffffff");
        chart.hudBg = rgba(13, 43, 82, .86f);
        chart.ring = chart.labelDim;
        chart.sweep = chart.hud;
        chart.alt = new int[] {c("#ffd166"), c("#ffffff"), c("#7fd1ff")};
        chart.compass = true;
        fonts(chart, sans, sansMedium, sansLight);

        Style aurora = new Style("aurora");
        aurora.bg = c("#070a1c");
        aurora.big = 1.15f;
        aurora.aurora = true;
        aurora.fill(Layer.URBAN, c("#0b1029"));
        aurora.fill(Layer.INDUSTRIAL, c("#0b112b"));
        aurora.fill(Layer.WOOD, c("#090e25"));
        aurora.fill(Layer.GRASS, c("#090e25"));
        aurora.fill(Layer.PARK, c("#090e25"));
        aurora.fill(Layer.AERODROME, c("#10173a"));
        aurora.fill(Layer.WATER, c("#0d1638"));
        aurora.waterStroke = c("#17225a");
        aurora.river = c("#141e4e");
        aurora.road(Layer.MINOR, c("#0e1434"), .5f);
        aurora.road(Layer.TERTIARY, c("#11183b"), .8f);
        aurora.road(Layer.SECONDARY, c("#151d44"), 1.1f);
        aurora.road(Layer.PRIMARY, c("#1a2350"), 1.5f);
        aurora.road(Layer.TRUNK, c("#1f295c"), 1.9f);
        aurora.road(Layer.MOTORWAY, c("#283369"), 2.3f);
        aurora.road(Layer.RAIL, c("#151d44"), 1f);
        aurora.road(Layer.RUNWAY, c("#5b6aa8"), 4.5f);
        aurora.road(Layer.TAXIWAY, c("#26306a"), 1f);
        aurora.road(Layer.BOUNDARY, c("#1f295c"), 1.2f);
        aurora.label = c("#5b6aa8");
        aurora.labelDim = c("#38427a");
        aurora.halo = c("#080c22");
        aurora.hud = c("#e9ecff");
        aurora.hudBg = rgba(16, 20, 48, .6f);
        aurora.ring = aurora.labelDim;
        aurora.sweep = aurora.hud;
        aurora.alt = new int[] {c("#ff7a59"), c("#ffc06b"), c("#7bf1d8"), c("#8fa8ff"), c("#d79bff")};
        aurora.glow = 16;
        aurora.wideTrail = true;
        fonts(aurora, sans, sansMedium, sansLight);

        Style[] all = {radar, minimal, dusk, retro, chart, aurora};
        for (Style s : all) if (s.halo == 0) s.halo = s.bg;
        return all;
    }

    private static void fonts(Style s, Typeface regular, Typeface bold, Typeface thin) {
        s.regular = regular;
        s.bold = bold;
        s.thin = thin;
    }

    static int c(String hex) {
        return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
    }

    static int rgba(int r, int g, int b, float a) {
        return (Math.round(a * 255) << 24) | (r << 16) | (g << 8) | b;
    }

    /** The colour with its alpha multiplied by {@code a}. */
    static int alpha(int colour, float a) {
        int base = colour >>> 24;
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (na << 24) | (colour & 0xFFFFFF);
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int mix(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }
}

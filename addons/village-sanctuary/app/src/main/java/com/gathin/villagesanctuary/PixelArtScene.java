package com.gathin.villagesanctuary;

import java.util.Arrays;

/**
 * Software 320x180 pixel-art rasterizer for Village Sanctuary.
 * Renders directly into a caller-owned ARGB_8888 int[57600] buffer with zero per-frame allocations.
 */
final class PixelArtScene {

    static final int W = SanctuaryConfig.PIXEL_WIDTH;
    static final int H = SanctuaryConfig.PIXEL_HEIGHT;

    private static final int HORIZON_Y = 106;

    // 4x4 ordered Bayer matrix (values 0..15) for authentic dithered pixel skies & water gradients.
    private static final int[] BAYER_4X4 = {
             0,  8,  2, 10,
            12,  4, 14,  6,
             3, 11,  1,  9,
            15,  7, 13,  5
    };

    // Fixed star field in open sky bands (avoiding thick canopy corners where mostly occluded).
    private static final int[] STAR_X = {
            135, 144, 152, 161, 173, 184, 219, 228, 236, 245, 259, 268, 278, 289, 298, 309,
            140, 158, 170, 222, 233, 248, 264, 276, 292, 306, 149, 176, 227, 254, 271, 285
    };
    private static final int[] STAR_Y = {
             34,  46,  28,  52,  39,  61,  24,  44,  31,  56,  22,  48,  36,  54,  28,  45,
             66,  72,  64,  68,  76,  69,  60,  73,  65,  71,  51,  48,  57,  41,  63,  78
    };

    // Pre-computed foliage cluster discs: [x, y, radius, tier(0=dark,1=mid,2=lit), swayWeightScaled10]
    private static final int[] CANOPY_CLUSTERS = {
            // Left tree crown framing top-left and reaching across upper center
             14, 12, 26, 0,  8,    44,  8, 28, 0,  7,    82, 10, 27, 0,  8,   114, 16, 24, 0, 10,
            142, 20, 22, 0, 11,    16, 30, 18, 0, 10,    42, 28, 18, 0,  8,    96, 28, 19, 0, 10,
             18, 10, 20, 1,  8,    48,  7, 22, 1,  7,    84,  8, 21, 1,  8,   114, 14, 18, 1, 10,
            142, 18, 16, 1, 11,    22, 26, 14, 1, 10,   100, 24, 14, 1, 10,   128, 28, 13, 1, 12,
             26,  8, 12, 2,  9,    56,  6, 13, 2,  8,    90,  7, 13, 2,  9,   118, 12, 11, 2, 10,
            146, 15, 10, 2, 12,    30, 22,  9, 2, 10,   105, 22,  9, 2, 11,

            // Right leaning tree crown framing upper-right & bridging canopy
            174, 16, 25, 0, 10,   206, 10, 28, 0,  8,   240, 12, 26, 0,  9,   272, 14, 24, 0, 10,
            302, 18, 22, 0, 11,   226, 26, 18, 0, 10,   262, 28, 16, 0, 11,   298, 30, 17, 0, 12,
            174, 13, 19, 1, 10,   206,  8, 22, 1,  8,   240, 10, 20, 1,  9,   272, 12, 18, 1, 10,
            302, 15, 16, 1, 11,   230, 24, 13, 1, 10,   266, 25, 11, 1, 11,   160, 28, 12, 1, 12,
            178, 11, 12, 2, 11,   208,  7, 13, 2,  8,   242,  9, 12, 2,  9,   274, 11, 11, 2, 11,
            304, 14, 10, 2, 12,   164, 26,  8, 2, 12,   234, 22,  8, 2, 11,

            // Delicate drooping leafy twigs beneath boughs (extra wind response)
             32, 44,  9, 1, 14,    38, 48,  6, 2, 15,   112, 36,  8, 1, 14,   136, 39,  7, 2, 15,
            162, 42,  8, 1, 14,   234, 42,  8, 1, 14,   254, 41,  7, 2, 15,   288, 44,  9, 1, 14
    };

    // 4x6 pixel bitmap font glyphs for uppercase alphanumeric HUD + digits + symbol markers.
    // Each char encoded as 6 rows of 4 bits (LSB = rightmost column, MSB bit3 = leftmost column).
    private static final int[] FONT_DIGITS = {
            0b0110_1001_1001_1001_1001_0110, // 0
            0b0010_0110_0010_0010_0010_0111, // 1
            0b0110_1001_0010_0100_1000_1111, // 2
            0b1110_0001_0110_0001_0001_1110, // 3
            0b1001_1001_1111_0001_0001_0001, // 4
            0b1111_1000_1110_0001_0001_1110, // 5
            0b0111_1000_1110_1001_1001_0110, // 6
            0b1111_0001_0010_0100_0100_0100, // 7
            0b0110_1001_0110_1001_1001_0110, // 8
            0b0110_1001_0111_0001_0001_1110  // 9
    };

    private static final int[] FONT_AZ = {
            0b0110_1001_1111_1001_1001_1001, // A
            0b1110_1001_1110_1001_1001_1110, // B
            0b0111_1000_1000_1000_1000_0111, // C
            0b1110_1001_1001_1001_1001_1110, // D
            0b1111_1000_1110_1000_1000_1111, // E
            0b1111_1000_1110_1000_1000_1000, // F
            0b0111_1000_1011_1001_1001_0110, // G
            0b1001_1001_1111_1001_1001_1001, // H
            0b0111_0010_0010_0010_0010_0111, // I
            0b0011_0001_0001_0001_1001_0110, // J
            0b1001_1010_1100_1010_1001_1001, // K
            0b1000_1000_1000_1000_1000_1111, // L
            0b1001_1111_1111_1001_1001_1001, // M
            0b1001_1101_1011_1001_1001_1001, // N
            0b0110_1001_1001_1001_1001_0110, // O
            0b1110_1001_1110_1000_1000_1000, // P
            0b0110_1001_1001_1011_0110_0001, // Q
            0b1110_1001_1110_1010_1001_1001, // R
            0b0111_1000_0110_0001_0001_1110, // S
            0b1111_0100_0100_0100_0100_0100, // T
            0b1001_1001_1001_1001_1001_0110, // U
            0b1001_1001_1001_1001_0110_0110, // V
            0b1001_1001_1001_1111_1111_1001, // W
            0b1001_1001_0110_0110_1001_1001, // X
            0b1001_1001_0110_0010_0010_0010, // Y
            0b1111_0001_0010_0100_1000_1111  // Z
    };

    private final char[] scratchText = new char[40];

    void render(SanctuaryModel model, SanctuaryTime.LightingState light, WeatherReport liveWeather,
                int realHour24, int realMinute, int previewRemSec, int[] px) {
        if (px == null || px.length < W * H) return;

        SanctuaryPalette pal = light.palette;
        WeatherKind weather = model.effectiveWeather(liveWeather);
        float effMinute = model.effectiveMinuteOfDay(
                realHour24 * 60f + realMinute,
                liveWeather.sunriseMinute,
                liveWeather.sunsetMinute);
        int dispHour = ((int) effMinute / 60) % 24;
        int dispMin = ((int) effMinute) % 60;
        int dispTempC = Math.round(model.effectiveTempC(liveWeather));

        drawSkyAndCelestials(px, model, light, weather, pal);
        drawClouds(px, model, weather, pal);
        drawLightningBolt(px, model, light);
        drawDistantHorizonAndTemple(px, model, light, weather, pal);
        drawMeadowsAndPond(px, model, light, pal);
        drawVillageHuts(px, model, light, pal);
        drawFootpath(px, pal);
        drawForegroundTrees(px, model, light, pal);
        drawForegroundBushesAndFlowers(px, model, pal);
        drawAtmosphereEffects(px, model, light, weather, pal);

        if (model.hudVisible) {
            drawCornerHud(px, dispHour, dispMin, dispTempC, weather, light.moon > 0.35f, liveWeather.live, model.isPreviewActive());
        }
        if (model.isPreviewActive()) {
            drawPreviewBadge(px, model.currentPreviewLabel(), previewRemSec);
        }
    }

    // -------------------------------------------------------------------------
    // 1. Sky, stars, sun/moon, sunbeams, birds, clouds, lightning
    // -------------------------------------------------------------------------

    private void drawSkyAndCelestials(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                      WeatherKind weather, SanctuaryPalette pal) {
        for (int y = 0; y <= HORIZON_Y; y++) {
            int rowBase = y * W;
            float u = y / (float) HORIZON_Y;
            int rowA, rowB;
            float t;
            if (u < 0.48f) {
                rowA = pal.skyTop;
                rowB = pal.skyMid;
                t = u / 0.48f;
            } else {
                rowA = pal.skyMid;
                rowB = pal.skyHorizon;
                t = (u - 0.48f) / 0.52f;
            }
            int ditherRow = (y & 3) << 2;
            for (int x = 0; x < W; x++) {
                float dt = t + (BAYER_4X4[ditherRow | (x & 3)] - 7.5f) * 0.018f;
                px[rowBase + x] = SanctuaryPalette.lerpColor(rowA, rowB, clamp01(dt));
            }
        }

        // Stars in dusk/night clear or partly-cloudy skies.
        if (light.stars > 0.03f) {
            for (int i = 0; i < STAR_X.length; i++) {
                float twinkle = 0.55f + 0.45f * (float) Math.sin(m.totalTimeSec * (1.8f + (i % 5) * 0.5f) + i * 1.7f);
                int a = (int) (light.stars * twinkle * 235f);
                if (a > 12) {
                    int col = (i % 4 == 0) ? 0xFFFFF4D8 : 0xFFEAF2FF;
                    blendPixel(px, STAR_X[i], STAR_Y[i], col, a);
                }
            }
        }

        // Celestial disc & glow: Sun during day, Moon at dusk/night.
        if (light.sunProgress >= 0f && weather.rainStrength() == 0f && weather != WeatherKind.FOG) {
            float sunArc = (float) Math.sin(light.sunProgress * Math.PI);
            int sx = (int) (226 + light.sunProgress * 64f);
            int sy = (int) (78 - sunArc * 54f);
            drawRadialGlow(px, sx, sy, 26, pal.celestialHalo, 90);
            fillCircle(px, sx, sy, 6, pal.celestial);
        } else if (light.moon > 0.04f) {
            int mx = 252;
            int my = 32;
            int haloA = (int) (light.moon * 96f);
            drawRadialGlow(px, mx, my, 20, pal.celestialHalo, haloA);
            int moonA = (int) (light.moon * 255f);
            for (int dy = -5; dy <= 5; dy++) {
                for (int dx = -5; dx <= 5; dx++) {
                    if (dx * dx + dy * dy <= 24) {
                        // Crisp subtle crater pixel shading.
                        int col = ((dx + dy == 1) || (dx == -2 && dy == 1)) ? 0xFFD4DFF2 : pal.celestial;
                        blendPixel(px, mx + dx, my + dy, col, moonA);
                    }
                }
            }
        }

        // Warm diagonal sunbeams streaming behind right canopy across meadow/temple.
        if (light.sunbeams > 0.04f) {
            int beamStrength = (int) (light.sunbeams * 42f);
            for (int y = 26; y <= HORIZON_Y; y++) {
                int shift = (int) ((y - 26) * 0.68f);
                int row = y * W;
                for (int x = 195 + shift; x < Math.min(W, 290 + shift); x++) {
                    int mod = (x - shift) & 15;
                    if (mod < 7) {
                        int fadeY = (int) (beamStrength * (1f - (y - 26) / 96f));
                        if (fadeY > 2) {
                            px[row + x] = addWarmRgb(px[row + x], 255, 224, 152, fadeY);
                        }
                    }
                }
            }
        }

        // Distant gliding birds over the right fields when calm & clear.
        if (light.moon < 0.25f && weather.rainStrength() == 0f && weather != WeatherKind.FOG) {
            int birdCol = SanctuaryPalette.lerpColor(pal.distantTrees, pal.woodDark, 0.55f);
            for (int i = 0; i < SanctuaryModel.MAX_BIRDS; i++) {
                int bx = Math.round(m.birdX[i]);
                int by = Math.round(m.birdY[i]);
                if (bx < 165 || bx > W - 5 || by > 86) continue;
                boolean wingUp = Math.sin(m.birdPhase[i]) > 0.1f;
                setPixel(px, bx, by, birdCol);
                if (wingUp) {
                    setPixel(px, bx - 1, by - 1, birdCol);
                    setPixel(px, bx - 2, by - 1, birdCol);
                    setPixel(px, bx + 1, by - 1, birdCol);
                    setPixel(px, bx + 2, by - 1, birdCol);
                } else {
                    setPixel(px, bx - 1, by, birdCol);
                    setPixel(px, bx + 1, by, birdCol);
                    setPixel(px, bx - 2, by + 1, birdCol);
                    setPixel(px, bx + 2, by + 1, birdCol);
                }
            }
        }
    }

    private void drawClouds(int[] px, SanctuaryModel m, WeatherKind weather, SanctuaryPalette pal) {
        float cover = weather.cloudCover();
        if (cover <= 0.05f) return;
        int maxCount = Math.max(2, Math.min(SanctuaryModel.MAX_CLOUDS, Math.round(cover * SanctuaryModel.MAX_CLOUDS)));
        int alpha = (weather == WeatherKind.CLEAR) ? 140 : (weather == WeatherKind.PARTLY_CLOUDY ? 205 : 235);

        for (int i = 0; i < maxCount; i++) {
            int cx = Math.round(m.cloudX[i]);
            int cy = Math.round(m.cloudY[i]);
            int v = m.cloudVariant[i];
            drawPixelCloudPuff(px, cx, cy, v == 0 ? 15 : (v == 1 ? 18 : 13), pal.cloudShade, pal.cloudLit, alpha);
        }
    }

    private void drawPixelCloudPuff(int[] px, int cx, int cy, int wHalf, int shadeCol, int litCol, int alpha) {
        for (int dy = -8; dy <= 5; dy++) {
            int y = cy + dy;
            if (y < 0 || y >= HORIZON_Y) continue;
            for (int dx = -wHalf; dx <= wHalf; dx++) {
                int x = cx + dx;
                if (x < 0 || x >= W) continue;
                boolean inside = (dx * dx) / (float) (wHalf * wHalf) + ((dy + 1) * (dy + 1)) / 26f <= 1f
                        || ((dx + wHalf / 3) * (dx + wHalf / 3) + (dy + 3) * (dy + 3)) <= (wHalf * wHalf / 3)
                        || ((dx - wHalf / 3) * (dx - wHalf / 3) + (dy + 2) * (dy + 2)) <= (wHalf * wHalf / 4);
                if (inside) {
                    int col = (dy >= 2) ? shadeCol : litCol;
                    blendPixel(px, x, y, col, alpha);
                }
            }
        }
    }

    private void drawLightningBolt(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light) {
        if (light.moon < 0.05f && m.lightningFlash <= 0.05f) return;
        if (m.lightningAge < 0f || m.lightningAge > 0.25f) return;

        int x = m.lightningAnchorX;
        int seed = m.lightningSeed;
        int col = (m.lightningAge < 0.14f) ? 0xFFFFFFFF : 0xFFD2E2FF;
        int y = 12;
        while (y < 96) {
            seed = seed * 1103515245 + 12345;
            int stepY = 5 + ((seed >>> 16) & 3);
            int dx = (((seed >>> 19) & 7) - 3);
            int nx = Math.max(152, Math.min(308, x + dx));
            int ny = Math.min(98, y + stepY);
            drawLine(px, x, y, nx, ny, col);
            drawLine(px, x + 1, y, nx + 1, ny, 0xFF9BB8F8);
            if (((seed >>> 22) & 3) == 0 && y > 30 && y < 78) {
                drawLine(px, nx, ny, nx + (dx >= 0 ? 10 : -10), ny + 12, 0xFFB8CEFF);
            }
            x = nx;
            y = ny;
        }
    }

    // -------------------------------------------------------------------------
    // 2. Distant horizon, mid-distance trees, stone shikhara temple & waving flag
    // -------------------------------------------------------------------------

    private void drawDistantHorizonAndTemple(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                             WeatherKind weather, SanctuaryPalette pal) {
        // Soft misty horizon tree ridge across width.
        for (int x = 0; x < W; x++) {
            int wave = (int) (Math.sin(x * 0.11f) * 3.5f + Math.cos(x * 0.29f) * 2.5f + Math.sin(x * 0.53f) * 1.5f);
            int topY = 93 + Math.abs(wave);
            if (x > 250 && x < 298) topY = Math.max(topY, 100); // Open sky behind temple shikhara
            for (int y = topY; y <= 109; y++) {
                setPixel(px, x, y, pal.distantTrees);
            }
        }

        // Left background tree behind left hut wing.
        fillRect(px, 21, 78, 25, 106, pal.barkDark);
        drawRoundCanopyCluster(px, 20, 66, 21, pal.midTreeDark, pal.midTreeLit);
        drawRoundCanopyCluster(px, 34, 71, 14, pal.midTreeDark, pal.midTreeLit);

        // Prominent middle-distance tree behind the main hut (matches reference photo!).
        fillRect(px, 134, 74, 139, 107, pal.barkDark);
        drawRoundCanopyCluster(px, 136, 59, 21, pal.midTreeDark, pal.midTreeLit);
        drawRoundCanopyCluster(px, 152, 68, 15, pal.midTreeDark, pal.midTreeLit);
        drawRoundCanopyCluster(px, 120, 69, 13, pal.midTreeDark, pal.midTreeLit);

        // Far-right distant grove behind pond fields.
        drawRoundCanopyCluster(px, 309, 92, 16, pal.midTreeDark, pal.midTreeLit);

        // Stone Shikhara Temple on right meadow horizon (x=254..295, base y=109).
        drawStoneTemple(px, m, light, pal);
    }

    private void drawRoundCanopyCluster(int[] px, int cx, int cy, int r, int darkCol, int litCol) {
        int r2 = r * r;
        int midCol = SanctuaryPalette.lerpColor(darkCol, litCol, 0.52f);
        for (int dy = -r; dy <= r; dy++) {
            int y = cy + dy;
            if (y < 0 || y >= H) continue;
            for (int dx = -r; dx <= r; dx++) {
                int x = cx + dx;
                if (x < 0 || x >= W) continue;
                int dist2 = dx * dx + dy * dy;
                int h = hash2(x, y);
                int n = h & 7;
                if (dist2 <= r2 - n * (r / 3)) {
                    // Radial painterly top-left lighting with organic leaf-stipple hash (zero straight cut lines).
                    float shadeScore = (dx * 0.45f + dy * 0.95f) + ((h >>> 4) & 7) * 0.85f - 2.5f;
                    int col = (shadeScore < -r * 0.12f) ? litCol : (shadeScore < r * 0.34f ? midCol : darkCol);
                    setPixel(px, x, y, col);
                }
            }
        }
    }

    private void drawStoneTemple(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light, SanctuaryPalette pal) {
        int base = 109;
        int stoneMid = SanctuaryPalette.lerpColor(pal.templeLit, pal.templeShade, 0.45f);

        // Plinth foundation platform.
        fillRect(px, 253, base - 3, 296, base, pal.templeShade);
        fillRect(px, 254, base - 3, 295, base - 2, pal.templeLit);

        // Mandapa front porch (left of main shikhara).
        fillRect(px, 256, 97, 271, base - 3, pal.templeShade);
        // 3 slim mandapa stone pillars + warm night lamp between them.
        if (light.templeGlow > 0.05f) {
            fillRect(px, 258, 99, 269, base - 4,
                    SanctuaryPalette.lerpColor(pal.templeShade, 0xFFFF9636, light.templeGlow * 0.85f));
        }
        fillRect(px, 257, 97, 259, base - 3, pal.templeLit);
        fillRect(px, 262, 97, 264, base - 3, pal.templeLit);
        fillRect(px, 268, 97, 270, base - 3, pal.templeLit);

        // Stepped pyramidal Mandapa roof.
        for (int row = 0; row < 7; row++) {
            int ry = 90 + row;
            int left = 263 - row - (row == 6 ? 1 : 0);
            int right = 265 + row + (row == 6 ? 1 : 0);
            fillRect(px, left, ry, right, ry + 1, (row & 1) == 0 ? pal.templeLit : stoneMid);
        }

        // Main Shikhara lower sanctuary base (garbhagriha).
        fillRect(px, 271, 95, 293, base - 3, pal.templeLit);
        fillRect(px, 286, 95, 293, base - 3, pal.templeShade);
        // Temple doorway arch glowing softly warm at dusk/night.
        int doorCol = (light.templeGlow > 0.05f)
                ? SanctuaryPalette.lerpColor(0xFF281C18, 0xFFFFA838, light.templeGlow)
                : 0xFF2E221D;
        fillRect(px, 277, 100, 282, base - 3, doorCol);
        if (light.templeGlow > 0.05f) {
            drawRadialGlow(px, 280, 102, 12, 0xFFFF9A34, (int) (light.templeGlow * 78f));
        }

        // Towering curvilinear Shikhara spire (y = 75..95) with horizontal carved ribs.
        for (int y = 75; y < 95; y++) {
            float u = (y - 75) / 20f;
            float halfW = 1.8f + (float) Math.pow(u, 0.72) * 9.5f;
            int x0 = Math.round(281f - halfW);
            int x1 = Math.round(281f + halfW);
            boolean ledge = (y % 3 == 0);
            for (int x = x0; x <= x1; x++) {
                int col;
                if (x >= 285) {
                    col = pal.templeShade;
                } else if (ledge && x > x0) {
                    col = stoneMid;
                } else {
                    col = pal.templeLit;
                }
                // Vertical carved shikhara pillar channels.
                if (x == 279 || x == 283) {
                    col = SanctuaryPalette.lerpColor(col, pal.templeShade, 0.35f);
                }
                setPixel(px, x, y, col);
            }
        }

        // Amalaka lotus disc & Kalasha finial pinnacle (y = 71..75).
        fillRect(px, 279, 73, 284, 75, stoneMid);
        setPixel(px, 281, 72, pal.templeLit);
        setPixel(px, 281, 71, 0xFFF2C864);

        // Tall flag mast + animated wind-driven saffron-red triangular Dhwaja flag!
        for (int y = 63; y <= 71; y++) {
            setPixel(px, 281, y, 0xFFD9C9AC);
        }
        int flagHi = SanctuaryPalette.lerpColor(pal.flagColor, 0xFFFFA838, 0.35f);
        float flagAmp = 0.75f + Math.min(1.6f, (m.windSpeedKmh + m.gustStrength * 26f) / 16f);
        for (int dx = 1; dx <= 10; dx++) {
            float wave = (float) Math.sin(m.flagPhase - dx * 0.62f) * flagAmp * (dx / 10f);
            float triHalf = (11 - dx) * 0.25f;
            int yTop = Math.round(65.0f + wave - triHalf);
            int yBot = Math.round(65.0f + wave + triHalf);
            for (int y = yTop; y <= yBot; y++) {
                setPixel(px, 281 + dx, y, (y == yTop) ? flagHi : pal.flagColor);
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Open green fields & calm reflective pond with ripples
    // -------------------------------------------------------------------------

    private void drawMeadowsAndPond(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                    SanctuaryPalette pal) {
        // Green grassy plains (y=108..179).
        for (int y = 108; y < H; y++) {
            float u = (y - 108f) / (H - 108f);
            int row = y * W;
            for (int x = 0; x < W; x++) {
                int band = ((y + (int) (Math.sin(x * 0.04f) * 2f)) / 7) & 3;
                int grassCol = (band == 0) ? pal.meadowLit : (band == 1 ? pal.meadowMid : pal.meadowShade);
                // Sunlit sunlit path strip near right fields.
                if (x > 195 && u > 0.12f && u < 0.34f && ((x + y * 2) % 5 != 0)) {
                    grassCol = SanctuaryPalette.lerpColor(grassCol, pal.meadowLit, 0.45f);
                }
                px[row + x] = grassCol;
            }
        }

        // Temple bund lines cutting cleanly across open paddy meadow.
        drawLine(px, 196, 114, 319, 116, pal.meadowShade);
        drawLine(px, 200, 121, 319, 123, pal.meadowLit);

        // Reflective Village Pond (oval crescent in lower right: x=237..319, y=128..150).
        int pcx = 282;
        int pcy = 139;
        float prx = 43f;
        float pry = 11.2f;

        for (int y = 126; y <= 152; y++) {
            for (int x = 236; x < W; x++) {
                float dx = (x - pcx) / prx;
                float dy = (y - pcy) / pry;
                // Organic curved shore edge.
                float shoreWobble = (float) Math.sin(x * 0.16f) * 0.07f;
                float dist = dx * dx + dy * dy + shoreWobble;
                if (dist <= 1.14f && dist > 0.96f) {
                    // Grassy mud rim around pond.
                    setPixel(px, x, y, (y < pcy) ? pal.dirtDark : pal.meadowLit);
                } else if (dist <= 0.96f) {
                    float depthU = clamp01((y - (pcy - pry)) / (2f * pry));
                    int water = SanctuaryPalette.lerpColor(pal.pondDeep, pal.pondSurface, depthU * 0.85f);

                    // Reflected stone temple hint around x=270..290.
                    if (x >= 269 && x <= 290 && y >= 133 && y <= 146) {
                        water = SanctuaryPalette.lerpColor(water, pal.templeLit, 0.22f);
                    }

                    // Broken horizontal pond ripples & glistening sun/moon water reflection.
                    int cx = (light.moon > 0.1f) ? 266 : 280;
                    int shimW = 13 + (int) (Math.sin(m.totalTimeSec * 1.9f + y * 0.7f) * 3f);
                    int segHash = hash2(x >> 2, y + ((int) (m.totalTimeSec * 3f) & 1));
                    if (Math.abs(x - cx) <= shimW && ((segHash & 3) == 0)) {
                        float centerGlow = 1f - Math.abs(x - cx) / (float) (shimW + 1);
                        water = SanctuaryPalette.lerpColor(water, pal.pondHighlight, 0.70f * centerGlow);
                    }

                    setPixel(px, x, y, water);
                }
            }
        }

        // Animated pond surface ripples (rain splashes + fallen leaves + gentle breeze).
        for (int i = 0; i < SanctuaryModel.MAX_RIPPLES; i++) {
            if (!m.rippleActive[i]) continue;
            float prog = m.rippleAge[i] / m.rippleMaxAge[i];
            float rx = 1.5f + m.rippleMaxR[i] * prog;
            float ry = rx * 0.40f;
            int alpha = (int) ((1f - prog) * 195f);
            if (alpha <= 8) continue;

            int cx = Math.round(m.rippleX[i]);
            int cy = Math.round(m.rippleY[i]);
            int steps = Math.max(12, Math.round(rx * 5f));
            for (int s = 0; s < steps; s++) {
                double ang = (s / (double) steps) * Math.PI * 2.0;
                int pxX = cx + (int) Math.round(Math.cos(ang) * rx);
                int pxY = cy + (int) Math.round(Math.sin(ang) * ry);
                float pdx = (pxX - pcx) / prx;
                float pdy = (pxY - pcy) / pry;
                if (pdx * pdx + pdy * pdy < 0.90f) {
                    blendPixel(px, pxX, pxY, pal.pondHighlight, alpha);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Village mud-and-thatch huts, charpai, earthen pots, warm flickering diyas
    // -------------------------------------------------------------------------

    private void drawVillageHuts(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                 SanctuaryPalette pal) {
        // 4A. Rear small hut on center-right behind main hut (x=154..194, y=97..125).
        fillRect(px, 158, 108, 191, 125, pal.mudShade);
        fillRect(px, 158, 120, 191, 125, pal.mudSkirt);
        // Tiny warm rear window
        int smallWin = SanctuaryPalette.lerpColor(0xFF281C16, 0xFFFF9834, light.diyaGlow);
        fillRect(px, 165, 113, 168, 116, smallWin);
        // Rear thatch roof
        drawSlopedRoof(px, 154, 109, 174, 97, 194, 110, pal.thatchLit, pal.thatchMid, pal.thatchShade);

        // 4B. Left side shed wing connected to main hut (x=28..77, y=94..131).
        fillRect(px, 32, 108, 76, 130, pal.mudShade);
        fillRect(px, 32, 122, 76, 130, pal.mudSkirt);
        // Glowing warm left wing window
        fillRect(px, 59, 111, 64, 116, pal.woodDark);
        int wingGlow = SanctuaryPalette.lerpColor(0xFF2B1C12, 0xFFFFA53A, light.diyaGlow * m.diyaFlicker[0]);
        fillRect(px, 60, 112, 63, 115, wingGlow);
        if (light.diyaGlow > 0.05f) {
            drawRadialGlow(px, 61, 113, 11, 0xFFFF8E28, (int) (light.diyaGlow * 110f * m.diyaFlicker[0]));
        }
        // Wooden ladder leaning against far-left wall
        drawLine(px, 35, 115, 38, 129, pal.woodDark);
        drawLine(px, 40, 115, 43, 129, pal.woodDark);
        for (int ly = 117; ly <= 127; ly += 3) {
            drawLine(px, 35, ly, 41, ly, pal.woodDark);
        }
        // Sloped side thatch roof
        drawTrapezoidRoof(px, 37, 94, 78, 92, 26, 110, 77, 110, pal.thatchMid, pal.thatchShade);

        // 4C. Main mud-and-thatch hut (x=76..165, y=80..136).
        // Left gable triangle + wall (x=76..113)
        for (int y = 81; y <= 133; y++) {
            int xStart = (y < 97) ? Math.max(76, 94 - (y - 80)) : 76;
            int col = (y >= 121) ? pal.mudSkirt : pal.mudLit;
            // Soft warm bounce light around doorway glow when active
            fillRect(px, xStart, y, 113, y + 1, col);
        }
        // Veranda shadowed inner wall (x=113..159)
        fillRect(px, 113, 98, 159, 131, pal.mudShade);
        fillRect(px, 113, 122, 159, 131, pal.mudSkirt);

        // Main hut sloping thatch roof overlapping ridge (94, 80) -> front beam (166, 96) -> overhang eaves
        for (int y = 80; y <= 113; y++) {
            int leftX;
            int rightX;
            if (y <= 97) {
                float u = (y - 80) / 17f;
                leftX = Math.round(94 - u * 21f);
                rightX = Math.round(94 + u * 72f);
            } else {
                float u = (y - 97) / 16f;
                leftX = Math.round(94 + u * 16f);
                rightX = Math.round(166 - u * 1f);
            }
            for (int x = leftX; x <= rightX; x++) {
                if (y <= 97 && x < 114 - (97 - y)) {
                    // Front left eaves lip shadow
                    setPixel(px, x, y, pal.thatchShade);
                } else {
                    int ridgeNoise = (hash2(x, y >> 1) & 3);
                    int col = (y > 109) ? pal.thatchShade
                            : (ridgeNoise == 0 ? pal.thatchMid : pal.thatchLit);
                    setPixel(px, x, y, col);
                }
            }
        }
        // Dark eave shadow overhang under thatch
        drawLine(px, 107, 113, 165, 113, pal.woodDark);

        // Raised mud veranda plinth + porch steps (x=94..161, y=130..136)
        fillRect(px, 95, 130, 161, 135, pal.mudLit);
        fillRect(px, 95, 133, 161, 136, pal.mudShade);
        // Center veranda steps
        fillRect(px, 115, 133, 133, 136, pal.mudLit);
        fillRect(px, 117, 135, 131, 137, pal.mudShade);

        // Main Doorway (x=116..125, y=114..131)
        fillRect(px, 115, 113, 126, 131, pal.woodDark);
        int doorBase = SanctuaryPalette.lerpColor(0xFF1E130D, 0xFFFF8624, light.diyaGlow * m.diyaFlicker[1]);
        fillRect(px, 117, 114, 124, 131, doorBase);
        if (light.diyaGlow > 0.04f) {
            int core = SanctuaryPalette.lerpColor(doorBase, 0xFFFFDF78, light.diyaGlow * 0.8f);
            fillRect(px, 119, 122, 122, 130, core);
            drawRadialGlow(px, 120, 123, 22, 0xFFFF8824, (int) (light.diyaGlow * 135f * m.diyaFlicker[1]));
        }

        // Veranda right square glowing window (x=141..147, y=115..120)
        fillRect(px, 140, 114, 148, 121, pal.woodDark);
        int winBase = SanctuaryPalette.lerpColor(0xFF221610, 0xFFFFA938, light.diyaGlow * m.diyaFlicker[2]);
        fillRect(px, 141, 115, 147, 120, winBase);
        if (light.diyaGlow > 0.04f) {
            drawRadialGlow(px, 144, 117, 13, 0xFFFF9630, (int) (light.diyaGlow * 115f * m.diyaFlicker[2]));
        }

        // 3 Wooden Porch Pillars supporting overhang
        fillRect(px, 108, 110, 110, 133, pal.woodDark);
        fillRect(px, 133, 111, 135, 133, pal.woodDark);
        fillRect(px, 155, 111, 157, 133, pal.woodDark);

        // Wooden Charpai (traditional woven cot) on veranda right (x=137..154, y=124..132)
        fillRect(px, 137, 126, 154, 128, pal.woodDark);
        for (int cx = 139; cx <= 152; cx += 2) {
            setPixel(px, cx, 125, pal.thatchLit); // Woven rope mattress highlights
            setPixel(px, cx + 1, 126, pal.thatchMid);
        }
        drawLine(px, 138, 128, 138, 132, pal.woodDark);
        drawLine(px, 143, 128, 143, 132, pal.woodDark);
        drawLine(px, 150, 128, 150, 132, pal.woodDark);
        drawLine(px, 153, 128, 153, 132, pal.woodDark);

        // Earthen Pots (Matkas) around porch & corner matching reference image
        drawEarthenPot(px, 98, 129, 4, pal.mudShade, pal.potClay);
        drawEarthenPot(px, 104, 131, 2, pal.woodDark, pal.potClay);
        drawEarthenPot(px, 146, 131, 2, pal.mudShade, pal.potClay);
        drawEarthenPot(px, 152, 132, 2, pal.mudShade, pal.mudLit);

        // Glowing porch & step oil lamps (Diyas + hanging pillar lanterns)
        if (light.diyaGlow > 0.04f) {
            drawDiyaFlame(px, 112, 120, light.diyaGlow * m.diyaFlicker[3], 13); // left pillar lantern
            drawDiyaFlame(px, 132, 120, light.diyaGlow * m.diyaFlicker[4], 12); // center pillar lantern
            drawDiyaFlame(px, 123, 129, light.diyaGlow * m.diyaFlicker[5], 11); // doorway threshold diya
            drawDiyaFlame(px, 130, 135, light.diyaGlow * m.diyaFlicker[2], 10); // veranda step diya
        }
    }

    private void drawSlopedRoof(int[] px, int xL, int yL, int xPeak, int yPeak, int xR, int yR,
                                int litCol, int midCol, int shadeCol) {
        for (int y = yPeak; y <= Math.max(yL, yR); y++) {
            float u = (y - yPeak) / (float) Math.max(1, yL - yPeak);
            int xs = Math.round(xPeak - (xPeak - xL) * u);
            int xe = Math.round(xPeak + (xR - xPeak) * u);
            for (int x = xs; x <= xe; x++) {
                int h = hash2(x, y >> 1) & 3;
                int col = (y >= yL - 1) ? shadeCol : (h == 0 ? litCol : midCol);
                setPixel(px, x, y, col);
            }
        }
    }

    private void drawTrapezoidRoof(int[] px, int tx0, int ty0, int tx1, int ty1,
                                   int bx0, int by0, int bx1, int by1, int midCol, int shadeCol) {
        for (int y = Math.min(ty0, ty1); y <= Math.max(by0, by1); y++) {
            float u = (y - ty0) / (float) Math.max(1, by0 - ty0);
            int xs = Math.round(tx0 + (bx0 - tx0) * u);
            int xe = Math.round(tx1 + (bx1 - tx1) * u);
            for (int x = xs; x <= xe; x++) {
                int h = hash2(x, y >> 1) & 3;
                setPixel(px, x, y, (y >= by0 - 1 || h == 0) ? shadeCol : midCol);
            }
        }
    }

    private void drawEarthenPot(int[] px, int cx, int bottomY, int r, int shadeCol, int litCol) {
        for (int dy = -r * 2; dy <= 0; dy++) {
            int y = bottomY + dy;
            float span = (dy < -r * 2 + 2) ? r * 0.6f : (float) Math.sqrt(Math.max(0, r * r - (dy + r) * (dy + r)));
            int half = Math.max(1, Math.round(span));
            for (int dx = -half; dx <= half; dx++) {
                setPixel(px, cx + dx, y, (dx <= 0) ? litCol : shadeCol);
            }
        }
    }

    private void drawDiyaFlame(int[] px, int x, int y, float strength, int radius) {
        int glowA = (int) (Math.min(1f, strength) * 145f);
        drawRadialGlow(px, x, y, radius, 0xFFFF8822, glowA);
        if (strength > 0.2f) {
            setPixel(px, x, y, 0xFFFFC848);
            setPixel(px, x, y - 1, 0xFFFFF6B2);
        }
    }

    // -------------------------------------------------------------------------
    // 5. Winding warm dirt path from veranda steps between the two tree trunks
    // -------------------------------------------------------------------------

    private void drawFootpath(int[] px, SanctuaryPalette pal) {
        for (int y = 136; y < H; y++) {
            float u = (y - 136f) / (H - 136f);
            float centerX = 126f + (float) Math.sin(u * 2.2f) * 11f + u * 22f;
            float halfW = 14f + u * 18f;
            int row = y * W;
            for (int x = Math.max(0, (int) (centerX - halfW - 3)); x < Math.min(W, (int) (centerX + halfW + 3)); x++) {
                float d = Math.abs(x - centerX) / halfW;
                int h = hash2(x, y);
                int dither = h & 3;
                if (d < 0.78f || (d < 1.04f && dither != 0)) {
                    int col = ((h & 7) < 2) ? pal.dirtDark : pal.dirtLit;
                    px[row + x] = SanctuaryPalette.lerpColor(px[row + x], col, d < 0.78f ? 0.88f : 0.45f);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 6. Foreground framing banyan/neem trunks, roots, terracotta pot & canopies
    // -------------------------------------------------------------------------

    private void drawForegroundTrees(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                     SanctuaryPalette pal) {
        // Left sturdy trunk rising x=64..84 -> flaring root base x=41..98 at y=156.
        for (int y = 18; y <= 160; y++) {
            float lean = (y < 70) ? (70 - y) * 0.08f : 0f;
            float cx = 73f - lean;
            float halfW;
            if (y < 52) {
                halfW = 7f + (y - 18) * 0.14f;
            } else if (y < 134) {
                halfW = 11.5f;
            } else {
                float flare = (y - 134) / 26f;
                halfW = 11.5f + flare * flare * 20f;
            }
            int x0 = Math.max(0, Math.round(cx - halfW));
            int x1 = Math.min(W - 1, Math.round(cx + halfW));
            for (int x = x0; x <= x1; x++) {
                float u = (x - x0) / Math.max(1f, (float) (x1 - x0));
                int barkPattern = ((x * 5 + y / 4) & 3);
                int col;
                if (u > 0.78f || (u > 0.65f && barkPattern == 0)) {
                    col = pal.barkLit;
                } else if (u < 0.28f || barkPattern == 3) {
                    col = pal.barkDark;
                } else {
                    col = pal.barkMid;
                }
                setPixel(px, x, y, col);
            }
        }

        // Thick main limbs from left trunk extending into canopy (lightly swaying with wind).
        float sx = m.canopySwayX * 0.35f;
        drawThickBranch(px, 68, 46, Math.round(30 + sx), 16, 4, pal);
        drawThickBranch(px, 78, 52, Math.round(134 + sx), 19, 4, pal);
        drawThickBranch(px, 76, 36, Math.round(98 + sx), 8, 3, pal);

        // Right-of-center leaning trunk rising from roots (x=176..196, y=158) -> top fork (x=204..216, y=46).
        for (int y = 26; y <= 159; y++) {
            float u = (159 - y) / 133f;
            float cx = 186f + u * 24f;
            float halfW = (y > 136)
                    ? (7.5f + ((y - 136) / 23f) * ((y - 136) / 23f) * 14f)
                    : (5.2f + (1f - u) * 2.5f);
            int x0 = Math.max(0, Math.round(cx - halfW));
            int x1 = Math.min(W - 1, Math.round(cx + halfW));
            for (int x = x0; x <= x1; x++) {
                float nu = (x - x0) / Math.max(1f, (float) (x1 - x0));
                int col;
                if (nu < 0.24f || ((x * 3 + y / 5) & 3) == 3) {
                    col = pal.barkLit; // Catching warm light on left trunk edge facing fields/sun
                } else if (nu > 0.72f) {
                    col = pal.barkDark;
                } else {
                    col = pal.barkMid;
                }
                setPixel(px, x, y, col);
            }
        }
        drawThickBranch(px, 204, 48, Math.round(170 + sx), 18, 3, pal);
        drawThickBranch(px, 211, 46, Math.round(256 + sx), 18, 3, pal);

        // Prominent terracotta clay pot nestled right beside right trunk base (x=204..212, y=155)!
        drawEarthenPot(px, 207, 155, 4, pal.woodDark, pal.potClay);

        // Lush overhead foliage canopies painted across all clusters with wind sway.
        for (int i = 0; i < CANOPY_CLUSTERS.length; i += 5) {
            int cx = CANOPY_CLUSTERS[i];
            int cy = CANOPY_CLUSTERS[i + 1];
            int r = CANOPY_CLUSTERS[i + 2];
            int tier = CANOPY_CLUSTERS[i + 3];
            float swW = CANOPY_CLUSTERS[i + 4] * 0.1f;

            int dxSway = Math.round(m.canopySwayX * swW);
            int dySway = Math.round(m.branchSwayY * swW);
            int col = (tier == 0) ? pal.leafDark : (tier == 1 ? pal.leafMid : pal.leafLit);
            drawCanopyCluster(px, cx + dxSway, cy + dySway, r, col);
        }

        // Subtle warm glow caught on inner sides of trunks during dusk night diyas.
        if (light.diyaGlow > 0.1f) {
            drawRadialGlow(px, 84, 128, 12, 0xFFFF8824, (int) (light.diyaGlow * 42f));
        }
    }

    private void drawThickBranch(int[] px, int x0, int y0, int x1, int y1, int halfThick, SanctuaryPalette pal) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) return;
        for (int s = 0; s <= steps; s++) {
            float u = s / (float) steps;
            int cx = Math.round(x0 + (x1 - x0) * u);
            int cy = Math.round(y0 + (y1 - y0) * u);
            int r = Math.max(1, Math.round(halfThick * (1f - u * 0.55f)));
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (dx * dx + dy * dy <= r * r) {
                        setPixel(px, cx + dx, cy + dy, (dy < 0) ? pal.barkMid : pal.barkDark);
                    }
                }
            }
        }
    }

    private void drawCanopyCluster(int[] px, int cx, int cy, int r, int col) {
        int r2 = r * r;
        int yStart = Math.max(0, cy - r);
        int yEnd = Math.min(H - 1, cy + r);
        int xStart = Math.max(0, cx - r);
        int xEnd = Math.min(W - 1, cx + r);
        for (int y = yStart; y <= yEnd; y++) {
            int dy = y - cy;
            int row = y * W;
            for (int x = xStart; x <= xEnd; x++) {
                int dx = x - cx;
                int edgeJitter = hash2(x, y) & 3;
                if (dx * dx + dy * dy <= r2 - edgeJitter * (r / 2)) {
                    px[row + x] = col;
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 7. Foreground bushes, swaying grasses, wildflowers
    // -------------------------------------------------------------------------

    private void drawForegroundBushesAndFlowers(int[] px, SanctuaryModel m, SanctuaryPalette pal) {
        // Dense bottom-left, center-right, and bottom-right bush mounds.
        drawBushMound(px, 14, 165, 24, pal);
        drawBushMound(px, 44, 171, 20, pal);
        drawBushMound(px, 80, 175, 16, pal);
        drawBushMound(px, 176, 172, 18, pal);
        drawBushMound(px, 214, 168, 22, pal);
        drawBushMound(px, 254, 171, 24, pal);
        drawBushMound(px, 294, 163, 28, pal);
        drawBushMound(px, 315, 152, 16, pal);

        // Bush clumps near side huts / footpath edges.
        drawBushMound(px, 24, 134, 11, pal);
        drawBushMound(px, 217, 112, 9, pal);

        // Swaying tall grass blades & broad foreground leaves along bottom band (y=154..179).
        int step = 5;
        for (int x = 3; x < W - 3; x += step) {
            if (x > 122 && x < 166) continue; // Keep center dirt footpath open.
            int seed = (x * 73 + 19) & 15;
            int baseH = 11 + (seed % 9);
            int baseY = H - 1;
            int tipShift = Math.round((float) Math.sin(m.grassPhase + x * 0.14f) * (1.2f + m.gustStrength * 1.6f));
            int col = ((seed & 1) == 0) ? pal.bushLit : pal.bushDark;
            drawLine(px, x, baseY, x + tipShift, baseY - baseH, col);
            if ((seed & 3) == 0) {
                // Broad tropical leaf frond
                drawLine(px, x, baseY - 2, x + tipShift + 3, baseY - baseH + 2, pal.bushLit);
            }
            // Tiny cream/pink/marigold wildflower buds perched on select foreground stalks.
            if (seed == 2 || seed == 9 || seed == 13) {
                int flCol = (seed == 2) ? 0xFFF7E5CE : (seed == 9 ? 0xFFF49BB4 : 0xFFF5B832);
                setPixel(px, x + tipShift, baseY - baseH - 1, flCol);
            }
        }
    }

    private void drawBushMound(int[] px, int cx, int cy, int r, SanctuaryPalette pal) {
        int r2 = r * r;
        int yStart = Math.max(0, cy - r);
        int yEnd = Math.min(H - 1, cy + r);
        int xStart = Math.max(0, cx - r);
        int xEnd = Math.min(W - 1, cx + r);
        int midLeaf = SanctuaryPalette.lerpColor(pal.bushDark, pal.bushLit, 0.50f);
        for (int y = yStart; y <= yEnd; y++) {
            int dy = y - cy;
            int row = y * W;
            for (int x = xStart; x <= xEnd; x++) {
                int dx = x - cx;
                int h = hash2(x, y);
                int notch = h & 7;
                if (dx * dx + dy * dy <= r2 - notch * (r / 4)) {
                    float shade = dy + dx * 0.25f + ((h >>> 4) & 7) * 1.1f;
                    int col = (shade < -r * 0.10f) ? pal.bushLit : (shade < r * 0.28f ? midLeaf : pal.bushDark);
                    px[row + x] = col;
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 8. Atmospheric effects: fog bands, leaves & flower petals, rain, fireflies
    // -------------------------------------------------------------------------

    private void drawAtmosphereEffects(int[] px, SanctuaryModel m, SanctuaryTime.LightingState light,
                                       WeatherKind weather, SanctuaryPalette pal) {
        // Soft morning / fog mist layers gliding over meadows, pond, and hut base.
        if (weather == WeatherKind.FOG) {
            drawMistBand(px, 102, 12, Math.round(m.fogOffset0), pal.mistColor, 118);
            drawMistBand(px, 122, 14, Math.round(m.fogOffset1), pal.mistColor, 95);
            drawMistBand(px, 140, 12, Math.round(m.fogOffset2), pal.mistColor, 72);
        } else if (light.sunbeams > 0.25f) {
            // Very subtle early-morning meadow mist ribbon.
            drawMistBand(px, 112, 7, Math.round(m.fogOffset0), pal.mistColor, (int) (light.sunbeams * 26f));
        }

        // Falling & resting leaves and flower petals.
        for (int i = 0; i < SanctuaryModel.MAX_LEAVES; i++) {
            int state = m.leafState[i];
            if (state == SanctuaryModel.LEAF_DEAD) continue;
            int lx = Math.round(m.leafX[i]);
            int ly = Math.round(m.leafY[i]);
            if (lx < 0 || lx >= W || ly < 0 || ly >= H) continue;

            int alpha = 255;
            if (state == SanctuaryModel.LEAF_RESTING) {
                float rem = 1f - (m.leafAge[i] / Math.max(0.1f, m.leafMaxAge[i]));
                alpha = (int) (clamp01(rem * 1.4f) * 240f);
                if (alpha <= 8) continue;
            }

            int col;
            switch (m.leafKind[i]) {
                case SanctuaryModel.KIND_GREEN_LEAF:
                    col = SanctuaryPalette.lerpColor(pal.leafLit, 0xFF66BA4A, 0.45f);
                    break;
                case SanctuaryModel.KIND_GOLD_LEAF:
                    col = 0xFFE2B43B;
                    break;
                case SanctuaryModel.KIND_WHITE_PETAL:
                    col = 0xFFFBF7EC;
                    break;
                case SanctuaryModel.KIND_PINK_PETAL:
                    col = 0xFFF49FB6;
                    break;
                default:
                    col = 0xFFF89C1C;
                    break;
            }
            blendPixel(px, lx, ly, col, alpha);
            if (m.leafKind[i] <= SanctuaryModel.KIND_GOLD_LEAF) {
                // 2-pixel slanted leaf silhouette
                int slant = (Math.sin(m.leafPhase[i]) >= 0f) ? 1 : -1;
                blendPixel(px, lx + slant, ly + 1, col, alpha);
            }
        }

        // Wind-angled rain streaks.
        float rainStr = weather.rainStrength();
        if (rainStr > 0f) {
            int activeRain = Math.round(rainStr * SanctuaryModel.MAX_RAIN);
            float combinedWind = m.windSpeedKmh + m.gustStrength * 26f;
            float angleRatio = (8f + combinedWind * 1.45f) / 190f;
            int streakAlpha = (weather == WeatherKind.DRIZZLE) ? 115 : 155;
            int rainCol = 0xFFCFE0F4;
            for (int i = 0; i < activeRain; i++) {
                int rx = Math.round(m.rainX[i]);
                int ry = Math.round(m.rainY[i]);
                int len = Math.round(m.rainLen[i]);
                int ex = Math.round(rx + len * angleRatio);
                int ey = ry + len;
                drawAlphaLine(px, rx, ry, ex, ey, rainCol, streakAlpha);
            }
        }

        // Dusk / Night gentle glowing fireflies in bushes & pond edge.
        if (light.fireflies > 0.04f) {
            for (int i = 0; i < SanctuaryModel.MAX_FIREFLIES; i++) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(m.fireflyPhase[i]);
                float intensity = light.fireflies * pulse;
                if (intensity <= 0.12f) continue;
                int fx = Math.round(m.fireflyX[i]);
                int fy = Math.round(m.fireflyY[i]);
                drawRadialGlow(px, fx, fy, 4, 0xFFCCF058, (int) (intensity * 105f));
                blendPixel(px, fx, fy, 0xFFF2FF96, (int) (intensity * 255f));
            }
        }
    }

    private void drawMistBand(int[] px, int topY, int bandH, int driftX, int mistCol, int maxAlpha) {
        if (maxAlpha <= 2) return;
        for (int dy = 0; dy < bandH; dy++) {
            int y = topY + dy;
            if (y < 0 || y >= H) continue;
            float edge = (float) Math.sin((dy / (float) Math.max(1, bandH - 1)) * Math.PI);
            int row = y * W;
            for (int x = 0; x < W; x++) {
                int wv = (int) (Math.sin((x + driftX) * 0.085f + dy * 0.4f) * 35f);
                int a = (int) (maxAlpha * edge) + wv;
                if (a > 6) {
                    px[row + x] = blendRgb(px[row + x], mistCol, Math.min(200, a));
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 9. Crisp toggleable top-left Pixel HUD + temporary Preview pill
    // -------------------------------------------------------------------------

    private void drawCornerHud(int[] px, int hour24, int minute, int tempC, WeatherKind weather,
                               boolean nightIcon, boolean isLive, boolean previewActive) {
        // Build compact label e.g. "06:15 19C" into fixed char[] (zero allocations).
        int len = 0;
        scratchText[len++] = (char) ('0' + (hour24 / 10));
        scratchText[len++] = (char) ('0' + (hour24 % 10));
        scratchText[len++] = ':';
        scratchText[len++] = (char) ('0' + (minute / 10));
        scratchText[len++] = (char) ('0' + (minute % 10));
        scratchText[len++] = ' ';
        int absT = Math.abs(tempC);
        if (tempC < 0) scratchText[len++] = '-';
        if (absT >= 10) scratchText[len++] = (char) ('0' + (absT / 10));
        scratchText[len++] = (char) ('0' + (absT % 10));
        scratchText[len++] = '\u00B0';
        scratchText[len++] = 'C';

        int textPxW = len * 5 - 1;
        int pillX = 7;
        int pillY = 6;
        int pillW = 16 + textPxW + 7;
        int pillH = 13;

        drawTranslucentPill(px, pillX, pillY, pillW, pillH, 165, 0xFF3A4458);
        drawWeatherIcon(px, pillX + 4, pillY + 2, weather, nightIcon);
        drawPixelString(px, scratchText, len, pillX + 16, pillY + 4, 0xFFF4F1E8);

        // Tiny green/amber status dot bottom-right of icon when not in Preview Mode
        if (!previewActive) {
            int dotCol = isLive ? 0xFF5EE888 : 0xFFE8B44C;
            setPixel(px, pillX + pillW - 3, pillY + 2, dotCol);
        }
    }

    private void drawPreviewBadge(int[] px, String label, int remSec) {
        int len = 0;
        for (int i = 0; i < label.length() && len < 26; i++) {
            char c = label.charAt(i);
            if (c >= 'a' && c <= 'z') c = (char) (c - 32);
            if (c == '\u00B7') c = '-';
            scratchText[len++] = c;
        }
        scratchText[len++] = ' ';
        if (remSec >= 10) scratchText[len++] = (char) ('0' + (remSec / 10));
        scratchText[len++] = (char) ('0' + (remSec % 10));
        scratchText[len++] = 'S';

        int textW = len * 5 - 1;
        int pillW = textW + 10;
        int pillX = W - pillW - 7;
        int pillY = 6;
        drawTranslucentPill(px, pillX, pillY, pillW, 13, 175, 0xFFD99038);
        drawPixelString(px, scratchText, len, pillX + 5, pillY + 4, 0xFFFFF8EC);
    }

    private void drawTranslucentPill(int[] px, int x0, int y0, int w, int h, int bgAlpha, int borderCol) {
        int x1 = x0 + w - 1;
        int y1 = y0 + h - 1;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                boolean corner = (x == x0 || x == x1) && (y == y0 || y == y1);
                if (corner) continue;
                boolean border = (x == x0 || x == x1 || y == y0 || y == y1);
                if (border) {
                    blendPixel(px, x, y, borderCol, 155);
                } else {
                    blendPixel(px, x, y, 0xFF0A0D14, bgAlpha);
                }
            }
        }
    }

    private void drawWeatherIcon(int[] px, int ox, int oy, WeatherKind weather, boolean night) {
        if (weather == WeatherKind.CLEAR || weather == WeatherKind.PARTLY_CLOUDY) {
            int cx = ox + 4;
            int cy = oy + 4;
            if (night) {
                // Crescent pixel moon
                fillCircle(px, cx, cy, 3, 0xFFEAF0FF);
                fillCircle(px, cx + 2, cy - 1, 2, 0xFF0A0D14);
            } else {
                // Warm golden pixel sun
                fillCircle(px, cx, cy, 2, 0xFFFFCA45);
                setPixel(px, cx, cy - 4, 0xFFFFCA45);
                setPixel(px, cx, cy + 4, 0xFFFFCA45);
                setPixel(px, cx - 4, cy, 0xFFFFCA45);
                setPixel(px, cx + 4, cy, 0xFFFFCA45);
            }
            if (weather == WeatherKind.PARTLY_CLOUDY) {
                fillRect(px, ox + 2, oy + 5, ox + 8, oy + 7, 0xFFE8EEF8);
                fillRect(px, ox + 3, oy + 4, ox + 7, oy + 5, 0xFFE8EEF8);
            }
        } else if (weather == WeatherKind.FOG) {
            fillRect(px, ox + 1, oy + 2, ox + 8, oy + 3, 0xFFC8D4E0);
            fillRect(px, ox + 0, oy + 4, ox + 7, oy + 5, 0xFFE2EAEF);
            fillRect(px, ox + 2, oy + 6, ox + 8, oy + 7, 0xFFC8D4E0);
        } else {
            // Cloud silhouette for Cloudy / Drizzle / Rain / Thunderstorm
            fillRect(px, ox + 1, oy + 2, ox + 8, oy + 5, 0xFFD8E2EE);
            fillRect(px, ox + 2, oy + 1, ox + 6, oy + 2, 0xFFEAF0F8);
            if (weather == WeatherKind.DRIZZLE || weather == WeatherKind.RAIN) {
                setPixel(px, ox + 2, oy + 6, 0xFF7EC2FF);
                setPixel(px, ox + 2, oy + 7, 0xFF7EC2FF);
                setPixel(px, ox + 5, oy + 6, 0xFF7EC2FF);
                setPixel(px, ox + 4, oy + 8, 0xFF7EC2FF);
                if (weather == WeatherKind.RAIN) {
                    setPixel(px, ox + 7, oy + 6, 0xFF7EC2FF);
                    setPixel(px, ox + 7, oy + 8, 0xFF7EC2FF);
                }
            } else if (weather == WeatherKind.THUNDERSTORM) {
                setPixel(px, ox + 5, oy + 5, 0xFFFFD84A);
                setPixel(px, ox + 4, oy + 6, 0xFFFFD84A);
                setPixel(px, ox + 5, oy + 7, 0xFFFFD84A);
                setPixel(px, ox + 4, oy + 8, 0xFFFFD84A);
            }
        }
    }

    private void drawPixelString(int[] px, char[] text, int len, int x, int y, int col) {
        int curX = x;
        for (int i = 0; i < len; i++) {
            char c = text[i];
            if (c == ' ') {
                curX += 4;
                continue;
            }
            if (c == ':') {
                setPixel(px, curX + 1, y + 1, col);
                setPixel(px, curX + 1, y + 4, col);
                curX += 4;
                continue;
            }
            if (c == '-') {
                fillRect(px, curX, y + 2, curX + 3, y + 3, col);
                curX += 5;
                continue;
            }
            if (c == '\u00B0') {
                setPixel(px, curX + 1, y, col);
                setPixel(px, curX, y + 1, col);
                setPixel(px, curX + 2, y + 1, col);
                setPixel(px, curX + 1, y + 2, col);
                curX += 4;
                continue;
            }

            int glyph = 0;
            if (c >= '0' && c <= '9') {
                glyph = FONT_DIGITS[c - '0'];
            } else if (c >= 'A' && c <= 'Z') {
                glyph = FONT_AZ[c - 'A'];
            }
            if (glyph != 0) {
                for (int row = 0; row < 6; row++) {
                    int bits = (glyph >>> ((5 - row) * 4)) & 0xF;
                    for (int colBit = 0; colBit < 4; colBit++) {
                        if ((bits & (8 >>> colBit)) != 0) {
                            setPixel(px, curX + colBit, y + row, col);
                        }
                    }
                }
            }
            curX += 5;
        }
    }

    // -------------------------------------------------------------------------
    // Pixel & Color Math Helpers (Allocation-Free)
    // -------------------------------------------------------------------------

    private static int hash2(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static float clamp01(float v) {
        return v <= 0f ? 0f : (v >= 1f ? 1f : v);
    }

    private static void setPixel(int[] px, int x, int y, int col) {
        if (x >= 0 && x < W && y >= 0 && y < H) {
            px[y * W + x] = col;
        }
    }

    private static void blendPixel(int[] px, int x, int y, int srcCol, int alpha255) {
        if (x >= 0 && x < W && y >= 0 && y < H && alpha255 > 0) {
            int idx = y * W + x;
            px[idx] = blendRgb(px[idx], srcCol, alpha255);
        }
    }

    private static int blendRgb(int dst, int src, int alpha255) {
        if (alpha255 >= 255) return src;
        int inv = 255 - alpha255;
        int r = (((dst >>> 16) & 0xFF) * inv + ((src >>> 16) & 0xFF) * alpha255) / 255;
        int g = (((dst >>> 8) & 0xFF) * inv + ((src >>> 8) & 0xFF) * alpha255) / 255;
        int b = ((dst & 0xFF) * inv + (src & 0xFF) * alpha255) / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int addWarmRgb(int dst, int ar, int ag, int ab, int str255) {
        int r = Math.min(255, ((dst >>> 16) & 0xFF) + (ar * str255) / 255);
        int g = Math.min(255, ((dst >>> 8) & 0xFF) + (ag * str255) / 255);
        int b = Math.min(255, (dst & 0xFF) + (ab * str255) / 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void drawRadialGlow(int[] px, int cx, int cy, int r, int rgb, int maxAlpha) {
        if (maxAlpha <= 2) return;
        int gr = (rgb >>> 16) & 0xFF;
        int gg = (rgb >>> 8) & 0xFF;
        int gb = rgb & 0xFF;
        int r2 = r * r;
        int y0 = Math.max(0, cy - r);
        int y1 = Math.min(H - 1, cy + r);
        int x0 = Math.max(0, cx - r);
        int x1 = Math.min(W - 1, cx + r);
        for (int y = y0; y <= y1; y++) {
            int dy = y - cy;
            int dy2 = dy * dy;
            int row = y * W;
            for (int x = x0; x <= x1; x++) {
                int dx = x - cx;
                int d2 = dx * dx + dy2;
                if (d2 < r2) {
                    float falloff = 1f - (d2 / (float) r2);
                    int str = (int) (maxAlpha * falloff * falloff);
                    if (str > 1) {
                        px[row + x] = addWarmRgb(px[row + x], gr, gg, gb, str);
                    }
                }
            }
        }
    }

    private static void fillRect(int[] px, int x0, int y0, int x1, int y1, int col) {
        int xs = Math.max(0, x0);
        int xe = Math.min(W - 1, x1 - 1);
        int ys = Math.max(0, y0);
        int ye = Math.min(H - 1, y1 - 1);
        for (int y = ys; y <= ye; y++) {
            Arrays.fill(px, y * W + xs, y * W + xe + 1, col);
        }
    }

    private static void fillCircle(int[] px, int cx, int cy, int r, int col) {
        int r2 = r * r;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dy * dy <= r2) {
                    setPixel(px, cx + dx, cy + dy, col);
                }
            }
        }
    }

    private static void drawLine(int[] px, int x0, int y0, int x1, int y1, int col) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            setPixel(px, x0, y0, col);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    private static void drawAlphaLine(int[] px, int x0, int y0, int x1, int y1, int col, int alpha) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            blendPixel(px, x0, y0, col, alpha);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }
}

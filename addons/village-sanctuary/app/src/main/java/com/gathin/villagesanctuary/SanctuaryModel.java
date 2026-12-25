package com.gathin.villagesanctuary;

/**
 * Pure-Java particle, wind, ripple, lightning, and preview simulation for Village Sanctuary.
 * All arrays and state are pre-allocated once; step() allocates zero objects.
 */
final class SanctuaryModel {

    static final int MAX_CLOUDS = 8;
    static final int MAX_BIRDS = 6;
    static final int MAX_LEAVES = 64;
    static final int MAX_RIPPLES = 18;
    static final int MAX_RAIN = 96;
    static final int MAX_FIREFLIES = 24;

    static final int LEAF_DEAD = 0;
    static final int LEAF_FALLING = 1;
    static final int LEAF_RESTING = 2;

    static final int KIND_GREEN_LEAF = 0;
    static final int KIND_GOLD_LEAF = 1;
    static final int KIND_WHITE_PETAL = 2;
    static final int KIND_PINK_PETAL = 3;
    static final int KIND_MARIGOLD_PETAL = 4;

    static final int PREVIEW_COUNT = 8;

    private static final String[] PREVIEW_LABELS = {
            "Sunrise · Clear",
            "Afternoon · Clear",
            "Golden Hour · Clear",
            "Dusk · Clear",
            "Night · Fireflies",
            "Rain · Monsoon",
            "Thunderstorm",
            "Morning · Fog"
    };

    private static final WeatherKind[] PREVIEW_WEATHER = {
            WeatherKind.CLEAR,
            WeatherKind.CLEAR,
            WeatherKind.PARTLY_CLOUDY,
            WeatherKind.CLEAR,
            WeatherKind.CLEAR,
            WeatherKind.RAIN,
            WeatherKind.THUNDERSTORM,
            WeatherKind.FOG
    };

    private static final float[] PREVIEW_WIND = {
            6f, 9f, 11f, 8f, 5f, 20f, 34f, 4f
    };

    private static final float[] PREVIEW_TEMP = {
            19f, 31f, 27f, 24f, 18f, 23f, 21f, 14f
    };

    float previewMinuteForSun(int sunriseMin, int sunsetMin) {
        int sr = Math.max(240, Math.min(500, sunriseMin));
        int ss = Math.max(900, Math.min(1260, sunsetMin));
        if (ss - sr < 240) {
            sr = 375;
            ss = 1085;
        }
        switch (previewIndex) {
            case 0: return sr + 4f;                     // Sunrise: warm pastel sky glow
            case 1: return (sr + ss) * 0.5f + 65f;      // Afternoon: bright midday light
            case 2: return ss - 30f;                    // Golden Hour: amber golden glow & sunbeams
            case 3: return ss + 18f;                    // Dusk: blue hour & glowing diyas
            case 4: return SanctuaryTime.wrap(ss + 140f); // Night: starry sky & fireflies
            case 5: return ss - 105f;                   // Rain: overcast monsoon afternoon
            case 6: return ss + 38f;                    // Thunderstorm: stormy dusk + lightning
            case 7: return sr + 28f;                    // Morning Fog: misty dawn light
            default: return sr + 60f;
        }
    }

    // Simple deterministic LCG PRNG to avoid java.util.Random overhead/allocations.
    private int rng = 0x5A17C93B;

    // Preview / HUD state.
    int previewIndex = -1;
    long lastPreviewInputMs;
    boolean hudVisible = true;

    // Continuous time / phases.
    float totalTimeSec;
    float canopyPhase;
    float flagPhase;
    float grassPhase;
    float windSpeedKmh = 8f;
    float gustStrength;
    float canopySwayX;
    float branchSwayY;
    float pondRippleTimer;
    float leafSpawnTimer;

    // Flicker channels for the 6 warm oil lamps / interior doorway glow.
    final float[] diyaFlicker = new float[6];

    // Drifting clouds.
    final float[] cloudX = new float[MAX_CLOUDS];
    final float[] cloudY = new float[MAX_CLOUDS];
    final int[] cloudVariant = new int[MAX_CLOUDS];
    final float[] cloudSpeed = new float[MAX_CLOUDS];

    // Distant birds.
    final float[] birdX = new float[MAX_BIRDS];
    final float[] birdY = new float[MAX_BIRDS];
    final float[] birdVx = new float[MAX_BIRDS];
    final float[] birdPhase = new float[MAX_BIRDS];

    // Falling / resting leaves & flower petals.
    final int[] leafState = new int[MAX_LEAVES];
    final int[] leafKind = new int[MAX_LEAVES];
    final float[] leafX = new float[MAX_LEAVES];
    final float[] leafY = new float[MAX_LEAVES];
    final float[] leafVx = new float[MAX_LEAVES];
    final float[] leafVy = new float[MAX_LEAVES];
    final float[] leafPhase = new float[MAX_LEAVES];
    final float[] leafTargetY = new float[MAX_LEAVES];
    final float[] leafAge = new float[MAX_LEAVES];
    final float[] leafMaxAge = new float[MAX_LEAVES];

    // Pond ripples.
    final boolean[] rippleActive = new boolean[MAX_RIPPLES];
    final float[] rippleX = new float[MAX_RIPPLES];
    final float[] rippleY = new float[MAX_RIPPLES];
    final float[] rippleAge = new float[MAX_RIPPLES];
    final float[] rippleMaxAge = new float[MAX_RIPPLES];
    final float[] rippleMaxR = new float[MAX_RIPPLES];

    // Raindrops.
    final float[] rainX = new float[MAX_RAIN];
    final float[] rainY = new float[MAX_RAIN];
    final float[] rainEndY = new float[MAX_RAIN];
    final float[] rainLen = new float[MAX_RAIN];
    final float[] rainSpeed = new float[MAX_RAIN];

    // Thunderstorm lightning.
    float lightningTimer = 2.0f;
    float lightningAge = -1f;
    float lightningFlash;
    int lightningAnchorX = 246;
    int lightningSeed = 17;

    // Mist / fog horizontal drift.
    float fogOffset0;
    float fogOffset1;
    float fogOffset2;

    // Dusk / Night fireflies.
    final float[] fireflyBaseX = new float[MAX_FIREFLIES];
    final float[] fireflyBaseY = new float[MAX_FIREFLIES];
    final float[] fireflyX = new float[MAX_FIREFLIES];
    final float[] fireflyY = new float[MAX_FIREFLIES];
    final float[] fireflyPhase = new float[MAX_FIREFLIES];
    final float[] fireflyFreq = new float[MAX_FIREFLIES];

    SanctuaryModel() {
        initClouds();
        initBirds();
        initRain();
        initFireflies();
        seedInitialLeaves();
    }

    private float nextFloat() {
        rng = rng * 1664525 + 1013904223;
        return ((rng >>> 8) & 0xFFFFFF) / (float) 0x1000000;
    }

    private int nextInt(int bound) {
        return Math.min(bound - 1, (int) (nextFloat() * bound));
    }

    private float nextRange(float min, float max) {
        return min + (max - min) * nextFloat();
    }

    private void initClouds() {
        for (int i = 0; i < MAX_CLOUDS; i++) {
            cloudX[i] = i * 48f - 20f + nextRange(-6f, 6f);
            cloudY[i] = 18f + (i % 3) * 14f + nextRange(-3f, 4f);
            cloudVariant[i] = i % 3;
            cloudSpeed[i] = 0.75f + (i % 3) * 0.25f;
        }
    }

    private void initBirds() {
        for (int i = 0; i < MAX_BIRDS; i++) {
            birdX[i] = 205f + nextRange(0f, 105f);
            birdY[i] = 36f + nextRange(0f, 28f);
            birdVx[i] = -(4.5f + nextRange(0f, 3.5f));
            birdPhase[i] = nextRange(0f, 6.28f);
        }
    }

    private void initRain() {
        for (int i = 0; i < MAX_RAIN; i++) {
            resetRaindrop(i, true);
        }
    }

    private void resetRaindrop(int i, boolean randomY) {
        rainX[i] = nextRange(-20f, SanctuaryConfig.PIXEL_WIDTH + 20f);
        rainEndY[i] = nextRange(112f, SanctuaryConfig.PIXEL_HEIGHT - 2f);
        rainY[i] = randomY ? nextRange(-20f, rainEndY[i]) : nextRange(-24f, -4f);
        rainLen[i] = nextRange(5f, 10f);
        rainSpeed[i] = nextRange(155f, 235f);
    }

    private void initFireflies() {
        for (int i = 0; i < MAX_FIREFLIES; i++) {
            if (i < 12) {
                fireflyBaseX[i] = nextRange(8f, 148f);
                fireflyBaseY[i] = nextRange(118f, 170f);
            } else if (i < 19) {
                fireflyBaseX[i] = nextRange(168f, 236f);
                fireflyBaseY[i] = nextRange(120f, 172f);
            } else {
                fireflyBaseX[i] = nextRange(242f, 312f);
                fireflyBaseY[i] = nextRange(116f, 152f);
            }
            fireflyX[i] = fireflyBaseX[i];
            fireflyY[i] = fireflyBaseY[i];
            fireflyPhase[i] = nextRange(0f, 6.283f);
            fireflyFreq[i] = nextRange(1.4f, 2.7f);
        }
    }

    private void seedInitialLeaves() {
        for (int i = 0; i < 8; i++) {
            spawnLeaf(false);
            leafY[i] = nextRange(42f, 145f);
        }
    }

    void triggerWindGust() {
        gustStrength = 1.0f;
        int burst = 22;
        for (int i = 0; i < MAX_LEAVES && burst > 0; i++) {
            if (leafState[i] == LEAF_DEAD) {
                spawnLeafAtSlot(i, true);
                burst--;
            }
        }
        // Fallback: recycle oldest resting leaves if pool was full.
        for (int i = 0; i < MAX_LEAVES && burst > 0; i++) {
            if (leafState[i] == LEAF_RESTING) {
                spawnLeafAtSlot(i, true);
                burst--;
            }
        }
    }

    void toggleHud() {
        hudVisible = !hudVisible;
    }

    void cyclePreview(int delta, long nowMs) {
        if (previewIndex < 0) {
            previewIndex = (delta >= 0) ? 0 : (PREVIEW_COUNT - 1);
        } else {
            previewIndex = (previewIndex + delta + PREVIEW_COUNT) % PREVIEW_COUNT;
        }
        lastPreviewInputMs = nowMs;
        onPreviewChanged();
    }

    void setPreviewPreset(int index, long nowMs) {
        if (index < 0 || index >= PREVIEW_COUNT) {
            exitPreview();
            return;
        }
        previewIndex = index;
        lastPreviewInputMs = nowMs;
        onPreviewChanged();
    }

    void exitPreview() {
        previewIndex = -1;
        lightningAge = -1f;
        lightningFlash = 0f;
    }

    private void onPreviewChanged() {
        if (PREVIEW_WEATHER[previewIndex] == WeatherKind.THUNDERSTORM) {
            // Trigger first lightning immediately so previewing thunderstorm showcases the bolt & sky flash.
            lightningTimer = 0.45f;
            lightningAge = -1f;
            lightningFlash = 0f;
        } else {
            lightningAge = -1f;
            lightningFlash = 0f;
        }
    }

    boolean isPreviewActive() {
        return previewIndex >= 0;
    }

    int previewRemainingSec(long nowMs) {
        if (previewIndex < 0) return 0;
        long elapsed = Math.max(0L, nowMs - lastPreviewInputMs);
        long rem = Math.max(0L, SanctuaryConfig.PREVIEW_TIMEOUT_MS - elapsed);
        return (int) ((rem + 999L) / 1000L);
    }

    String currentPreviewLabel() {
        if (previewIndex < 0) return "";
        return PREVIEW_LABELS[previewIndex];
    }

    float effectiveMinuteOfDay(float realMinuteOfDay, int sunriseMin, int sunsetMin) {
        return (previewIndex >= 0) ? previewMinuteForSun(sunriseMin, sunsetMin) : realMinuteOfDay;
    }

    WeatherKind effectiveWeather(WeatherReport live) {
        return (previewIndex >= 0) ? PREVIEW_WEATHER[previewIndex] : live.kind;
    }

    float effectiveTempC(WeatherReport live) {
        return (previewIndex >= 0) ? PREVIEW_TEMP[previewIndex] : (float) live.tempC;
    }

    float effectiveBaseWindKmh(WeatherReport live) {
        return (previewIndex >= 0) ? PREVIEW_WIND[previewIndex] : live.windKmh;
    }

    void step(float dt, WeatherReport live, long nowMs) {
        if (dt <= 0f) return;
        if (dt > 0.1f) dt = 0.1f;

        if (previewIndex >= 0 && (nowMs - lastPreviewInputMs) >= SanctuaryConfig.PREVIEW_TIMEOUT_MS) {
            exitPreview();
        }

        totalTimeSec += dt;

        WeatherKind kind = effectiveWeather(live);
        float targetWind = Math.max(2f, effectiveBaseWindKmh(live));
        windSpeedKmh += (targetWind - windSpeedKmh) * Math.min(1f, dt * 2.5f);

        if (gustStrength > 0f) {
            gustStrength = Math.max(0f, gustStrength - dt * 0.35f);
        }

        float combinedWind = windSpeedKmh + gustStrength * 26f;
        float windNorm = Math.min(2.0f, combinedWind / 18f);

        canopyPhase += dt * (1.25f + windNorm * 2.4f);
        flagPhase += dt * (4.2f + windNorm * 10.5f);
        grassPhase += dt * (2.1f + windNorm * 3.8f);

        canopySwayX = (float) Math.sin(canopyPhase) * (0.7f + windNorm * 1.6f + gustStrength * 2.1f);
        branchSwayY = (float) Math.cos(canopyPhase * 1.3f) * (0.35f + windNorm * 0.65f);

        for (int i = 0; i < 6; i++) {
            float p = totalTimeSec * (7.2f + i * 1.37f) + i * 1.9f;
            diyaFlicker[i] = 0.86f
                    + 0.08f * (float) Math.sin(p)
                    + 0.06f * (float) Math.sin(p * 2.31f + 0.7f);
        }

        stepClouds(dt, windNorm);
        stepBirds(dt);
        stepLeaves(dt, combinedWind);
        stepRainAndRipples(dt, kind, combinedWind);
        stepLightning(dt, kind);
        stepFog(dt, windNorm);
        stepFireflies(dt);
    }

    private void stepClouds(float dt, float windNorm) {
        float baseSpeed = 1.4f + windNorm * 2.8f;
        for (int i = 0; i < MAX_CLOUDS; i++) {
            cloudX[i] += baseSpeed * cloudSpeed[i] * dt;
            if (cloudX[i] > SanctuaryConfig.PIXEL_WIDTH + 54f) {
                cloudX[i] = -64f;
                cloudY[i] = 15f + (i % 3) * 14f + nextRange(-2f, 3f);
            }
        }
    }

    private void stepBirds(float dt) {
        for (int i = 0; i < MAX_BIRDS; i++) {
            birdX[i] += birdVx[i] * dt;
            birdPhase[i] += dt * 7.5f;
            if (birdX[i] < 140f) {
                birdX[i] = SanctuaryConfig.PIXEL_WIDTH + nextRange(6f, 45f);
                birdY[i] = 32f + nextRange(0f, 32f);
            }
        }
    }

    private void stepLeaves(float dt, float combinedWind) {
        leafSpawnTimer -= dt;
        if (leafSpawnTimer <= 0f) {
            spawnLeaf(false);
            float baseRate = Math.max(0.28f, 1.35f - combinedWind * 0.025f);
            leafSpawnTimer = nextRange(baseRate * 0.6f, baseRate * 1.35f);
        }

        float windPush = 4f + combinedWind * 0.95f;
        for (int i = 0; i < MAX_LEAVES; i++) {
            int state = leafState[i];
            if (state == LEAF_DEAD) continue;

            leafAge[i] += dt;
            if (state == LEAF_FALLING) {
                leafPhase[i] += dt * 4.2f;
                float sway = (float) Math.sin(leafPhase[i]) * 11f;
                leafX[i] += (leafVx[i] + windPush * 0.45f + sway) * dt;
                leafY[i] += leafVy[i] * dt;

                if (leafX[i] > SanctuaryConfig.PIXEL_WIDTH + 8f) {
                    leafX[i] -= (SanctuaryConfig.PIXEL_WIDTH + 16f);
                } else if (leafX[i] < -8f) {
                    leafX[i] += (SanctuaryConfig.PIXEL_WIDTH + 16f);
                }

                if (leafY[i] >= leafTargetY[i]) {
                    leafY[i] = leafTargetY[i];
                    leafState[i] = LEAF_RESTING;
                    leafAge[i] = 0f;
                    boolean onPond = isPointInPond(leafX[i], leafY[i]);
                    leafMaxAge[i] = onPond ? nextRange(1.8f, 2.8f) : nextRange(2.5f, 4.2f);
                    if (onPond) {
                        addRipple(leafX[i], leafY[i], nextRange(5f, 8f), 1.15f);
                    }
                }
            } else {
                // Gently drift if resting on pond water.
                if (isPointInPond(leafX[i], leafY[i])) {
                    leafX[i] += Math.min(3f, combinedWind * 0.12f) * dt;
                }
                if (leafAge[i] >= leafMaxAge[i]) {
                    leafState[i] = LEAF_DEAD;
                }
            }
        }
    }

    private void spawnLeaf(boolean gust) {
        for (int i = 0; i < MAX_LEAVES; i++) {
            if (leafState[i] == LEAF_DEAD) {
                spawnLeafAtSlot(i, gust);
                return;
            }
        }
    }

    private void spawnLeafAtSlot(int i, boolean gust) {
        leafState[i] = LEAF_FALLING;
        // 55% green/gold leaves, 45% pink/white/marigold petals.
        float r = nextFloat();
        if (r < 0.36f) {
            leafKind[i] = KIND_GREEN_LEAF;
        } else if (r < 0.56f) {
            leafKind[i] = KIND_GOLD_LEAF;
        } else if (r < 0.72f) {
            leafKind[i] = KIND_WHITE_PETAL;
        } else if (r < 0.87f) {
            leafKind[i] = KIND_PINK_PETAL;
        } else {
            leafKind[i] = KIND_MARIGOLD_PETAL;
        }

        boolean leftCanopy = nextFloat() < 0.52f;
        leafX[i] = leftCanopy ? nextRange(14f, 138f) : nextRange(158f, 298f);
        leafY[i] = nextRange(2f, 46f);
        leafVx[i] = gust ? nextRange(8f, 24f) : nextRange(-3f, 6f);
        leafVy[i] = gust ? nextRange(18f, 34f) : nextRange(11f, 21f);
        leafPhase[i] = nextRange(0f, 6.283f);
        leafTargetY[i] = nextRange(126f, 174f);
        leafAge[i] = 0f;
        leafMaxAge[i] = 10f;
    }

    private boolean isPointInPond(float x, float y) {
        return x >= 238f && x <= 318f && y >= 127f && y <= 151f;
    }

    void addRipple(float x, float y, float maxRadius, float maxAgeSec) {
        int free = -1;
        float oldestAge = -1f;
        int oldestIdx = 0;
        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!rippleActive[i]) {
                free = i;
                break;
            }
            if (rippleAge[i] > oldestAge) {
                oldestAge = rippleAge[i];
                oldestIdx = i;
            }
        }
        int slot = (free >= 0) ? free : oldestIdx;
        rippleActive[slot] = true;
        rippleX[slot] = x;
        rippleY[slot] = y;
        rippleAge[slot] = 0f;
        rippleMaxAge[slot] = maxAgeSec;
        rippleMaxR[slot] = maxRadius;
    }

    private void stepRainAndRipples(float dt, WeatherKind kind, float combinedWind) {
        float rainStr = kind.rainStrength();
        int activeRain = Math.round(rainStr * MAX_RAIN);
        float vx = 8f + combinedWind * 1.45f;

        for (int i = 0; i < activeRain; i++) {
            rainX[i] += vx * dt;
            rainY[i] += rainSpeed[i] * dt;
            if (rainY[i] >= rainEndY[i]) {
                if (isPointInPond(rainX[i], rainEndY[i]) && nextFloat() < 0.45f) {
                    addRipple(rainX[i], rainEndY[i], nextRange(4.5f, 8.5f), 0.72f);
                }
                resetRaindrop(i, false);
            }
        }

        // Occasional calm pond ripple even on clear days.
        pondRippleTimer -= dt;
        if (pondRippleTimer <= 0f) {
            addRipple(nextRange(248f, 312f), nextRange(131f, 146f), nextRange(5f, 9f), 1.35f);
            pondRippleTimer = (rainStr > 0f) ? nextRange(0.18f, 0.45f) : nextRange(1.6f, 3.6f);
        }

        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!rippleActive[i]) continue;
            rippleAge[i] += dt;
            if (rippleAge[i] >= rippleMaxAge[i]) {
                rippleActive[i] = false;
            }
        }
    }

    private void stepLightning(float dt, WeatherKind kind) {
        if (kind != WeatherKind.THUNDERSTORM) {
            lightningAge = -1f;
            lightningFlash = 0f;
            return;
        }

        if (lightningAge >= 0f) {
            lightningAge += dt;
            if (lightningAge < 0.06f) {
                lightningFlash = lightningAge / 0.06f;
            } else if (lightningAge < 0.16f) {
                lightningFlash = 1.0f - (lightningAge - 0.06f) / 0.10f * 0.85f;
            } else if (lightningAge < 0.22f) {
                lightningFlash = 0.15f + (lightningAge - 0.16f) / 0.06f * 0.62f;
            } else if (lightningAge < 0.46f) {
                lightningFlash = 0.77f * (1f - (lightningAge - 0.22f) / 0.24f);
            } else {
                lightningFlash = 0f;
                lightningAge = -1f;
            }
        } else {
            lightningFlash = 0f;
            lightningTimer -= dt;
            if (lightningTimer <= 0f) {
                lightningAge = 0f;
                lightningAnchorX = 166 + nextInt(128);
                lightningSeed = 11 + nextInt(997);
                lightningTimer = nextRange(3.6f, 8.8f);
            }
        }
    }

    private void stepFog(float dt, float windNorm) {
        float fogSpeed = 1.6f + windNorm * 2.2f;
        fogOffset0 = (fogOffset0 + fogSpeed * 0.7f * dt) % 64f;
        fogOffset1 = (fogOffset1 + fogSpeed * 1.0f * dt) % 64f;
        fogOffset2 = (fogOffset2 + fogSpeed * 1.35f * dt) % 64f;
    }

    private void stepFireflies(float dt) {
        for (int i = 0; i < MAX_FIREFLIES; i++) {
            fireflyPhase[i] += dt * fireflyFreq[i];
            float p = fireflyPhase[i];
            fireflyX[i] = fireflyBaseX[i] + (float) Math.sin(p * 0.85f + i) * 7.5f;
            fireflyY[i] = fireflyBaseY[i] + (float) Math.cos(p * 1.13f + i * 0.5f) * 4.5f;
        }
    }
}

package com.gathin.villagesanctuary;

/**
 * Computes time-of-day scene palettes and lighting cues (diyas, fireflies, stars, moon, sunbeams)
 * anchored dynamically around the local or Open-Meteo sunrise and sunset minutes.
 */
final class SanctuaryTime {
    static final int NIGHT = 0;
    static final int DAWN = 1;
    static final int MORNING = 2;
    static final int AFTERNOON = 3;
    static final int GOLDEN = 4;
    static final int DUSK = 5;

    static final float MINUTES = 1440f;

    private static final SanctuaryPalette[] KEYFRAMES = buildKeyframes();

    private SanctuaryTime() { }

    static final class LightingState {
        final SanctuaryPalette palette = new SanctuaryPalette();
        float diyaGlow;
        float templeGlow;
        float fireflies;
        float stars;
        float moon;
        float sunbeams;
        float sunProgress; // 0..1 while daytime, <0 at night
    }

    static void evaluate(float minuteOfDay, int sunriseMin, int sunsetMin, WeatherKind weather,
            float lightningFlash, LightingState out) {
        float m = wrap(minuteOfDay);
        float sr = clamp(sunriseMin, 240, 500);
        float ss = clamp(sunsetMin, 900, 1260);
        if (ss - sr < 240f) {
            sr = 375f;
            ss = 1085f;
        }

        // Dynamic anchors wrapping round midnight
        float aNightEnd = sr - 55f;
        float aDawn = sr + 5f;
        float aMorning = sr + 75f;
        float aNoonStart = sr + 220f;
        float aGoldenStart = ss - 75f;
        float aGoldenPeak = ss - 28f;
        float aDusk = ss + 22f;
        float aNightStart = ss + 70f;

        if (m < aNightEnd || m >= aNightStart) {
            if (m >= aNightStart && m < MINUTES) {
                out.palette.copyFrom(KEYFRAMES[NIGHT]);
            } else {
                out.palette.copyFrom(KEYFRAMES[NIGHT]);
            }
        } else if (m < aDawn) {
            out.palette.lerpFrom(KEYFRAMES[NIGHT], KEYFRAMES[DAWN], smooth((m - aNightEnd) / (aDawn - aNightEnd)));
        } else if (m < aMorning) {
            out.palette.lerpFrom(KEYFRAMES[DAWN], KEYFRAMES[MORNING], smooth((m - aDawn) / (aMorning - aDawn)));
        } else if (m < aNoonStart) {
            out.palette.lerpFrom(KEYFRAMES[MORNING], KEYFRAMES[AFTERNOON], smooth((m - aMorning) / (aNoonStart - aMorning)));
        } else if (m < aGoldenStart) {
            out.palette.copyFrom(KEYFRAMES[AFTERNOON]);
        } else if (m < aGoldenPeak) {
            out.palette.lerpFrom(KEYFRAMES[AFTERNOON], KEYFRAMES[GOLDEN], smooth((m - aGoldenStart) / (aGoldenPeak - aGoldenStart)));
        } else if (m < aDusk) {
            out.palette.lerpFrom(KEYFRAMES[GOLDEN], KEYFRAMES[DUSK], smooth((m - aGoldenPeak) / (aDusk - aGoldenPeak)));
        } else {
            out.palette.lerpFrom(KEYFRAMES[DUSK], KEYFRAMES[NIGHT], smooth((m - aDusk) / (aNightStart - aDusk)));
        }

        // Diya glow fades on in golden hour, peaks at dusk/night, turns off in morning
        float eveningDiya = m >= aGoldenStart ? smooth((m - aGoldenStart) / (aDusk - aGoldenStart)) : 0f;
        float morningDiya = m <= aMorning ? 1f - smooth((m - aNightEnd) / (aMorning - aNightEnd)) : 0f;
        if (m < aNightEnd) morningDiya = 1f;
        out.diyaGlow = Math.max(eveningDiya, morningDiya);
        out.templeGlow = Math.max(0f, (out.diyaGlow - 0.15f) / 0.85f);

        // Fireflies in dusk and night when it is not pouring rain
        float duskFly = m >= ss - 10f ? smooth((m - (ss - 10f)) / 50f) : 0f;
        float dawnFly = m <= sr + 15f ? 1f - smooth((m - (sr - 40f)) / 55f) : 0f;
        if (m < sr - 40f) dawnFly = 1f;
        float nightFly = Math.max(duskFly, dawnFly);
        if (weather == WeatherKind.RAIN || weather == WeatherKind.THUNDERSTORM) nightFly *= 0.15f;
        out.fireflies = nightFly;

        // Stars & Moon
        float starEvening = m >= ss + 15f ? smooth((m - (ss + 15f)) / 50f) : 0f;
        float starMorning = m <= sr - 5f ? 1f - smooth((m - (sr - 55f)) / 50f) : 0f;
        if (m < sr - 55f) starMorning = 1f;
        float nightSky = Math.max(starEvening, starMorning);
        float clearSkyFactor = weather == WeatherKind.CLEAR ? 1f
                : weather == WeatherKind.PARTLY_CLOUDY ? 0.55f : 0.1f;
        out.stars = nightSky * clearSkyFactor;
        out.moon = nightSky * (weather == WeatherKind.RAIN || weather == WeatherKind.THUNDERSTORM ? 0.15f : 0.95f);

        // Day sun progress & sunbeams
        if (m >= sr - 20f && m <= ss + 15f) {
            out.sunProgress = Math.max(0f, Math.min(1f, (m - (sr - 20f)) / ((ss + 15f) - (sr - 20f))));
        } else {
            out.sunProgress = -1f;
        }
        float morningBeam = (m >= sr && m <= sr + 140f) ? smooth(1f - Math.abs(m - (sr + 65f)) / 75f) : 0f;
        float goldenBeam = (m >= ss - 95f && m <= ss + 5f) ? smooth(1f - Math.abs(m - (ss - 40f)) / 55f) : 0f;
        float beamWeather = weather == WeatherKind.CLEAR ? 1f : weather == WeatherKind.PARTLY_CLOUDY ? 0.55f : 0f;
        out.sunbeams = Math.max(morningBeam, goldenBeam) * beamWeather;

        // Weather mood darkening & cool slate tint
        if (weather == WeatherKind.CLOUDY) {
            applyWeatherTint(out.palette, 0.16f, 0xFF6B7D8C, 0.22f);
        } else if (weather == WeatherKind.DRIZZLE) {
            applyWeatherTint(out.palette, 0.26f, 0xFF536675, 0.36f);
        } else if (weather == WeatherKind.RAIN) {
            applyWeatherTint(out.palette, 0.38f, 0xFF3E5262, 0.52f);
        } else if (weather == WeatherKind.THUNDERSTORM) {
            applyWeatherTint(out.palette, 0.52f, 0xFF283444, 0.64f);
        } else if (weather == WeatherKind.FOG) {
            applyWeatherTint(out.palette, 0.12f, 0xFFB8C4C8, 0.26f);
        }

        // Lightning burst briefly lights sky, temple silhouette, clouds, and tree trunks
        if (lightningFlash > 0.01f) {
            float f = Math.min(1f, lightningFlash);
            out.palette.skyTop = SanctuaryPalette.lerpColor(out.palette.skyTop, 0xFFD0DCFA, f * 0.85f);
            out.palette.skyMid = SanctuaryPalette.lerpColor(out.palette.skyMid, 0xFFDDE8FF, f * 0.88f);
            out.palette.skyHorizon = SanctuaryPalette.lerpColor(out.palette.skyHorizon, 0xFFEEF4FF, f * 0.92f);
            out.palette.cloudLit = SanctuaryPalette.lerpColor(out.palette.cloudLit, 0xFFFFFFFF, f * 0.90f);
            out.palette.cloudShade = SanctuaryPalette.lerpColor(out.palette.cloudShade, 0xFF9FB2D6, f * 0.70f);
            out.palette.templeLit = SanctuaryPalette.lerpColor(out.palette.templeLit, 0xFFE6EEFF, f * 0.85f);
            out.palette.templeShade = SanctuaryPalette.lerpColor(out.palette.templeShade, 0xFF36425E, f * 0.55f);
            out.palette.barkLit = SanctuaryPalette.lerpColor(out.palette.barkLit, 0xFFA4B2CC, f * 0.65f);
            out.palette.pondSurface = SanctuaryPalette.lerpColor(out.palette.pondSurface, 0xFFC8D8F2, f * 0.75f);
        }
    }

    private static void applyWeatherTint(SanctuaryPalette p, float dark, int tint, float mix) {
        p.skyTop = SanctuaryPalette.tintOvercast(p.skyTop, dark * 0.8f, tint, mix * 1.15f);
        p.skyMid = SanctuaryPalette.tintOvercast(p.skyMid, dark * 0.75f, tint, mix * 1.1f);
        p.skyHorizon = SanctuaryPalette.tintOvercast(p.skyHorizon, dark * 0.65f, tint, mix);
        p.cloudLit = SanctuaryPalette.tintOvercast(p.cloudLit, dark * 0.9f, tint, mix * 1.1f);
        p.cloudShade = SanctuaryPalette.tintOvercast(p.cloudShade, dark * 1.05f, tint, mix * 1.1f);
        p.distantTrees = SanctuaryPalette.tintOvercast(p.distantTrees, dark * 0.7f, tint, mix * 0.9f);
        p.meadowLit = SanctuaryPalette.tintOvercast(p.meadowLit, dark * 0.7f, tint, mix * 0.65f);
        p.meadowMid = SanctuaryPalette.tintOvercast(p.meadowMid, dark * 0.7f, tint, mix * 0.65f);
        p.meadowShade = SanctuaryPalette.tintOvercast(p.meadowShade, dark * 0.75f, tint, mix * 0.6f);
        p.pondSurface = SanctuaryPalette.tintOvercast(p.pondSurface, dark * 0.7f, tint, mix * 0.8f);
        p.thatchLit = SanctuaryPalette.tintOvercast(p.thatchLit, dark * 0.6f, tint, mix * 0.5f);
        p.mudLit = SanctuaryPalette.tintOvercast(p.mudLit, dark * 0.6f, tint, mix * 0.45f);
        p.leafLit = SanctuaryPalette.tintOvercast(p.leafLit, dark * 0.65f, tint, mix * 0.5f);
        p.leafMid = SanctuaryPalette.tintOvercast(p.leafMid, dark * 0.65f, tint, mix * 0.5f);
        p.bushLit = SanctuaryPalette.tintOvercast(p.bushLit, dark * 0.65f, tint, mix * 0.5f);
    }

    private static SanctuaryPalette[] buildKeyframes() {
        SanctuaryPalette[] arr = new SanctuaryPalette[6];

        // NIGHT: deep indigo sky, cool slate trees, moonlit teal-blue pond (keeping dark luma readable on TV)
        SanctuaryPalette n = new SanctuaryPalette();
        n.skyTop = 0xFF0A1024; n.skyMid = 0xFF142140; n.skyHorizon = 0xFF24365C;
        n.cloudLit = 0xFF3E5278; n.cloudShade = 0xFF1E2B48;
        n.celestial = 0xFFF2F6FF; n.celestialHalo = 0xFF5674A8;
        n.distantTrees = 0xFF142330; n.midTreeLit = 0xFF1F382E; n.midTreeDark = 0xFF10201C;
        n.meadowLit = 0xFF223C2C; n.meadowMid = 0xFF183024; n.meadowShade = 0xFF11221A;
        n.dirtLit = 0xFF3A342C; n.dirtDark = 0xFF241E19;
        n.templeLit = 0xFF66738E; n.templeShade = 0xFF333C52; n.flagColor = 0xFFC2432A;
        n.pondDeep = 0xFF112438; n.pondSurface = 0xFF2A4468; n.pondHighlight = 0xFFB8CEEE;
        n.thatchLit = 0xFF4C3C2A; n.thatchMid = 0xFF382C1E; n.thatchShade = 0xFF241B12;
        n.mudLit = 0xFF42362B; n.mudShade = 0xFF2A221B; n.mudSkirt = 0xFF221A14;
        n.woodDark = 0xFF18110C;
        n.barkLit = 0xFF3C2E24; n.barkMid = 0xFF271D16; n.barkDark = 0xFF16100C;
        n.leafLit = 0xFF1E3E26; n.leafMid = 0xFF142C1B; n.leafDark = 0xFF0C1A10;
        n.bushLit = 0xFF1F4226; n.bushDark = 0xFF0E2113;
        n.potClay = 0xFF6A3826; n.mistColor = 0xFF687A98;
        arr[NIGHT] = n;

        // DAWN / SUNRISE: dusty lavender sky top, rose-apricot horizon, fresh misty morning greens
        SanctuaryPalette d = new SanctuaryPalette();
        d.skyTop = 0xFF4A5C88; d.skyMid = 0xFFB28A9E; d.skyHorizon = 0xFFF2BC8E;
        d.cloudLit = 0xFFFFDFC0; d.cloudShade = 0xFFA28A9E;
        d.celestial = 0xFFFFDF9E; d.celestialHalo = 0xFFF4A874;
        d.distantTrees = 0xFF4E6B6A; d.midTreeLit = 0xFF5A8A48; d.midTreeDark = 0xFF2C5032;
        d.meadowLit = 0xFF7CA056; d.meadowMid = 0xFF567E42; d.meadowShade = 0xFF365A2E;
        d.dirtLit = 0xFFA07E58; d.dirtDark = 0xFF664A32;
        d.templeLit = 0xFFEAC29C; d.templeShade = 0xFF967668; d.flagColor = 0xFFEA4E22;
        d.pondDeep = 0xFF425E66; d.pondSurface = 0xFFD0AE94;
        d.pondHighlight = 0xFFFFE6C6;
        d.thatchLit = 0xFFC08E56; d.thatchMid = 0xFF906436; d.thatchShade = 0xFF563A1F;
        d.mudLit = 0xFFB0845C; d.mudShade = 0xFF74543B; d.mudSkirt = 0xFF64402D;
        d.woodDark = 0xFF342014;
        d.barkLit = 0xFF74543C; d.barkMid = 0xFF4A3323; d.barkDark = 0xFF2A1C12;
        d.leafLit = 0xFF5C8B3C; d.leafMid = 0xFF396326; d.leafDark = 0xFF1F3C16;
        d.bushLit = 0xFF54863A; d.bushDark = 0xFF21441C;
        d.potClay = 0xFFA85432; d.mistColor = 0xFFE0D4DC;
        arr[DAWN] = d;

        // MORNING: bright crisp sky, vibrant leafy greens, sunlit temple & pond
        SanctuaryPalette m = new SanctuaryPalette();
        m.skyTop = 0xFF4E8EC4; m.skyMid = 0xFF8EC2DE; m.skyHorizon = 0xFFE6EBD4;
        m.cloudLit = 0xFFFFFFFF; m.cloudShade = 0xFFC2D6E2;
        m.celestial = 0xFFFFF4C2; m.celestialHalo = 0xFFFFE694;
        m.distantTrees = 0xFF628D78; m.midTreeLit = 0xFF6AA344; m.midTreeDark = 0xFF38642E;
        m.meadowLit = 0xFF92BC52; m.meadowMid = 0xFF68983C; m.meadowShade = 0xFF446E2A;
        m.dirtLit = 0xFFC6A06E; m.dirtDark = 0xFF86643E;
        m.templeLit = 0xFFECDAC0; m.templeShade = 0xFFA69884; m.flagColor = 0xFFEF4B20;
        m.pondDeep = 0xFF3D6F72; m.pondSurface = 0xFFAAD2D4; m.pondHighlight = 0xFFFFFFFF;
        m.thatchLit = 0xFFD4A662; m.thatchMid = 0xFFA47A40; m.thatchShade = 0xFF6A4A24;
        m.mudLit = 0xFFC49E72; m.mudShade = 0xFF8A6B4A; m.mudSkirt = 0xFF7A5236;
        m.woodDark = 0xFF3E2616;
        m.barkLit = 0xFF846044; m.barkMid = 0xFF563B28; m.barkDark = 0xFF322116;
        m.leafLit = 0xFF72A840; m.leafMid = 0xFF447628; m.leafDark = 0xFF244A18;
        m.bushLit = 0xFF68A03C; m.bushDark = 0xFF28541E;
        m.potClay = 0xFFBE6238; m.mistColor = 0xFFE6EEF0;
        arr[MORNING] = m;

        // AFTERNOON: rich sunlit countryside warmth
        SanctuaryPalette a = new SanctuaryPalette();
        a.skyTop = 0xFF4A84B8; a.skyMid = 0xFF98C2CF; a.skyHorizon = 0xFFEDE2BF;
        a.cloudLit = 0xFFFFF8EB; a.cloudShade = 0xFFCBC9BE;
        a.celestial = 0xFFFFEBA8; a.celestialHalo = 0xFFFFD47A;
        a.distantTrees = 0xFF6C9074; a.midTreeLit = 0xFF74A03E; a.midTreeDark = 0xFF3C642A;
        a.meadowLit = 0xFF98B84E; a.meadowMid = 0xFF6E9238; a.meadowShade = 0xFF486A28;
        a.dirtLit = 0xFFC89D68; a.dirtDark = 0xFF88623C;
        a.templeLit = 0xFFEED7B4; a.templeShade = 0xFFA48D72; a.flagColor = 0xFFEE4E20;
        a.pondDeep = 0xFF466C66; a.pondSurface = 0xFFC2D4BD; a.pondHighlight = 0xFFFFF4CC;
        a.thatchLit = 0xFFDAA458; a.thatchMid = 0xFFA67638; a.thatchShade = 0xFF6A4822;
        a.mudLit = 0xFFC89B6A; a.mudShade = 0xFF8C6846; a.mudSkirt = 0xFF7E5234;
        a.woodDark = 0xFF3C2515;
        a.barkLit = 0xFF885F40; a.barkMid = 0xFF563A26; a.barkDark = 0xFF302014;
        a.leafLit = 0xFF76A43A; a.leafMid = 0xFF487424; a.leafDark = 0xFF264816;
        a.bushLit = 0xFF689A38; a.bushDark = 0xFF2A501C;
        a.potClay = 0xFFC25E34; a.mistColor = 0xFFEAECE2;
        arr[AFTERNOON] = a;

        // GOLDEN HOUR: signature warm amber glow matching the reference painting
        SanctuaryPalette g = new SanctuaryPalette();
        g.skyTop = 0xFF568EB2; g.skyMid = 0xFFDEC8A8; g.skyHorizon = 0xFFF7C986;
        g.cloudLit = 0xFFFFE4B4; g.cloudShade = 0xFFC9A48A;
        g.celestial = 0xFFFFD678; g.celestialHalo = 0xFFF69E4E;
        g.distantTrees = 0xFF6B8568; g.midTreeLit = 0xFF829E3C; g.midTreeDark = 0xFF3D5C26;
        g.meadowLit = 0xFF9CB44C; g.meadowMid = 0xFF708D36; g.meadowShade = 0xFF486224;
        g.dirtLit = 0xFFC69458; g.dirtDark = 0xFF825832;
        g.templeLit = 0xFFF2CC96; g.templeShade = 0xFFA27C5B; g.flagColor = 0xFFE6481E;
        g.pondDeep = 0xFF4E5E48; g.pondSurface = 0xFFD9C79B; g.pondHighlight = 0xFFFFF1BA;
        g.thatchLit = 0xFFE0A44E; g.thatchMid = 0xFFA87032; g.thatchShade = 0xFF643E1A;
        g.mudLit = 0xFFC9945E; g.mudShade = 0xFF885F3E; g.mudSkirt = 0xFF7B4A2D;
        g.woodDark = 0xFF382112;
        g.barkLit = 0xFF905E3A; g.barkMid = 0xFF543622; g.barkDark = 0xFF2B1B11;
        g.leafLit = 0xFF7CA034; g.leafMid = 0xFF496E22; g.leafDark = 0xFF244014;
        g.bushLit = 0xFF6B9232; g.bushDark = 0xFF284818;
        g.potClay = 0xFFC4582C; g.mistColor = 0xFFF0D4B4;
        arr[GOLDEN] = g;

        // DUSK / BLUE HOUR: cobalt violet twilight with cozy diya readiness
        SanctuaryPalette k = new SanctuaryPalette();
        k.skyTop = 0xFF232C54; k.skyMid = 0xFF564B7A; k.skyHorizon = 0xFFBE6E66;
        k.cloudLit = 0xFFCE847C; k.cloudShade = 0xFF4B446E;
        k.celestial = 0xFFFFEAB8; k.celestialHalo = 0xFF8A78A8;
        k.distantTrees = 0xFF303B4E; k.midTreeLit = 0xFF3B5A40; k.midTreeDark = 0xFF1E3228;
        k.meadowLit = 0xFF46623E; k.meadowMid = 0xFF2E482E; k.meadowShade = 0xFF1E3220;
        k.dirtLit = 0xFF644E3E; k.dirtDark = 0xFF3E2E24;
        k.templeLit = 0xFF9A7B74; k.templeShade = 0xFF504252; k.flagColor = 0xFFD84628;
        k.pondDeep = 0xFF203048; k.pondSurface = 0xFF745E78; k.pondHighlight = 0xFFE6A492;
        k.thatchLit = 0xFF7A5638; k.thatchMid = 0xFF563B24; k.thatchShade = 0xFF342214;
        k.mudLit = 0xFF6D5240; k.mudShade = 0xFF46342A; k.mudSkirt = 0xFF3A261E;
        k.woodDark = 0xFF22150D;
        k.barkLit = 0xFF5A4030; k.barkMid = 0xFF3A271C; k.barkDark = 0xFF1E140E;
        k.leafLit = 0xFF385A2E; k.leafMid = 0xFF223E1E; k.leafDark = 0xFF122612;
        k.bushLit = 0xFF36562A; k.bushDark = 0xFF162C14;
        k.potClay = 0xFF8A442B; k.mistColor = 0xFF9084A2;
        arr[DUSK] = k;

        return arr;
    }

    static float wrap(float minute) {
        float m = minute % MINUTES;
        if (m < 0f) m += MINUTES;
        return m >= MINUTES ? 0f : m;
    }

    private static float clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static float smooth(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3f - 2f * x);
    }
}

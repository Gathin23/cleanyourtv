package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BrandColorsTest {

    @Test
    public void brandColorMatchesKnownAppsIncludingMytvGold() {
        assertEquals(0xFFF59E0B, BrandColors.brandColorForPackage("vn.mytvnet.b2cott"));
        assertEquals(0xFFEF4444, BrandColors.brandColorForPackage("com.google.android.youtube.tv"));
        assertEquals(0xFF0EA5E9, BrandColors.brandColorForPackage("com.tcl.browser"));
        assertEquals(0xFFE50914, BrandColors.brandColorForPackage("com.netflix.ninja"));
        assertEquals(0xFFF97316, BrandColors.brandColorForPackage("net.fptplay.ottbox"));
        assertEquals(0xFF2563EB, BrandColors.brandColorForPackage("com.antigem.ch.thvl1"));
        assertEquals(0xFF10B981, BrandColors.brandColorForPackage("com.antigem.ch.thvl2"));
        assertEquals(0xFF8B5CF6, BrandColors.brandColorForPackage("com.antigem.ch.thvl4"));
        assertEquals(0xFFE11D48, BrandColors.brandColorForPackage("com.antigem.ch.htv7"));
        assertEquals(0xFFEA580C, BrandColors.brandColorForPackage("com.antigem.ch.htv1"));
        assertEquals(0xFF7C3AED, BrandColors.brandColorForPackage("vng.zing.mp3"));
        assertEquals(0, BrandColors.brandColorForPackage("com.unknown.app"));
        assertEquals(0, BrandColors.brandColorForPackage(null));
    }

    @Test
    public void detectsWhiteAndLightNeutralBannersVsVividBanners() {
        int[] whiteBanner = new int[100];
        Arrays.fill(whiteBanner, 0xFFFFFFFF);
        // Small saturated logo on a mostly white banner
        for (int i = 0; i < 15; i++) whiteBanner[i] = 0xFF2563EB;
        assertTrue(BrandColors.isMostlyLightOrNeutral(whiteBanner));

        int[] vividBanner = new int[100];
        Arrays.fill(vividBanner, 0xFF1D4ED8);
        assertFalse(BrandColors.isMostlyLightOrNeutral(vividBanner));

        int[] lightTintBanner = new int[100];
        Arrays.fill(lightTintBanner, 0xFFEFF6FF);
        assertTrue(BrandColors.isMostlyLightOrNeutral(lightTintBanner));
    }

    @Test
    public void resolveAccentPrefersBrandThenIconOnLightBanner() {
        // Known brand overrides mismatched banner/icon sampling (e.g. blue badge on MyTV banner)
        assertEquals(0xFFF59E0B,
                BrandColors.resolveAccent("vn.mytvnet.b2cott", 0xFF0055FF, 0xFF0EA5E9, true));
        // Unknown app with light banner falls back to rich icon color instead of washed banner color
        assertEquals(0xFFF59E0B,
                BrandColors.resolveAccent("com.custom.app", 0xFF38BDF8, 0xFFF59E0B, true));
        // Unknown app with vivid dark/saturated banner keeps its banner color
        assertEquals(0xFF9333EA,
                BrandColors.resolveAccent("com.custom.app", 0xFF9333EA, 0xFF2563EB, false));
        // Unknown app with light banner and monochrome grey icon falls back to useful banner tint
        assertEquals(0xFF0284C7,
                BrandColors.resolveAccent("com.custom.app", 0xFF0284C7, 0xFF6E6E73, true));
    }

    @Test
    public void resolveAccentUsesLazyIconColorWhenLightBannerHasNullEntryIcon() {
        final int[] calls = {0};
        // Uncurated app with light banner and deferred icon should lazily inspect icon color once
        assertEquals(0xFF16A34A,
                BrandColors.resolveAccentWithLazyIcon("com.custom.vietnamtv", 0xFF38BDF8, 0, true, () -> {
                    calls[0]++;
                    return 0xFF16A34A;
                }));
        assertEquals(1, calls[0]);

        // Known curated package never invokes lazy icon supplier
        assertEquals(0xFFF59E0B,
                BrandColors.resolveAccentWithLazyIcon("vn.mytvnet.b2cott", 0xFF0055FF, 0, true, () -> {
                    calls[0]++;
                    return 0xFF16A34A;
                }));
        assertEquals(1, calls[0]);

        // Vivid dark banner never invokes lazy icon supplier
        assertEquals(0xFF9333EA,
                BrandColors.resolveAccentWithLazyIcon("com.custom.dark", 0xFF9333EA, 0, false, () -> {
                    calls[0]++;
                    return 0xFF16A34A;
                }));
        assertEquals(1, calls[0]);
    }
}

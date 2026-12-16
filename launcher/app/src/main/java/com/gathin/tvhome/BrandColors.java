package com.gathin.tvhome;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntSupplier;

/**
 * Curated brand accents and light-banner fallback logic so white/neutral TV banners (e.g. MyTV, YouTube)
 * drive the focus highlight and ambient glow with their real brand colour instead of border or background noise.
 */
final class BrandColors {

    private static final int FALLBACK_DARK = 0xFF444444;
    private static final int MONOCHROME_GREY = 0xFF6E6E73;

    private static final Map<String, Integer> PACKAGE_COLORS;

    static {
        Map<String, Integer> m = new HashMap<>();
        m.put("vn.mytvnet.b2cott", 0xFFF59E0B);
        m.put("com.google.android.youtube.tv", 0xFFEF4444);
        m.put("com.google.android.youtube", 0xFFEF4444);
        m.put("com.teamsmart.videomanager.tv", 0xFFEF4444);
        m.put("com.tcl.browser", 0xFF0EA5E9);
        m.put("com.antigem.ch.thvl1", 0xFF2563EB);
        m.put("com.antigem.ch.thvl2", 0xFF10B981);
        m.put("com.antigem.ch.thvl4", 0xFF8B5CF6);
        m.put("com.antigem.ch.htv7", 0xFFE11D48);
        m.put("com.antigem.ch.htv1", 0xFFEA580C);
        m.put("com.netflix.ninja", 0xFFE50914);
        m.put("net.fptplay.ottbox", 0xFFF97316);
        m.put("vng.zing.mp3", 0xFF7C3AED);
        PACKAGE_COLORS = Collections.unmodifiableMap(m);
    }

    private BrandColors() {
    }

    /** Returns the iconic ARGB colour for known apps, or 0 when the app should sample dynamically. */
    static int brandColorForPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0;
        Integer color = PACKAGE_COLORS.get(pkg);
        return color != null ? color : 0;
    }

    /**
     * Returns true when most opaque pixels of a sampled bitmap are white, grey, or very light tint
     * (typical of TV banners whose small trademark edges mislead vividness sampling).
     */
    static boolean isMostlyLightOrNeutral(int[] argbPixels) {
        if (argbPixels == null || argbPixels.length == 0) return true;
        int opaque = 0;
        int lightOrNeutral = 0;
        for (int p : argbPixels) {
            if (((p >>> 24) & 0xFF) < 128) continue;
            opaque++;
            if (isLightOrNeutralPixel(p)) lightOrNeutral++;
        }
        return opaque == 0 || (lightOrNeutral * 100 / opaque) >= 65;
    }

    /** Resolves the best ambient/highlight ARGB accent for an app tile. */
    static int resolveAccent(String pkg, int bannerColor, int iconColor, boolean bannerMostlyLight) {
        return resolveAccentWithLazyIcon(pkg, bannerColor, iconColor, bannerMostlyLight, null);
    }

    /** Resolves accent using a lazy icon color supplier only when needed (curated unknown + light banner). */
    static int resolveAccentWithLazyIcon(
            String pkg,
            int bannerColor,
            int iconColor,
            boolean bannerMostlyLight,
            IntSupplier lazyIconSupplier) {
        int brand = brandColorForPackage(pkg);
        if (brand != 0) return brand;

        int resolvedIcon = iconColor;
        if (bannerMostlyLight && isNeutralColor(resolvedIcon) && lazyIconSupplier != null) {
            resolvedIcon = lazyIconSupplier.getAsInt();
        }
        boolean usefulIcon = !isNeutralColor(resolvedIcon);
        boolean usefulBanner = !isNeutralColor(bannerColor);
        if (bannerMostlyLight && usefulIcon) return resolvedIcon;
        if (usefulBanner && !bannerMostlyLight) return bannerColor;
        if (usefulIcon) return resolvedIcon;
        if (usefulBanner) return bannerColor;
        return bannerColor != 0 ? bannerColor : (resolvedIcon != 0 ? resolvedIcon : FALLBACK_DARK);
    }

    private static boolean isLightOrNeutralPixel(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        float sat = max == 0 ? 0f : (max - min) / (float) max;
        float val = max / 255f;
        return sat < 0.22f || (val > 0.78f && sat < 0.38f);
    }

    private static boolean isNeutralColor(int argb) {
        if (argb == 0 || ((argb >>> 24) & 0xFF) == 0) return true;
        int rgb = argb & 0xFFFFFF;
        if (rgb == (FALLBACK_DARK & 0xFFFFFF) || rgb == (MONOCHROME_GREY & 0xFFFFFF) || rgb == 0xFFFFFF) {
            return true;
        }
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        float sat = max == 0 ? 0f : (max - min) / (float) max;
        return sat < 0.22f;
    }
}

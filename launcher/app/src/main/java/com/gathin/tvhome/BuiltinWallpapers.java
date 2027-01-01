package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;

/**
 * Generates a set of original, bright abstract colour-field wallpapers into {@code <dir>/builtin/} once, so the
 * "Built-in art" content source has images without bundling PNGs or downloading anything. Drawn on a background
 * thread; each is written as a JPEG and never shown directly. A {@code .vN} marker forces a one-time regeneration
 * when the art is revised.
 */
final class BuiltinWallpapers {
    /** Bump to regenerate the set on the next launch (old images are cleared). */
    private static final int VERSION = 3;

    // Each row: {top, bottom, glowA, glowB} as ARGB. Rich mid-to-bright bases with two bright glows; no dark base.
    private static final int[][] PALETTES = {
        {0xFF1E4FD6, 0xFF11A8C4, 0xFF6FD3FF, 0xFF3B82F6},
        {0xFF7A2BD6, 0xFFD6459E, 0xFFFF8AD6, 0xFFB06BFF},
        {0xFFE0661B, 0xFFD6336C, 0xFFFFB067, 0xFFFF7AA8},
        {0xFF0E9488, 0xFF2B8CD6, 0xFF6EE7D6, 0xFF64C8FF},
        {0xFF3B4FD6, 0xFF7048E8, 0xFF9AB6FF, 0xFFB79BFF},
        {0xFFE8A33D, 0xFFE0661B, 0xFFFFD98A, 0xFFFFA45C},
        {0xFF1CA7C4, 0xFF2B5CFF, 0xFF7EE8FF, 0xFF6E9BFF},
        {0xFFD6336C, 0xFF8A3FFC, 0xFFFF8AB0, 0xFFC49BFF},
        {0xFF2FAF5E, 0xFF0E9488, 0xFF8BE6A8, 0xFF5FD6C4},
        {0xFF5560E8, 0xFF3B82F6, 0xFFAAB4FF, 0xFF8FC2FF},
        {0xFFE8863D, 0xFFF783AC, 0xFFFFC27A, 0xFFFFADD0},
        {0xFF2B6CFF, 0xFF22B8CF, 0xFF86B8FF, 0xFF7EE8F0},
    };
    // Generated larger than a 1080p screen so the decode scales it DOWN to cover (like a normal photo) instead
    // of needing an upscale, which the cover path mishandles for sub-screen images (drawn small in the corner).
    private static final int W = 2560, H = 1440;

    static void ensure(Context ctx) {
        new Thread(() -> {
            try {
                File base = Config.dir(ctx);
                if (base == null) return;
                File out = new File(base, "builtin");
                if (!out.isDirectory() && !out.mkdirs()) return;
                File marker = new File(out, ".v" + VERSION);
                if (!marker.exists()) {
                    File[] old = out.listFiles();   // clear a previous version's art (and old markers)
                    if (old != null) for (File f : old) {
                        String n = f.getName();
                        if (n.startsWith("builtin_") || n.startsWith(".v")) f.delete();
                    }
                }
                for (int i = 0; i < PALETTES.length; i++) {
                    File f = new File(out, String.format(Locale.ROOT, "builtin_%02d.jpg", i + 1));
                    if (f.isFile() && f.length() > 0) continue;
                    Bitmap bmp = render(PALETTES[i], i);
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                    }
                    bmp.recycle();
                }
                try { marker.createNewFile(); } catch (Throwable ignored) { }
            } catch (Throwable ignored) {
                // a failed art generation just leaves the source to fall back to the user's photos
            }
        }, "builtin-wallpapers").start();
    }

    private static Bitmap render(int[] p, int seed) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Rich diagonal base between two colours.
        paint.setShader(new LinearGradient(0, 0, W, H, p[0], p[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, paint);
        // Two large bright glows (SCREEN lightens), sized to fill most of the frame so there are no dark corners.
        int[] glows = {p[2], p[3]};
        float[][] spots = {
            {0.30f + 0.10f * (seed % 3), 0.34f, 0.95f},
            {0.72f - 0.08f * ((seed + 1) % 3), 0.70f, 1.05f},
        };
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        for (int i = 0; i < spots.length; i++) {
            float cx = spots[i][0] * W, cy = spots[i][1] * H, r = spots[i][2] * W * 0.6f;
            int col = glows[i % glows.length];
            int core = (col & 0x00FFFFFF) | 0xB0000000;   // bright core, fading to transparent
            paint.setShader(new RadialGradient(cx, cy, r, core, (col & 0x00FFFFFF), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, paint);
        }
        paint.setXfermode(null);
        // Very light corner shading for depth — nothing like a near-black vignette.
        paint.setShader(new RadialGradient(W * 0.5f, H * 0.5f, Math.max(W, H) * 0.72f,
                0x00000000, 0x33000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, paint);
        return bmp;
    }
}

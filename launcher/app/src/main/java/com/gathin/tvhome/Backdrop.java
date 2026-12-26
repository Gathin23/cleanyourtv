package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The bundled photos for a part of the day (assets/bg, named fajr-1.webp and so on; licences in CREDITS.md). */
final class Backdrop {
    private static final Random RANDOM = new Random();
    final String name, credit;
    final Bitmap picture;

    private Backdrop(String name, String credit, Bitmap picture) {
        this.name = name;
        this.credit = credit;
        this.picture = picture;
    }

    /**
     * A picture for this period, not the previous one, darkened once here so no shade is drawn on every frame.
     * Null when it cannot be read; call it off the main thread.
     */
    static Backdrop load(Context ctx, String period, String previous, boolean dark) {
        List<String[]> choices = new ArrayList<>();
        try (InputStream in = ctx.getAssets().open("bg/credits.tsv")) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                String[] f = line.split("\t");
                if (f.length == 2 && f[0].startsWith(period + "-")) choices.add(f);
            }
            if (choices.size() > 1) choices.removeIf(f -> f[0].equals(previous));
            if (choices.isEmpty()) return null;
            String[] f = choices.get(RANDOM.nextInt(choices.size()));
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inMutable = true;
            try (InputStream image = ctx.getAssets().open("bg/" + f[0] + ".webp")) {
                Bitmap b = BitmapFactory.decodeStream(image, null, o);
                if (b == null) return null;
                new Canvas(b).drawColor(dark ? 0xA6000000 : period.equals("day") ? 0x80000000 : 0x66000000);
                return new Backdrop(f[0], f[1], b);
            }
        } catch (IOException | OutOfMemoryError e) {
            Log.w("TvHome.Backdrop", "no picture: " + e);
            return null;
        }
    }
}

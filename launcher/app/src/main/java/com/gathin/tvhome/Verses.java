package com.gathin.tvhome;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Quran verses and hadiths in assets/texts.tsv (kind, reference, source line, text, SHA-256 of the text),
 * imported unchanged; see CREDITS.md. Never edit that file by hand: VersesTest checks every text's checksum.
 */
final class Verses {
    static final class Verse {
        final boolean quran;
        final String source, text;

        Verse(boolean quran, String source, String text) {
            this.quran = quran;
            this.source = source;
            this.text = text;
        }

        /** The hadith source marks line breaks as {@code <br>}; they show as a space. */
        String shown() {
            return text.replace("<br>", " ");
        }
    }

    private static List<Verse> all;
    private static int last = -1;
    private static final Random RANDOM = new Random();

    private Verses() {
    }

    static List<Verse> parse(InputStream in) throws IOException {
        List<Verse> out = new ArrayList<>();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        for (String line; (line = r.readLine()) != null; ) {
            String[] f = line.split("\t");
            if (f.length == 5) out.add(new Verse(f[0].equals("quran"), f[2], f[3]));
        }
        return out;
    }

    static List<Verse> all(Context ctx) {
        if (all == null) {
            try (InputStream in = ctx.getAssets().open("texts.tsv")) {
                all = parse(in);
            } catch (IOException e) {
                Log.w("TvHome.Verses", "no texts: " + e);
                all = new ArrayList<>();
            }
        }
        return all;
    }

    /** Another one than last time, or null when there are none. */
    static Verse next(Context ctx) {
        List<Verse> list = all(ctx);
        if (list.isEmpty()) return null;
        int i = RANDOM.nextInt(list.size());
        if (i == last) i = (i + 1) % list.size();
        last = i;
        return list.get(i);
    }
}

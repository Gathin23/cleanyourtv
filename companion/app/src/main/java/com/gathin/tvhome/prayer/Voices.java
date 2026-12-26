package com.gathin.tvhome.prayer;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The sounds: licensed recordings that come with the app (CREDITS.md), and the owner's own files on this TV. */
final class Voices {
    private static final String[] CODES = {"beirut", "hamtramck", "patara", "chime", "silent"};
    private static final String[] LABELS = {"أذان من بيروت", "أذان من هامترامك", "أذان الفجر من باتارا، تركيا", "نغمة هادئة بلا أذان", "بلا صوت، الشاشة فقط"};
    private static final int[] RAW = {R.raw.adhan_beirut, R.raw.adhan_hamtramck, R.raw.adhan_patara, R.raw.chime, 0};

    private Voices() {
    }

    /** /sdcard/Android/data/com.gathin.tvhome.prayer/files/adhan */
    static File folder(Context ctx) {
        return ctx.getExternalFilesDir("adhan");
    }

    static List<String> codes(Context ctx) {
        List<String> all = new ArrayList<>();
        File folder = folder(ctx);
        String[] own = folder == null ? null : folder.list((d, n) -> n.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(mp3|m4a|ogg|wav)"));
        if (own != null) {
            Arrays.sort(own);
            for (String n : own) all.add("file:" + n);
        }
        all.addAll(Arrays.asList(CODES));
        return all;
    }

    static String label(String code) {
        if (code.startsWith("file:")) return code.substring(5).replaceFirst("\\.[^.]+$", "");
        return LABELS[Math.max(0, Arrays.asList(CODES).indexOf(code))];
    }

    /** False for silence. A file of the owner's that is gone falls back to the first recording. */
    static boolean open(Context ctx, String code, MediaPlayer player) throws IOException {
        if (code.equals("silent")) return false;
        if (code.startsWith("file:")) {
            File f = new File(folder(ctx), new File(code.substring(5)).getName());
            if (f.canRead()) {
                player.setDataSource(f.getPath());
                return true;
            }
        }
        try (AssetFileDescriptor fd = ctx.getResources().openRawResourceFd(RAW[Math.max(0, Arrays.asList(CODES).indexOf(code))])) {
            player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
        }
        return true;
    }
}

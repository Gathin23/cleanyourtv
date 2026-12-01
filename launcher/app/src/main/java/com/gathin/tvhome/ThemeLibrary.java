package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Themes stored on the TV under themes/<name>/ (THEME_LIBRARY=1 tools/theme.sh puts them there), and switching
 * to one: its files replace the active theme's, as a push would, so Config's own theme-change handling applies.
 */
final class ThemeLibrary {
    static final String CURRENT_KEY = "theme_name";
    private static final String[] SINGLE_FILES = {Config.FILE_NAME, Config.WALLPAPER_NAME};

    private ThemeLibrary() {}

    static List<String> names(Context ctx) {
        List<String> names = new ArrayList<>();
        File dir = Config.dir(ctx);
        File[] themes = dir == null ? null : new File(dir, ThemeFiles.LIBRARY).listFiles();
        if (themes != null) {
            for (File t : themes) {
                if (t.isDirectory() && new File(t, Config.FILE_NAME).isFile()) names.add(t.getName());
            }
        }
        Collections.sort(names);
        return names;
    }

    static String current(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getString(CURRENT_KEY, null);
    }

    static boolean apply(Context ctx, String name) {
        File dir = Config.dir(ctx);
        if (dir == null) return false;
        File source = new File(new File(dir, ThemeFiles.LIBRARY), name);
        if (!new File(source, Config.FILE_NAME).isFile()) return false;
        try {
            for (String single : SINGLE_FILES) {
                new File(dir, single).delete();
                copyIfPresent(new File(source, single), new File(dir, single));
            }
            replaceFolder(new File(source, ThemeFiles.WALLPAPERS), new File(dir, ThemeFiles.WALLPAPERS));
            replaceFolder(new File(source, ThemeFiles.FX), new File(dir, ThemeFiles.FX));
            try (OutputStream out = new FileOutputStream(new File(dir, "theme_revision"))) {
                out.write(("library:" + name + ":" + System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            return false;
        }
        SharedPreferences choices = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        choices.edit().putString(CURRENT_KEY, name).apply();
        return true;
    }

    static int deleteTree(File f) {
        int n = 0;
        File[] children = f.listFiles();
        if (children != null) for (File c : children) n += deleteTree(c);
        return f.delete() ? n + 1 : n;
    }

    private static void replaceFolder(File source, File target) throws IOException {
        deleteTree(target);
        File[] files = source.listFiles();
        if (files == null) return;
        if (!target.isDirectory() && !target.mkdirs()) throw new IOException("cannot make " + target);
        for (File f : files) if (f.isFile()) copyIfPresent(f, new File(target, f.getName()));
    }

    private static void copyIfPresent(File from, File to) throws IOException {
        if (!from.isFile()) return;
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        }
    }
}

package com.gathin.tvhome;

import java.util.List;
import java.util.regex.Pattern;

/** The files ThemeProvider may write or delete under Config.dir, by the URI's path segments. */
final class ThemeFiles {
    static final String WALLPAPERS = "wallpapers";
    /** The names tools/theme.sh accepts for a collection image, and the types WallpaperRotation reads. */
    private static final Pattern IMAGE = Pattern.compile("[A-Za-z0-9_.-]+\\.(jpg|jpeg|png|webp)",
            Pattern.CASE_INSENSITIVE);
    static final String FX = "fx";
    /** Stored themes, one folder each, that Launcher settings can switch to on the TV (ThemeLibrary). */
    static final String LIBRARY = "themes";
    private static final Pattern THEME_NAME = Pattern.compile("[a-z0-9_-]+");
    /** Only a stored theme carries these, for the theme picker: its screenshot and a few lines about it. */
    static final String PREVIEW = "screenshot.jpg";
    static final String ABOUT = "about.txt";
    private static final Pattern FX_FILE = Pattern.compile("(focus|select|home)\\.(ogg|wav|mp3|png)");

    private ThemeFiles() {}

    /** The path relative to the theme directory, e.g. "config.json" or "wallpapers/dusk.jpg", or null if refused. */
    static String path(List<String> segments) {
        if (segments == null) return null;
        if (segments.size() >= 3 && libraryTheme(segments.subList(0, 2)) != null
                && !LIBRARY.equals(segments.get(2))) {
            String own = segments.size() == 3 ? segments.get(2) : null;
            String inner = PREVIEW.equals(own) || ABOUT.equals(own) ? own : path(segments.subList(2, segments.size()));
            return inner == null || "theme_revision".equals(inner) ? null
                    : LIBRARY + "/" + segments.get(1) + "/" + inner;
        }
        if (segments.size() == 1) {
            String name = segments.get(0);
            return Config.FILE_NAME.equals(name) || "wallpaper.jpg".equals(name) || "theme_revision".equals(name)
                    ? name : null;
        }
        if (segments.size() == 2 && WALLPAPERS.equals(segments.get(0))
                && (collectionImage(segments.get(1)) || WallpaperCaptions.FILE_NAME.equals(segments.get(1)))) {
            return WALLPAPERS + "/" + segments.get(1);
        }
        if (segments.size() == 2 && FX.equals(segments.get(0)) && FX_FILE.matcher(segments.get(1)).matches()) {
            return FX + "/" + segments.get(1);
        }
        return null;
    }

    /** True for "wallpapers" alone: a delete of it clears the collection's images. */
    static boolean isCollection(List<String> segments) {
        return segments != null && segments.size() == 1 && WALLPAPERS.equals(segments.get(0));
    }

    /** The stored theme's name for "themes/<name>" alone, whose delete removes that whole theme; else null. */
    static String libraryTheme(List<String> segments) {
        return segments != null && segments.size() == 2 && LIBRARY.equals(segments.get(0))
                && THEME_NAME.matcher(segments.get(1)).matches() ? segments.get(1) : null;
    }

    static boolean collectionImage(String name) {
        return name != null && !name.startsWith(".") && IMAGE.matcher(name).matches();
    }
}

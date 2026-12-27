package com.gathin.tvhome;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Copies of the theme's config.json and wallpaper in the app's own storage, for the seconds at boot when /sdcard
 * cannot be read. Android 14 mounts it, restarts its FUSE daemon and mounts it again just as Home starts (Xiaomi TV
 * Box S 2nd Gen: mounted, torn down and mounted once more within 7 s), and reports "mounted" for part of that gap.
 */
final class ThemeCopy {
    /** Waits between looks at storage that is not readable yet: about a minute in all, then Home stays as it is. */
    private static final long[] RETRY_MS = {250, 500, 1_000, 1_500, 2_000, 3_000, 5_000, 8_000, 13_000, 21_000};
    private static final long MAX_BYTES = 10 * 1024 * 1024;

    private ThemeCopy() {
    }

    /** Whether a file missing from {@code dir} is really missing. Android's own "mounted" is not enough at boot. */
    static boolean readable(boolean mounted, File dir) {
        return mounted && dir != null && dir.list() != null;
    }

    /**
     * Whether Config may take the theme folder as it reads: with wait_storage only a folder that lists counts;
     * without it Android's "mounted" is trusted, as before the switch existed.
     */
    static boolean readable(boolean waitStorage, boolean mounted, File dir) {
        return waitStorage ? readable(mounted, dir) : mounted;
    }

    /** The wait before look number {@code attempt} (from 0), or -1 when there are no more. */
    static long retryDelay(int attempt) {
        return attempt < RETRY_MS.length ? RETRY_MS[attempt] : -1;
    }

    static boolean same(File source, File copy) {
        return source.isFile() && copy.isFile() && source.length() == copy.length()
                && source.lastModified() / 1000 == copy.lastModified() / 1000;
    }

    /**
     * Brings the copy up to date; {@code source} null (the theme has none, on readable storage) removes it. A copy
     * that fails part way leaves the old one.
     * @return true when the copy changed
     */
    static boolean refresh(File source, File copy) {
        if (source == null) return copy.delete();
        if (same(source, copy) || source.length() > MAX_BYTES) return false;
        File part = new File(copy.getPath() + ".part");
        long stamp = source.lastModified();
        try (InputStream in = new FileInputStream(source); FileOutputStream out = new FileOutputStream(part)) {
            byte[] buffer = new byte[16 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        } catch (IOException unreadable) {
            part.delete();
            return false;
        }
        part.setLastModified(stamp);
        // rename() replaces the old copy on Android; the unit tests also run on Windows, where it does not.
        if (part.renameTo(copy) || copy.delete() && part.renameTo(copy)) return true;
        part.delete();
        return false;
    }
}

package dev.mpauwels.releases;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** The posters, from the servers' own picture store, kept in the app's cache folder. */
final class Posters {
    private final File dir;
    /** The size a row draws a poster at, in pixels. */
    private final int targetWidth, targetHeight;
    /** The decoded posters, held up to a share of the heap in bytes. */
    private final LruCache<String, Bitmap> shown = new LruCache<String, Bitmap>((int) Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 32)) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount();
        }
    };

    Posters(Context context) {
        dir = new File(context.getCacheDir(), "posters");
        float density = context.getResources().getDisplayMetrics().density;
        targetWidth = Math.round(30 * density);
        targetHeight = Math.round(45 * density);
    }

    /** The largest power of two that keeps the decoded picture at least target size in both directions; 1 when unknown. */
    static int sampleSize(int width, int height, int targetWidth, int targetHeight) {
        if (width <= 0 || height <= 0) return 1;
        int size = 1;
        while (width / (size * 2) >= targetWidth && height / (size * 2) >= targetHeight) size *= 2;
        return size;
    }

    /** The poster when this run of the app has loaded it before, else null. Does not block. */
    Bitmap shown(Config.Server server, boolean film, int mediaId) {
        return shown.get(name(server.url, film, mediaId));
    }

    /** Blocking: call it off the main thread. Null when the server has no poster for this title. */
    Bitmap load(Config.Server server, boolean film, int mediaId) {
        // A queued load for the same title may have cached it while this one waited.
        Bitmap ready = shown(server, film, mediaId);
        if (ready != null) return ready;
        Bitmap bitmap = read(server, film, mediaId);
        if (bitmap != null) shown.put(name(server.url, film, mediaId), bitmap);
        return bitmap;
    }

    /** The server's address is hashed in, so a poster cached for one library is not shown for another; the key is not part of it. */
    static String name(String serverUrl, boolean film, int mediaId) {
        return Integer.toHexString(serverUrl.hashCode()) + (film ? "-film-" : "-series-") + mediaId + ".jpg";
    }

    /** Writes next to the final name and renames, so an interrupted write never leaves a partial poster. */
    static void store(File file, byte[] data) throws IOException {
        File part = new File(file.getParentFile(), file.getName() + ".part");
        try {
            Files.write(part.toPath(), data);
            if (!part.renameTo(file)) {
                file.delete();
                if (!part.renameTo(file)) throw new IOException("Cannot rename " + part + " to " + file);
            }
        } finally {
            part.delete();
        }
    }

    private BitmapFactory.Options sampled(BitmapFactory.Options bounds) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight);
        return options;
    }

    private Bitmap read(Config.Server server, boolean film, int mediaId) {
        File file = new File(dir, name(server.url, film, mediaId));
        // shortcut: a cached poster that decodes is never asked again; clear the app's cache for a new one, add an age check if that annoys
        if (file.isFile()) {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            Bitmap cached = BitmapFactory.decodeFile(file.getPath(), sampled(bounds));
            if (cached != null) return cached;
            file.delete();
        }
        Http.Reply reply = Http.get(server.url + "/api/v3/mediacover/" + mediaId + "/poster-250.jpg", server.key);
        if (!reply.ok()) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(reply.data, 0, reply.data.length, bounds);
        Bitmap bitmap = BitmapFactory.decodeByteArray(reply.data, 0, reply.data.length, sampled(bounds));
        if (bitmap != null && (dir.isDirectory() || dir.mkdirs())) {
            try {
                store(file, reply.data);
            } catch (IOException e) {
                // A full disk or an interrupted write leaves no poster file, so it is asked again next time.
            }
        }
        return bitmap;
    }
}
